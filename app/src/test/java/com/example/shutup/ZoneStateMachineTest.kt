package com.example.shutup

import com.example.shutup.domain.engine.ZoneDecision
import com.example.shutup.domain.engine.ZoneEngineState
import com.example.shutup.domain.engine.ZoneStateMachine
import com.example.shutup.domain.model.SoundStateSnapshot
import com.example.shutup.platform.QuietMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoneStateMachineTest {

    private val machine = ZoneStateMachine()
    private val normalSound = SoundStateSnapshot(ringerMode = 2, interruptionFilter = 1)

    @Test
    fun enterAppliesModeAndExitAlwaysAppliesAppDefault() {
        val (enteredState, enterDecision) = machine.onZoneConfirmedEnter(
            state = ZoneEngineState(),
            zoneKey = "building_1",
            zoneName = "Library",
            targetMode = QuietMode.VIBRATE,
            currentSoundState = SoundStateSnapshot(ringerMode = 1, interruptionFilter = 2)
        )
        assertTrue(enterDecision is ZoneDecision.ApplyMode)
        assertEquals(QuietMode.VIBRATE, (enterDecision as ZoneDecision.ApplyMode).mode)
        assertEquals(QuietMode.VIBRATE, enteredState.appliedMode)
        assertTrue(enteredState.appliedByShutUp)

        val (exitedState, exitDecision) = machine.onZoneConfirmedExit(
            state = enteredState,
            exitedZoneKey = "building_1",
            appDefaultMode = QuietMode.RING
        )
        assertTrue(exitDecision is ZoneDecision.ApplyAppDefault)
        assertEquals(QuietMode.RING, (exitDecision as ZoneDecision.ApplyAppDefault).mode)
        assertEquals(null, exitedState.activeZoneKey)
        assertEquals(null, exitedState.appliedMode)
        assertFalse(exitedState.appliedByShutUp)
    }

    @Test
    fun manualOverrideHoldsInSameRoomUntilOtherRoomOrZoneExit() {
        val (enteredState, _) = machine.onZoneConfirmedEnter(
            state = ZoneEngineState(),
            zoneKey = "room_42",
            zoneName = "Lecture Hall B",
            targetMode = QuietMode.SILENT,
            currentSoundState = normalSound
        )

        val (pausedState, pauseDecision) = machine.onUserManualModeChange(enteredState)
        assertTrue(pauseDecision is ZoneDecision.PausedByManualOverride)
        assertFalse(pausedState.appliedByShutUp)
        assertEquals(null, pausedState.appliedMode)
        assertTrue("room_42" in pausedState.pausedZoneKeys)

        // Re-evaluating the same room must stay paused
        val (_, recheckDecision) = machine.onZoneConfirmedEnter(
            state = pausedState,
            zoneKey = "room_42",
            zoneName = "Lecture Hall B",
            targetMode = QuietMode.SILENT,
            currentSoundState = normalSound
        )
        assertEquals(ZoneDecision.NoOp, recheckDecision)

        // Going outside any zone clears the pause AND applies the app default mode
        val (exitedState, exitDecision) = machine.onZoneConfirmedExit(
            state = pausedState,
            exitedZoneKey = "room_42",
            appDefaultMode = QuietMode.VIBRATE
        )
        assertTrue(exitDecision is ZoneDecision.ApplyAppDefault)
        assertEquals(QuietMode.VIBRATE, (exitDecision as ZoneDecision.ApplyAppDefault).mode)
        assertFalse("room_42" in exitedState.pausedZoneKeys)

        // Re-entering later resumes automation cleanly
        val (_, reenterDecision) = machine.onZoneConfirmedEnter(
            state = exitedState,
            zoneKey = "room_42",
            zoneName = "Lecture Hall B",
            targetMode = QuietMode.SILENT,
            currentSoundState = normalSound
        )
        assertTrue(reenterDecision is ZoneDecision.ApplyMode)
    }

    @Test
    fun buildingFullExitAtomicallyClearsRoomAndBuildingToAppDefault() {
        val (inRoom, _) = machine.onZoneConfirmedEnter(
            state = ZoneEngineState(),
            zoneKey = "room_9",
            zoneName = "Seminar Hall",
            targetMode = QuietMode.DND,
            currentSoundState = normalSound
        )
        val (pausedInRoom, _) = machine.onUserManualModeChange(inRoom)
        val (exited, decision) = machine.onBuildingFullyExited(
            state = pausedInRoom,
            buildingZoneKey = "building_3",
            roomZoneKey = "room_9",
            fallbackZoneName = "College",
            appDefaultMode = QuietMode.RING
        )
        assertTrue(decision is ZoneDecision.ApplyAppDefault)
        assertEquals(QuietMode.RING, (decision as ZoneDecision.ApplyAppDefault).mode)
        assertTrue(exited.pausedZoneKeys.isEmpty())
        assertEquals(null, exited.activeZoneKey)
    }

    @Test
    fun signalDropHoldsCurrentRoomState() {
        val (enteredState, _) = machine.onZoneConfirmedEnter(
            state = ZoneEngineState(),
            zoneKey = "building_7",
            zoneName = "Main Block",
            targetMode = QuietMode.VIBRATE,
            currentSoundState = normalSound
        )

        val (holdingState, dropDecision) = machine.onSignalDropOrAmbiguous(
            state = enteredState,
            motionConfirmed = false
        )
        assertTrue(dropDecision is ZoneDecision.HoldState)
        assertTrue(holdingState.holdingDueToSignalDrop)
        assertEquals("building_7", holdingState.activeZoneKey)
        assertTrue(holdingState.appliedByShutUp)

        val (motionHoldingState, motionDropDecision) = machine.onSignalDropOrAmbiguous(
            state = holdingState,
            motionConfirmed = true
        )
        assertTrue(motionDropDecision is ZoneDecision.HoldState)
        assertEquals("building_7", motionHoldingState.activeZoneKey)
    }

    @Test
    fun ringModeParsesAndAppliesInsideCorridorRoom() {
        assertEquals(QuietMode.RING, QuietMode.fromStorageKey("ring"))
        val (_, decision) = machine.onZoneConfirmedEnter(
            state = ZoneEngineState(),
            zoneKey = "room_99",
            zoneName = "Canteen",
            targetMode = QuietMode.RING,
            currentSoundState = SoundStateSnapshot(ringerMode = 1, interruptionFilter = 1)
        )
        assertTrue(decision is ZoneDecision.ApplyMode)
        assertEquals(QuietMode.RING, (decision as ZoneDecision.ApplyMode).mode)
    }

    @Test
    fun roomTransitionClearsPauseWithoutLosingPreEntrySnapshot() {
        val (inRoomA, _) = machine.onZoneConfirmedEnter(
            state = ZoneEngineState(),
            zoneKey = "room_1",
            zoneName = "Lab 101",
            targetMode = QuietMode.SILENT,
            currentSoundState = normalSound
        )
        val (pausedA, _) = machine.onUserManualModeChange(inRoomA)
        assertTrue("room_1" in pausedA.pausedZoneKeys)

        val cleared = machine.clearPausedZone(pausedA, "room_1")
        assertFalse("room_1" in cleared.pausedZoneKeys)

        val (inRoomB, enterB) = machine.onZoneConfirmedEnter(
            state = cleared,
            zoneKey = "room_2",
            zoneName = "Library",
            targetMode = QuietMode.DND,
            currentSoundState = SoundStateSnapshot(ringerMode = 2, interruptionFilter = 1)
        )
        assertTrue(enterB is ZoneDecision.ApplyMode)
        assertEquals(normalSound, inRoomB.previousSoundState)

        // Returning directly to room_1 later applies automation again
        val (_, reenterA) = machine.onZoneConfirmedEnter(
            state = inRoomB,
            zoneKey = "room_1",
            zoneName = "Lab 101",
            targetMode = QuietMode.SILENT,
            currentSoundState = normalSound
        )
        assertTrue(reenterA is ZoneDecision.ApplyMode)
        assertEquals(normalSound, (reenterA as ZoneDecision.ApplyMode).saveSnapshot)
    }
}
