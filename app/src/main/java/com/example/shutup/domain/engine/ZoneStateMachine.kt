package com.example.shutup.domain.engine

import com.example.shutup.domain.model.SoundStateSnapshot
import com.example.shutup.platform.QuietMode

data class ZoneEngineState(
    val activeZoneKey: String? = null,
    val activeZoneName: String? = null,
    val appliedByShutUp: Boolean = false,
    val previousSoundState: SoundStateSnapshot? = null,
    val pausedZoneKeys: Set<String> = emptySet(),
    val holdingDueToSignalDrop: Boolean = false
)

sealed interface ZoneDecision {
    data object NoOp : ZoneDecision

    data class ApplyMode(
        val zoneKey: String,
        val zoneName: String,
        val mode: QuietMode,
        val saveSnapshot: SoundStateSnapshot?
    ) : ZoneDecision

    data class RestorePrevious(
        val exitedZoneKey: String,
        val exitedZoneName: String,
        val snapshotToRestore: SoundStateSnapshot
    ) : ZoneDecision

    data class PausedByManualOverride(
        val zoneKey: String,
        val zoneName: String
    ) : ZoneDecision

    data class HoldState(
        val zoneKey: String,
        val zoneName: String,
        val reason: String
    ) : ZoneDecision
}

/**
 * Pure Kotlin state machine enforcing:
 * 1. Safe pre-entry sound state snapshot & restore.
 * 2. Manual override pauses automation for that room/zone until exit & re-entry.
 * 3. Signal/router drop holds the current room state until motion + a valid new zone is confirmed.
 */
class ZoneStateMachine {

    fun onZoneConfirmedEnter(
        state: ZoneEngineState,
        zoneKey: String,
        zoneName: String,
        targetMode: QuietMode,
        currentSoundState: SoundStateSnapshot
    ): Pair<ZoneEngineState, ZoneDecision> {
        // Respect manual override until the user leaves and re-enters this zone.
        if (zoneKey in state.pausedZoneKeys) {
            return state.copy(
                activeZoneKey = zoneKey,
                activeZoneName = zoneName,
                holdingDueToSignalDrop = false
            ) to ZoneDecision.NoOp
        }

        // Already actively applied for this exact zone.
        if (state.activeZoneKey == zoneKey && state.appliedByShutUp) {
            return state.copy(holdingDueToSignalDrop = false) to ZoneDecision.NoOp
        }

        val snapshotToSave = if (!state.appliedByShutUp) currentSoundState else state.previousSoundState
        val nextState = state.copy(
            activeZoneKey = zoneKey,
            activeZoneName = zoneName,
            appliedByShutUp = true,
            previousSoundState = snapshotToSave,
            holdingDueToSignalDrop = false
        )
        return nextState to ZoneDecision.ApplyMode(
            zoneKey = zoneKey,
            zoneName = zoneName,
            mode = targetMode,
            saveSnapshot = snapshotToSave
        )
    }

    fun onUserManualModeChange(state: ZoneEngineState): Pair<ZoneEngineState, ZoneDecision> {
        val zoneKey = state.activeZoneKey ?: return state to ZoneDecision.NoOp
        if (!state.appliedByShutUp) return state to ZoneDecision.NoOp

        val zoneName = state.activeZoneName ?: zoneKey
        val nextState = state.copy(
            appliedByShutUp = false,
            previousSoundState = null,
            pausedZoneKeys = state.pausedZoneKeys + zoneKey
        )
        return nextState to ZoneDecision.PausedByManualOverride(zoneKey, zoneName)
    }

    /**
     * Called when Wi-Fi APs temporarily vanish (e.g., router restart) or confidence is ambiguous.
     * Never unmutes unless motion + a valid new zone / confirmed building exit arrives.
     */
    fun onSignalDropOrAmbiguous(
        state: ZoneEngineState,
        motionConfirmed: Boolean,
        reason: String = "Router/AP signal temporarily unavailable"
    ): Pair<ZoneEngineState, ZoneDecision> {
        val zoneKey = state.activeZoneKey ?: return state to ZoneDecision.NoOp
        val zoneName = state.activeZoneName ?: zoneKey
        if (!motionConfirmed) {
            return state.copy(holdingDueToSignalDrop = true) to ZoneDecision.HoldState(
                zoneKey = zoneKey,
                zoneName = zoneName,
                reason = reason
            )
        }
        return state.copy(holdingDueToSignalDrop = true) to ZoneDecision.HoldState(
            zoneKey = zoneKey,
            zoneName = zoneName,
            reason = "Motion detected; awaiting valid zone confirmation"
        )
    }

    fun onZoneConfirmedExit(
        state: ZoneEngineState,
        exitedZoneKey: String
    ): Pair<ZoneEngineState, ZoneDecision> {
        val clearedPaused = state.pausedZoneKeys - exitedZoneKey
        if (state.activeZoneKey != exitedZoneKey) {
            return state.copy(pausedZoneKeys = clearedPaused) to ZoneDecision.NoOp
        }

        val zoneName = state.activeZoneName ?: exitedZoneKey
        val snapshot = state.previousSoundState
        val shouldRestore = state.appliedByShutUp && snapshot != null

        val nextState = state.copy(
            activeZoneKey = null,
            activeZoneName = null,
            appliedByShutUp = false,
            previousSoundState = null,
            pausedZoneKeys = clearedPaused,
            holdingDueToSignalDrop = false
        )

        return if (shouldRestore) {
            nextState to ZoneDecision.RestorePrevious(
                exitedZoneKey = exitedZoneKey,
                exitedZoneName = zoneName,
                snapshotToRestore = snapshot
            )
        } else {
            nextState to ZoneDecision.NoOp
        }
    }

    /**
     * Clears a room's manual-override pause when transitioning directly into a different room
     * without briefly restoring the pre-building sound mode between rooms.
     */
    fun clearPausedZone(state: ZoneEngineState, zoneKey: String): ZoneEngineState {
        if (zoneKey !in state.pausedZoneKeys) return state
        return state.copy(pausedZoneKeys = state.pausedZoneKeys - zoneKey)
    }
}
