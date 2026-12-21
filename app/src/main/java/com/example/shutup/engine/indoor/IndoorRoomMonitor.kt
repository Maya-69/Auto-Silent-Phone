package com.example.shutup.engine.indoor

import com.example.shutup.data.repository.RoomFingerprintRepository
import com.example.shutup.domain.classifier.HysteresisTracker
import com.example.shutup.domain.classifier.IndoorScanSample
import com.example.shutup.domain.classifier.RoomClassifier
import com.example.shutup.domain.classifier.RoomMatchResult
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.domain.model.RoomZone
import com.example.shutup.engine.ZoneEngineCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class IndoorMonitorStatus(
    val isMonitoring: Boolean = false,
    val activeBuildingId: Long? = null,
    val confirmedRoomId: Long? = null,
    val confirmedRoomName: String? = null,
    val lastConfidence: Float? = null,
    val lastScanApCount: Int = 0,
    val holdingDueToSignalDrop: Boolean = false,
    val lastCheckedAtMillis: Long? = null
)

data class CapturedFingerprintResult(
    val meanRssiByBssid: Map<String, Float>,
    val pressureHpa: Float?,
    val sampleCount: Int
)

/**
 * Tier 2 indoor monitor:
 * - Runs ONLY inside a saved building that has at least 1 saved room.
 * - Uses hardware MotionGate (TYPE_SIGNIFICANT_MOTION) so sitting still = 0 Wi-Fi scans.
 * - Enforces doorway hysteresis, EMA self-learning, and router-drop hold-state.
 */
class IndoorRoomMonitor(
    private val signalProvider: SignalProvider,
    private val barometerReader: BarometerReader,
    private val motionGate: MotionGate,
    private val roomRepository: RoomFingerprintRepository,
    private val zoneCoordinator: ZoneEngineCoordinator,
    private val classifier: RoomClassifier = RoomClassifier(),
    private val selfLearningEnabled: () -> Boolean = { true }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val hysteresis = HysteresisTracker(requiredConsecutive = 2)

    private val _status = MutableStateFlow(IndoorMonitorStatus())
    val status: StateFlow<IndoorMonitorStatus> = _status.asStateFlow()

    @Volatile
    private var monitoringBuildingId: Long? = null

    @Volatile
    private var monitorJob: Job? = null

    fun startForBuilding(building: BuildingZone) {
        monitorJob?.cancel()
        motionGate.disarm()
        monitoringBuildingId = building.id
        hysteresis.reset()
        _status.value = IndoorMonitorStatus(
            isMonitoring = true,
            activeBuildingId = building.id
        )
        // Perform one immediate check on entry, then rely solely on MotionGate to save battery.
        monitorJob = scope.launch {
            evaluateOnce(motionTriggered = false)
            armMotionGateIfActive()
        }
    }

    fun stop() {
        monitoringBuildingId = null
        monitorJob?.cancel()
        monitorJob = null
        motionGate.disarm()
        hysteresis.reset()
        _status.value = IndoorMonitorStatus(isMonitoring = false)
    }

    fun stopIfMonitoringBuilding(buildingId: Long): Long? {
        val current = _status.value
        if (monitoringBuildingId != buildingId && current.activeBuildingId != buildingId) return null
        val activeRoomId = current.confirmedRoomId
        stop()
        return activeRoomId
    }

    fun clearRoomIfConfirmed(roomId: Long) {
        val current = _status.value
        if (current.confirmedRoomId == roomId) {
            hysteresis.reset()
            _status.value = current.copy(
                confirmedRoomId = null,
                confirmedRoomName = null,
                lastConfidence = null,
                holdingDueToSignalDrop = false
            )
        }
    }

    /**
     * Triggers a single immediate room evaluation (e.g., manual "Check Now" or Wi-Fi BSSID change).
     */
    fun triggerManualCheck() {
        if (monitoringBuildingId == null) return
        scope.launch { evaluateOnce(motionTriggered = true) }
    }

    /**
     * Guided 5–8 s room capture helper used by Phase 5's Mark Current Room flow.
     */
    suspend fun captureRoomFingerprint(
        sampleCount: Int = 3,
        intervalMillis: Long = 1600L,
        onProgress: (step: Int, total: Int, apCount: Int) -> Unit = { _, _, _ -> }
    ): CapturedFingerprintResult {
        val total = sampleCount.coerceIn(1, 6)
        val collected = mutableListOf<IndoorScanSample>()
        repeat(total) { index ->
            val pressure = barometerReader.readOnce()
            val sample = signalProvider.scanOnce(pressure)
            collected.add(sample)
            onProgress(index + 1, total, sample.readings.size)
            if (index < total - 1) delay(intervalMillis)
        }
        val (meanRssi, avgPressure) = RoomClassifier.aggregateWifiSamples(collected)
        return CapturedFingerprintResult(
            meanRssiByBssid = meanRssi,
            pressureHpa = avgPressure,
            sampleCount = collected.size
        )
    }

    private suspend fun evaluateOnce(motionTriggered: Boolean) {
        val buildingId = monitoringBuildingId ?: return
        val profiles = roomRepository.getRoomProfilesForBuildingSync(buildingId)
        if (profiles.isEmpty()) {
            _status.value = _status.value.copy(
                lastCheckedAtMillis = System.currentTimeMillis(),
                lastScanApCount = 0
            )
            return
        }

        val pressure = barometerReader.readOnce()
        val sample = signalProvider.scanOnce(pressure)
        val currentRoomId = _status.value.confirmedRoomId
        val result = classifier.classify(
            sample = sample,
            profiles = profiles,
            currentlyInsideRoom = currentRoomId != null
        )

        val now = System.currentTimeMillis()
        when (result) {
            is RoomMatchResult.Matched -> {
                val confirmedId = hysteresis.observe(result.room.id)
                _status.value = _status.value.copy(
                    lastConfidence = result.confidence,
                    lastScanApCount = sample.readings.size,
                    lastCheckedAtMillis = now,
                    holdingDueToSignalDrop = false
                )

                // If we already confirmed this exact room and confidence is high, gently EMA-adapt drift
                if (currentRoomId == result.room.id && result.confidence >= 0.72f && selfLearningEnabled()) {
                    val refMap = profiles.firstOrNull { it.room.id == result.room.id }?.fingerprints
                    if (!refMap.isNullOrEmpty()) {
                        val updated = RoomClassifier.emaUpdateFingerprint(refMap, sample.readings)
                        roomRepository.updateRoomFingerprints(result.room.id, updated)
                    }
                }

                if (confirmedId != null && confirmedId != currentRoomId) {
                    if (currentRoomId != null) {
                        roomRepository.recordTransition(currentRoomId, confirmedId)
                    }
                    _status.value = _status.value.copy(
                        confirmedRoomId = result.room.id,
                        confirmedRoomName = result.room.name
                    )
                    applyRoomToStateMachine(previousRoomId = currentRoomId, room = result.room)
                }
            }

            is RoomMatchResult.Ambiguous,
            is RoomMatchResult.SignalDropped -> {
                // Hold current room state until motion + a valid new zone is confirmed!
                if (currentRoomId != null) {
                    zoneCoordinator.onSignalDropDetected(motionConfirmed = motionTriggered)
                    _status.value = _status.value.copy(
                        holdingDueToSignalDrop = true,
                        lastScanApCount = sample.readings.size,
                        lastCheckedAtMillis = now
                    )
                } else {
                    _status.value = _status.value.copy(
                        lastScanApCount = sample.readings.size,
                        lastCheckedAtMillis = now
                    )
                }
            }

            RoomMatchResult.NoMatch -> {
                hysteresis.reset()
                _status.value = _status.value.copy(
                    lastConfidence = null,
                    lastScanApCount = sample.readings.size,
                    lastCheckedAtMillis = now
                )
            }
        }
    }

    private fun armMotionGateIfActive() {
        val activeBuilding = monitoringBuildingId ?: return
        motionGate.arm {
            if (monitoringBuildingId != activeBuilding) return@arm
            monitorJob?.cancel()
            monitorJob = scope.launch {
                // Short settle delay so the phone stops mid-walk and scans inside the destination room
                delay(SETTLE_AFTER_MOTION_MS)
                evaluateOnce(motionTriggered = true)
                armMotionGateIfActive()
            }
        }
    }

    private fun applyRoomToStateMachine(previousRoomId: Long?, room: RoomZone) {
        if (previousRoomId != null && previousRoomId != room.id) {
            zoneCoordinator.onRoomTransitioned(previousRoomId, room)
        } else {
            zoneCoordinator.onRoomEntered(room)
        }
    }

    private companion object {
        const val SETTLE_AFTER_MOTION_MS = 4500L
    }
}
