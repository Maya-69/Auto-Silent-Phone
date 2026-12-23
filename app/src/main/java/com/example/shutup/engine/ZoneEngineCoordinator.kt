package com.example.shutup.engine

import com.example.shutup.data.repository.ShutUpRepository
import com.example.shutup.domain.engine.ZoneDecision
import com.example.shutup.domain.engine.ZoneEngineState
import com.example.shutup.domain.engine.ZoneStateMachine
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.domain.model.QuietEventType
import com.example.shutup.domain.model.SoundStateSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates the pure ZoneStateMachine with SQLite persistence and AudioModeController.
 * Survives process death so manual override pauses and previous sound states are never lost.
 */
class ZoneEngineCoordinator(
    private val repository: ShutUpRepository,
    private val audioController: AudioModeController,
    private val defaultAppModeProvider: () -> com.example.shutup.platform.QuietMode = {
        com.example.shutup.platform.QuietMode.RING
    },
    private val manualOverrideEnabledProvider: () -> Boolean = { true },
    private val stateMachine: ZoneStateMachine = ZoneStateMachine()
) {
    private val lock = Any()

    private val _engineState = MutableStateFlow(loadState())
    val engineState: StateFlow<ZoneEngineState> = _engineState.asStateFlow()

    fun onBuildingEntered(building: BuildingZone) = synchronized(lock) {
        if (!building.enabled) return@synchronized
        val current = _engineState.value
        val snapshot = audioController.currentSnapshot()
        val (next, decision) = stateMachine.onZoneConfirmedEnter(
            state = current,
            zoneKey = building.geofenceRequestId,
            zoneName = building.name,
            targetMode = building.quietMode,
            currentSoundState = snapshot
        )
        persistAndEmit(next)
        repository.recordEvent(
            zoneKey = building.geofenceRequestId,
            zoneName = building.name,
            type = QuietEventType.ENTERED_BUILDING,
            detail = "Target mode: ${building.quietMode.displayName}"
        )
        executeDecision(decision)
    }

    fun onBuildingExited(
        buildingId: Long,
        fallbackName: String = "Saved location",
        exitedRoomId: Long? = null
    ) = synchronized(lock) {
        val zoneKey = "building_$buildingId"
        val roomKey = exitedRoomId?.let { "room_$it" }
        val current = _engineState.value
        val (next, decision) = stateMachine.onBuildingFullyExited(
            state = current,
            buildingZoneKey = zoneKey,
            roomZoneKey = roomKey,
            fallbackZoneName = fallbackName,
            appDefaultMode = defaultAppModeProvider()
        )
        persistAndEmit(next)
        repository.recordEvent(
            zoneKey = zoneKey,
            zoneName = current.activeZoneName ?: fallbackName,
            type = QuietEventType.EXITED_BUILDING,
            detail = "Left zone; applying app default (${defaultAppModeProvider().displayName})"
        )
        executeDecision(decision)
    }

    /**
     * When the user leaves a mapped room (or enters a building outside any mapped room),
     * switch smoothly to that building's default sound mode (e.g., College -> Vibrate, Home -> Ring).
     */
    fun onLeftRoomToBuildingDefault(
        exitedRoomId: Long?,
        building: BuildingZone
    ) = synchronized(lock) {
        if (!building.enabled) return@synchronized
        var current = _engineState.value
        if (exitedRoomId != null) {
            val cleared = stateMachine.clearPausedZone(current, "room_$exitedRoomId")
            if (cleared !== current) {
                current = cleared
                persistAndEmit(current)
            }
        }
        val snapshot = audioController.currentSnapshot()
        val (next, decision) = stateMachine.onZoneConfirmedEnter(
            state = current,
            zoneKey = building.geofenceRequestId,
            zoneName = building.name,
            targetMode = building.quietMode,
            currentSoundState = snapshot
        )
        persistAndEmit(next)
        executeDecision(decision)
    }

    fun onRoomEntered(room: com.example.shutup.domain.model.RoomZone, parentBuildingId: Long? = null) = synchronized(lock) {
        if (!room.enabled) return@synchronized
        var current = _engineState.value
        if (parentBuildingId != null) {
            val cleared = stateMachine.clearPausedZone(current, "building_$parentBuildingId")
            if (cleared !== current) {
                current = cleared
                persistAndEmit(current)
            }
        }
        val zoneKey = "room_${room.id}"
        val snapshot = audioController.currentSnapshot()
        val (next, decision) = stateMachine.onZoneConfirmedEnter(
            state = current,
            zoneKey = zoneKey,
            zoneName = room.name,
            targetMode = room.quietMode,
            currentSoundState = snapshot
        )
        persistAndEmit(next)
        executeDecision(decision)
    }

    fun onRoomExited(roomId: Long, fallbackBuilding: BuildingZone? = null) = synchronized(lock) {
        val zoneKey = "room_$roomId"
        val current = _engineState.value
        if (fallbackBuilding != null && fallbackBuilding.enabled) {
            val cleared = stateMachine.clearPausedZone(current, zoneKey)
            val snapshot = audioController.currentSnapshot()
            val (next, decision) = stateMachine.onZoneConfirmedEnter(
                state = cleared,
                zoneKey = fallbackBuilding.geofenceRequestId,
                zoneName = fallbackBuilding.name,
                targetMode = fallbackBuilding.quietMode,
                currentSoundState = snapshot
            )
            persistAndEmit(next)
            executeDecision(decision)
            return@synchronized
        }
        val (next, decision) = stateMachine.onZoneConfirmedExit(
            state = current,
            exitedZoneKey = zoneKey,
            appDefaultMode = defaultAppModeProvider()
        )
        persistAndEmit(next)
        executeDecision(decision)
    }

    fun onRoomTransitioned(fromRoomId: Long, toRoom: com.example.shutup.domain.model.RoomZone) = synchronized(lock) {
        val cleared = stateMachine.clearPausedZone(_engineState.value, "room_$fromRoomId")
        if (cleared !== _engineState.value) {
            persistAndEmit(cleared)
        }
        if (!toRoom.enabled) return@synchronized
        val zoneKey = "room_${toRoom.id}"
        val current = _engineState.value
        val snapshot = audioController.currentSnapshot()
        val (next, decision) = stateMachine.onZoneConfirmedEnter(
            state = current,
            zoneKey = zoneKey,
            zoneName = toRoom.name,
            targetMode = toRoom.quietMode,
            currentSoundState = snapshot
        )
        persistAndEmit(next)
        executeDecision(decision)
    }

    fun onExternalSoundModeChanged() = synchronized(lock) {
        if (!manualOverrideEnabledProvider()) return@synchronized
        if (audioController.isLikelySelfChange()) return@synchronized
        val current = _engineState.value
        // Ignore sticky/redundant OS broadcasts when the phone is still in the mode ShutUp applied.
        val appliedMode = current.appliedMode
        if (current.appliedByShutUp && appliedMode != null && audioController.matchesMode(appliedMode)) {
            return@synchronized
        }
        val (next, decision) = stateMachine.onUserManualModeChange(current)
        if (decision != ZoneDecision.NoOp) {
            persistAndEmit(next)
            executeDecision(decision)
        }
    }

    fun onSignalDropDetected(motionConfirmed: Boolean) = synchronized(lock) {
        val current = _engineState.value
        val (next, decision) = stateMachine.onSignalDropOrAmbiguous(current, motionConfirmed)
        if (decision is ZoneDecision.HoldState) {
            persistAndEmit(next)
            repository.recordEvent(
                zoneKey = decision.zoneKey,
                zoneName = decision.zoneName,
                type = QuietEventType.HOLD_STATE_AP_DROP,
                detail = decision.reason
            )
        }
    }

    private fun executeDecision(decision: ZoneDecision) {
        when (decision) {
            ZoneDecision.NoOp -> Unit
            is ZoneDecision.ApplyMode -> {
                val applied = audioController.applyMode(decision.mode)
                repository.recordEvent(
                    zoneKey = decision.zoneKey,
                    zoneName = decision.zoneName,
                    type = QuietEventType.APPLIED_MODE,
                    detail = if (applied) "Switched to ${decision.mode.displayName}"
                    else "Could not apply ${decision.mode.displayName} (check DND permission)"
                )
            }
            is ZoneDecision.RestorePrevious -> {
                val restored = audioController.restoreSnapshot(decision.snapshotToRestore)
                repository.recordEvent(
                    zoneKey = decision.exitedZoneKey,
                    zoneName = decision.exitedZoneName,
                    type = QuietEventType.RESTORED_MODE,
                    detail = if (restored) "Restored previous sound mode"
                    else "Could not restore previous mode"
                )
            }
            is ZoneDecision.ApplyAppDefault -> {
                val applied = audioController.applyMode(decision.mode)
                repository.recordEvent(
                    zoneKey = decision.exitedZoneKey,
                    zoneName = decision.exitedZoneName,
                    type = QuietEventType.RESTORED_MODE,
                    detail = if (applied) "Outside zone: switched to app default (${decision.mode.displayName})"
                    else "Could not switch to ${decision.mode.displayName} (check DND permission)"
                )
            }
            is ZoneDecision.PausedByManualOverride -> {
                repository.recordEvent(
                    zoneKey = decision.zoneKey,
                    zoneName = decision.zoneName,
                    type = QuietEventType.MANUAL_OVERRIDE_PAUSED,
                    detail = "Paused until you enter another room or exit"
                )
            }
            is ZoneDecision.HoldState -> Unit
        }
    }

    private fun persistAndEmit(state: ZoneEngineState) {
        _engineState.value = state
        repository.putEngineState(KEY_ACTIVE_ZONE, state.activeZoneKey)
        repository.putEngineState(KEY_ACTIVE_NAME, state.activeZoneName)
        repository.putEngineState(KEY_APPLIED, if (state.appliedByShutUp) "1" else "0")
        repository.putEngineState(KEY_APPLIED_MODE, state.appliedMode?.name)
        repository.putEngineState(KEY_HOLDING, if (state.holdingDueToSignalDrop) "1" else "0")
        repository.putEngineState(KEY_PAUSED_SET, state.pausedZoneKeys.joinToString(","))
        val snap = state.previousSoundState
        repository.putEngineState(
            KEY_PREV_SNAPSHOT,
            if (snap != null) "${snap.ringerMode}:${snap.interruptionFilter}" else null
        )
    }

    private fun loadState(): ZoneEngineState {
        val prevRaw = repository.getEngineState(KEY_PREV_SNAPSHOT)
        val prevSnap = prevRaw?.split(":")?.let { parts ->
            if (parts.size == 2) {
                val ringer = parts[0].toIntOrNull()
                val filter = parts[1].toIntOrNull()
                if (ringer != null && filter != null) SoundStateSnapshot(ringer, filter) else null
            } else null
        }
        val paused = repository.getEngineState(KEY_PAUSED_SET)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

        val appliedMode = repository.getEngineState(KEY_APPLIED_MODE)?.let {
            com.example.shutup.platform.QuietMode.fromStorageKey(it)
        }

        return ZoneEngineState(
            activeZoneKey = repository.getEngineState(KEY_ACTIVE_ZONE),
            activeZoneName = repository.getEngineState(KEY_ACTIVE_NAME),
            appliedByShutUp = repository.getEngineState(KEY_APPLIED) == "1",
            appliedMode = appliedMode,
            previousSoundState = prevSnap,
            pausedZoneKeys = paused,
            holdingDueToSignalDrop = repository.getEngineState(KEY_HOLDING) == "1"
        )
    }

    private companion object {
        const val KEY_ACTIVE_ZONE = "active_zone_key"
        const val KEY_ACTIVE_NAME = "active_zone_name"
        const val KEY_APPLIED = "applied_by_shutup"
        const val KEY_APPLIED_MODE = "applied_mode"
        const val KEY_HOLDING = "holding_signal_drop"
        const val KEY_PAUSED_SET = "paused_zone_keys"
        const val KEY_PREV_SNAPSHOT = "prev_sound_snapshot"
    }
}
