package com.example.shutup.domain.engine

import com.example.shutup.domain.model.SoundStateSnapshot
import com.example.shutup.platform.QuietMode

data class ZoneEngineState(
    val activeZoneKey: String? = null,
    val activeZoneName: String? = null,
    val appliedByShutUp: Boolean = false,
    val appliedMode: QuietMode? = null,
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

    data class ApplyAppDefault(
        val exitedZoneKey: String,
        val exitedZoneName: String,
        val mode: QuietMode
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
 * Pure Kotlin state machine enforcing the 3-tier hierarchy:
 * 1. Inside a matched Room -> Room's configured mode.
 * 2. Inside a Building (outside any matched room) -> Building's default mode.
 * 3. Outside all saved Buildings -> App's configured default mode.
 *
 * Plus safety guarantees:
 * - Manual override pauses automation for that room/zone until moving to another room,
 *   stepping out to the building default, or leaving the building completely.
 * - Signal/router drop or ambiguous doorway holds the current room state.
 */
class ZoneStateMachine {

    fun onZoneConfirmedEnter(
        state: ZoneEngineState,
        zoneKey: String,
        zoneName: String,
        targetMode: QuietMode,
        currentSoundState: SoundStateSnapshot
    ): Pair<ZoneEngineState, ZoneDecision> {
        // Respect manual override until the user enters another room or exits the zone.
        if (zoneKey in state.pausedZoneKeys) {
            return state.copy(
                activeZoneKey = zoneKey,
                activeZoneName = zoneName,
                holdingDueToSignalDrop = false
            ) to ZoneDecision.NoOp
        }

        // Already actively applied this exact mode for this exact zone.
        if (state.activeZoneKey == zoneKey && state.appliedByShutUp && state.appliedMode == targetMode) {
            return state.copy(holdingDueToSignalDrop = false) to ZoneDecision.NoOp
        }

        val snapshotToSave = if (!state.appliedByShutUp) currentSoundState else state.previousSoundState
        val nextState = state.copy(
            activeZoneKey = zoneKey,
            activeZoneName = zoneName,
            appliedByShutUp = true,
            appliedMode = targetMode,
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
            appliedMode = null,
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
        exitedZoneKey: String,
        appDefaultMode: QuietMode = QuietMode.RING
    ): Pair<ZoneEngineState, ZoneDecision> {
        val clearedPaused = state.pausedZoneKeys - exitedZoneKey
        if (state.activeZoneKey != exitedZoneKey) {
            return state.copy(pausedZoneKeys = clearedPaused) to ZoneDecision.NoOp
        }

        val zoneName = state.activeZoneName ?: exitedZoneKey
        val nextState = state.copy(
            activeZoneKey = null,
            activeZoneName = null,
            appliedByShutUp = false,
            appliedMode = null,
            previousSoundState = null,
            pausedZoneKeys = clearedPaused,
            holdingDueToSignalDrop = false
        )

        // Exiting outside any saved zone applies the app's configured default mode.
        return nextState to ZoneDecision.ApplyAppDefault(
            exitedZoneKey = exitedZoneKey,
            exitedZoneName = zoneName,
            mode = appDefaultMode
        )
    }

    /**
     * Atomically exits both a room and its parent building (e.g. geofence EXIT)
     * so we emit exactly ONE sound-mode switch to the app default.
     */
    fun onBuildingFullyExited(
        state: ZoneEngineState,
        buildingZoneKey: String,
        roomZoneKey: String?,
        fallbackZoneName: String,
        appDefaultMode: QuietMode
    ): Pair<ZoneEngineState, ZoneDecision> {
        val keysToClear = buildSet {
            add(buildingZoneKey)
            if (roomZoneKey != null) add(roomZoneKey)
        }
        val matchesActive = state.activeZoneKey in keysToClear
        val clearedPaused = state.pausedZoneKeys - keysToClear
        if (!matchesActive && state.activeZoneKey != null) {
            return state.copy(pausedZoneKeys = clearedPaused) to ZoneDecision.NoOp
        }

        val exitedKey = state.activeZoneKey ?: buildingZoneKey
        val exitedName = state.activeZoneName ?: fallbackZoneName
        val nextState = state.copy(
            activeZoneKey = null,
            activeZoneName = null,
            appliedByShutUp = false,
            appliedMode = null,
            previousSoundState = null,
            pausedZoneKeys = clearedPaused,
            holdingDueToSignalDrop = false
        )
        return nextState to ZoneDecision.ApplyAppDefault(
            exitedZoneKey = exitedKey,
            exitedZoneName = exitedName,
            mode = appDefaultMode
        )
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
