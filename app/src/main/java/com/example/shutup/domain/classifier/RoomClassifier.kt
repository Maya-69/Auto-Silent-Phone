package com.example.shutup.domain.classifier

import com.example.shutup.data.repository.RoomProfile
import com.example.shutup.domain.model.RoomZone
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

data class WifiApReading(
    val bssid: String,
    val ssid: String? = null,
    val rssiDbm: Int,
    val frequencyMhz: Int = 2412
)

data class IndoorScanSample(
    val readings: List<WifiApReading>,
    val pressureHpa: Float? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isFresh: Boolean = true,
    val diagnosticMessage: String? = null
)

sealed interface RoomMatchResult {
    data class Matched(
        val room: RoomZone,
        val confidence: Float,
        val distanceDbm: Float,
        val sharedApCount: Int
    ) : RoomMatchResult

    data class Ambiguous(
        val topRoom: RoomZone,
        val runnerUpRoom: RoomZone,
        val margin: Float
    ) : RoomMatchResult

    /**
     * Triggered when APs vanish (e.g., router restart / Wi-Fi temporarily off) while inside a zone.
     * Caller MUST hold the current room state until motion + a valid new zone is confirmed.
     */
    data class SignalDropped(val reason: String) : RoomMatchResult

    data object NoMatch : RoomMatchResult
}

/**
 * Pure Kotlin Multi-AP Wi-Fi RSSI fingerprint classifier with optional barometer floor assist.
 * Zero BLE dependencies in v1; clean extension point for future signal vectors.
 */
class RoomClassifier(
    private val minSharedApRatio: Float = 0.25f,
    private val maxDistanceDbm: Float = 20.0f,
    private val minConfidence: Float = 0.40f,
    private val minTieMargin: Float = 0.08f,
    private val floorPressureThresholdHpa: Float = 0.90f,
    private val missingFloorDbm: Float = -95f
) {

    fun classify(
        sample: IndoorScanSample,
        profiles: List<RoomProfile>,
        currentlyInsideRoom: Boolean
    ): RoomMatchResult {
        val enabledProfiles = profiles.filter { it.room.enabled && it.fingerprints.isNotEmpty() }
        if (enabledProfiles.isEmpty()) return RoomMatchResult.NoMatch

        // Normalize live readings keeping the strongest observation per BSSID
        val liveByBssid = normalizeReadings(sample.readings)

        if (liveByBssid.isEmpty()) {
            return if (currentlyInsideRoom) {
                RoomMatchResult.SignalDropped("No visible Wi-Fi access points")
            } else {
                RoomMatchResult.NoMatch
            }
        }

        data class Scored(
            val room: RoomZone,
            val distanceDbm: Float,
            val confidence: Float,
            val sharedCount: Int,
            val overlapRatio: Float
        )

        // Only apply barometer floor penalties when saved rooms span multiple floors,
        // so normal weather/AC drift never penalizes same-floor rooms.
        val hasMultipleFloors = enabledProfiles.map { it.room.floorNumber }.distinct().size > 1

        val scored = enabledProfiles.mapNotNull { profile ->
            val fp = profile.fingerprints
            val sharedBssids = fp.keys.intersect(liveByBssid.keys)
            val overlapRatio = sharedBssids.size.toFloat() / max(1, fp.size).toFloat()
            if (sharedBssids.isEmpty() || overlapRatio < minSharedApRatio) {
                return@mapNotNull null
            }

            var weightedSqSum = 0.0
            var weightSum = 0.0

            // Evaluate shared APs (stronger APs carry slightly higher reliability weight)
            for (bssid in sharedBssids) {
                val refRssi = fp[bssid] ?: continue
                val liveRssi = liveByBssid[bssid] ?: continue
                val diff = (liveRssi - refRssi).toDouble()
                val weight = signalWeight(max(refRssi, liveRssi))
                weightedSqSum += weight * diff * diff
                weightSum += weight
            }

            // Penalize strongly expected APs that disappeared in this room scan (gentle weight so 1 dropped 5 GHz AP won't break a match)
            for ((bssid, refRssi) in fp) {
                if (bssid in liveByBssid || refRssi < -76f) continue
                val diff = (missingFloorDbm - refRssi).toDouble()
                val weight = 0.45 * signalWeight(refRssi)
                weightedSqSum += weight * diff * diff
                weightSum += weight
            }

            if (weightSum <= 0.0) return@mapNotNull null
            val rawRmseDbm = sqrt(weightedSqSum / weightSum).toFloat()

            // Blend with mean-centered relative RSSI pattern matching when 2+ APs are shared,
            // so hand grip/pocket orientation shifts don't hide adjacent rooms 5-10 steps apart.
            var rmseDbm = if (sharedBssids.size >= 2) {
                val refMean = sharedBssids.mapNotNull { fp[it] }.average()
                val liveMean = sharedBssids.mapNotNull { liveByBssid[it] }.average()
                var centeredSq = 0.0
                for (bssid in sharedBssids) {
                    val r = (fp[bssid] ?: continue) - refMean
                    val l = (liveByBssid[bssid] ?: continue) - liveMean
                    val d = l - r
                    centeredSq += d * d
                }
                val centeredRmse = sqrt(centeredSq / sharedBssids.size).toFloat()
                rawRmseDbm * 0.68f + centeredRmse * 0.32f
            } else {
                rawRmseDbm
            }

            // Barometer floor differentiation (only when multiple floors exist)
            if (hasMultipleFloors) {
                val refPressure = profile.room.pressureHpa
                val livePressure = sample.pressureHpa
                if (refPressure != null && livePressure != null) {
                    val deltaHpa = abs(livePressure - refPressure)
                    if (deltaHpa > floorPressureThresholdHpa) {
                        rmseDbm += 10.0f
                    }
                }
            }

            val rawConfidence = exp(-(rmseDbm / 11.5f).toDouble()).toFloat()
            val coverageBoost = (0.75f + 0.25f * overlapRatio).coerceAtMost(1f)
            val confidence = (rawConfidence * coverageBoost).coerceIn(0f, 1f)

            Scored(
                room = profile.room,
                distanceDbm = rmseDbm,
                confidence = confidence,
                sharedCount = sharedBssids.size,
                overlapRatio = overlapRatio
            )
        }.sortedByDescending { it.confidence }

        if (scored.isEmpty()) {
            return if (currentlyInsideRoom) {
                RoomMatchResult.SignalDropped("Saved room APs temporarily missing")
            } else {
                RoomMatchResult.NoMatch
            }
        }

        val best = scored.first()
        if (best.distanceDbm > maxDistanceDbm || best.confidence < minConfidence) {
            return if (currentlyInsideRoom) {
                RoomMatchResult.SignalDropped("Low confidence match; holding current room")
            } else {
                RoomMatchResult.NoMatch
            }
        }

        if (scored.size >= 2) {
            val runnerUp = scored[1]
            val margin = best.confidence - runnerUp.confidence
            if (margin < minTieMargin && runnerUp.confidence >= minConfidence) {
                return RoomMatchResult.Ambiguous(
                    topRoom = best.room,
                    runnerUpRoom = runnerUp.room,
                    margin = margin
                )
            }
        }

        return RoomMatchResult.Matched(
            room = best.room,
            confidence = best.confidence,
            distanceDbm = best.distanceDbm,
            sharedApCount = best.sharedCount
        )
    }

    private fun signalWeight(rssiDbm: Float): Double =
        ((rssiDbm + 105f) / 60f).coerceIn(0.35f, 1.4f).toDouble()

    companion object {
        fun normalizeReadings(readings: List<WifiApReading>): Map<String, Float> {
            val result = mutableMapOf<String, Float>()
            for (r in readings) {
                val bssid = r.bssid.trim().lowercase()
                if (bssid.isEmpty()) continue
                val rssi = r.rssiDbm.toFloat().coerceIn(-110f, -10f)
                val existing = result[bssid]
                if (existing == null || rssi > existing) {
                    result[bssid] = rssi
                }
            }
            return result
        }

        /**
         * Combines multiple Wi-Fi scan bursts captured while standing inside a room (5–8 s).
         */
        fun aggregateWifiSamples(samples: List<IndoorScanSample>): Pair<Map<String, Float>, Float?> {
            if (samples.isEmpty()) return emptyMap<String, Float>() to null
            val valuesByBssid = mutableMapOf<String, MutableList<Float>>()
            val pressures = mutableListOf<Float>()

            for (sample in samples) {
                sample.pressureHpa?.takeIf { it.isFinite() }?.let(pressures::add)
                for ((bssid, rssi) in normalizeReadings(sample.readings)) {
                    valuesByBssid.getOrPut(bssid) { mutableListOf() }.add(rssi)
                }
            }

            // Require APs to appear in at least half of samples (or once if single sample) to filter passing hotspots
            val minAppearances = if (samples.size >= 3) (samples.size + 1) / 2 else 1
            val meanMap = valuesByBssid
                .filterValues { it.size >= minAppearances }
                .mapValues { (_, list) -> list.average().toFloat() }
            val avgPressure = if (pressures.isNotEmpty()) pressures.average().toFloat() else null
            return meanMap to avgPressure
        }

        /**
         * Smoothly adapts an existing room fingerprint using Exponential Moving Average (EMA).
         * Caps drift per update to avoid corrupting a room from one anomalous scan.
         */
        fun emaUpdateFingerprint(
            existing: Map<String, Float>,
            liveReadings: List<WifiApReading>,
            alpha: Float = 0.12f
        ): Map<String, Float> {
            val safeAlpha = alpha.coerceIn(0.02f, 0.35f)
            val live = normalizeReadings(liveReadings)
            if (live.isEmpty()) return existing

            val updated = existing.toMutableMap()
            for ((bssid, existingRssi) in existing) {
                val liveRssi = live[bssid] ?: continue
                val delta = (liveRssi - existingRssi).coerceIn(-12f, 12f)
                updated[bssid] = (existingRssi + safeAlpha * delta).coerceIn(-110f, -10f)
            }
            return updated
        }
    }
}

/**
 * Doorway anti-flip-flop hysteresis tracker.
 * Requires consecutive agreeing candidate room IDs before confirming a transition.
 */
class HysteresisTracker(private val requiredConsecutive: Int = 2) {
    private var lastCandidateRoomId: Long? = null
    private var streakCount: Int = 0

    fun observe(candidateRoomId: Long?): Long? {
        if (candidateRoomId == null) {
            reset()
            return null
        }
        if (candidateRoomId == lastCandidateRoomId) {
            streakCount += 1
        } else {
            lastCandidateRoomId = candidateRoomId
            streakCount = 1
        }
        return if (streakCount >= requiredConsecutive) candidateRoomId else null
    }

    fun reset() {
        lastCandidateRoomId = null
        streakCount = 0
    }
}
