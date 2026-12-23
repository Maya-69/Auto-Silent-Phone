package com.example.shutup

import com.example.shutup.data.repository.RoomProfile
import com.example.shutup.domain.classifier.HysteresisTracker
import com.example.shutup.domain.classifier.IndoorScanSample
import com.example.shutup.domain.classifier.RoomClassifier
import com.example.shutup.domain.classifier.RoomMatchResult
import com.example.shutup.domain.classifier.WifiApReading
import com.example.shutup.domain.model.RoomZone
import com.example.shutup.platform.QuietMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomClassifierTest {

    private val classifier = RoomClassifier()

    private val lectureHall = RoomProfile(
        room = RoomZone(id = 1L, buildingId = 10L, floorNumber = 2, name = "Lecture Hall 204", quietMode = QuietMode.VIBRATE, pressureHpa = 1012.0f),
        fingerprints = mapOf(
            "aa:bb:cc:00:00:01" to -48f,
            "aa:bb:cc:00:00:02" to -65f,
            "aa:bb:cc:00:00:03" to -76f
        )
    )

    private val library = RoomProfile(
        room = RoomZone(id = 2L, buildingId = 10L, floorNumber = 1, name = "Central Library", quietMode = QuietMode.SILENT, pressureHpa = 1012.8f),
        fingerprints = mapOf(
            "aa:bb:cc:00:00:01" to -78f,
            "aa:bb:cc:00:00:02" to -50f,
            "aa:bb:cc:00:00:04" to -55f
        )
    )

    @Test
    fun matchesCorrectMultiApRoomWithHighConfidence() {
        val sample = IndoorScanSample(
            readings = listOf(
                WifiApReading("AA:BB:CC:00:00:01", rssiDbm = -50),
                WifiApReading("aa:bb:cc:00:00:02", rssiDbm = -64),
                WifiApReading("aa:bb:cc:00:00:03", rssiDbm = -75)
            ),
            pressureHpa = 1012.05f
        )
        val result = classifier.classify(sample, listOf(lectureHall, library), currentlyInsideRoom = false)
        assertTrue(result is RoomMatchResult.Matched)
        val matched = result as RoomMatchResult.Matched
        assertEquals(1L, matched.room.id)
        assertTrue(matched.confidence >= 0.75f)
    }

    @Test
    fun barometerDifferentiatesStackedFloors() {
        val floor1 = RoomProfile(
            room = RoomZone(id = 11L, buildingId = 10L, floorNumber = 1, name = "Room 101", pressureHpa = 1013.2f),
            fingerprints = mapOf("11:22:33:44:55:01" to -55f, "11:22:33:44:55:02" to -62f)
        )
        val floor3 = RoomProfile(
            room = RoomZone(id = 13L, buildingId = 10L, floorNumber = 3, name = "Room 301", pressureHpa = 1012.1f),
            fingerprints = mapOf("11:22:33:44:55:01" to -55f, "11:22:33:44:55:02" to -62f)
        )
        val sampleAtFloor3 = IndoorScanSample(
            readings = listOf(
                WifiApReading("11:22:33:44:55:01", rssiDbm = -55),
                WifiApReading("11:22:33:44:55:02", rssiDbm = -62)
            ),
            pressureHpa = 1012.1f
        )
        val result = classifier.classify(sampleAtFloor3, listOf(floor1, floor3), currentlyInsideRoom = false)
        assertTrue(result is RoomMatchResult.Matched)
        assertEquals(13L, (result as RoomMatchResult.Matched).room.id)
    }

    @Test
    fun routerDropTriggersSignalDroppedWhenInsideRoom() {
        val emptySample = IndoorScanSample(readings = emptyList())
        val insideResult = classifier.classify(emptySample, listOf(lectureHall), currentlyInsideRoom = true)
        assertTrue(insideResult is RoomMatchResult.SignalDropped)

        val outsideResult = classifier.classify(emptySample, listOf(lectureHall), currentlyInsideRoom = false)
        assertEquals(RoomMatchResult.NoMatch, outsideResult)
    }

    @Test
    fun tiedRoomsReturnAmbiguousToPreventFlipFlop() {
        val roomA = RoomProfile(
            room = RoomZone(id = 21L, buildingId = 10L, name = "Room A"),
            fingerprints = mapOf("aa:aa:aa:00:00:01" to -60f, "aa:aa:aa:00:00:02" to -62f)
        )
        val roomB = RoomProfile(
            room = RoomZone(id = 22L, buildingId = 10L, name = "Room B"),
            fingerprints = mapOf("aa:aa:aa:00:00:01" to -61f, "aa:aa:aa:00:00:02" to -62f)
        )
        val sample = IndoorScanSample(
            readings = listOf(
                WifiApReading("aa:aa:aa:00:00:01", rssiDbm = -60),
                WifiApReading("aa:aa:aa:00:00:02", rssiDbm = -62)
            )
        )
        val result = classifier.classify(sample, listOf(roomA, roomB), currentlyInsideRoom = false)
        assertTrue(result is RoomMatchResult.Ambiguous)
    }

    @Test
    fun hysteresisRequiresConsecutiveMatches() {
        val tracker = HysteresisTracker(requiredConsecutive = 2)
        assertNull(tracker.observe(1L))
        assertEquals(1L, tracker.observe(1L))
        // Switching to room 2 resets streak until 2 consecutive matches occur
        assertNull(tracker.observe(2L))
        assertEquals(2L, tracker.observe(2L))
        tracker.reset()
        assertNull(tracker.observe(2L))
    }

    @Test
    fun aggregateAndEmaSmoothlyUpdateFingerprints() {
        val samples = listOf(
            IndoorScanSample(listOf(WifiApReading("aa:01", rssiDbm = -50), WifiApReading("transient", rssiDbm = -88)), pressureHpa = 1012.0f),
            IndoorScanSample(listOf(WifiApReading("aa:01", rssiDbm = -54)), pressureHpa = 1012.2f),
            IndoorScanSample(listOf(WifiApReading("aa:01", rssiDbm = -52)), pressureHpa = 1012.1f)
        )
        val (agg, avgPressure) = RoomClassifier.aggregateWifiSamples(samples)
        assertEquals(-52f, agg["aa:01"]!!, 0.01f)
        assertNull(agg["transient"]) // Passing hotspot filtered out
        assertEquals(1012.1f, avgPressure!!, 0.01f)

        val updated = RoomClassifier.emaUpdateFingerprint(
            existing = mapOf("aa:01" to -50f),
            liveReadings = listOf(WifiApReading("aa:01", rssiDbm = -60)),
            alpha = 0.2f
        )
        assertEquals(-52f, updated["aa:01"]!!, 0.01f)
    }

    @Test
    fun weatherPressureDriftDoesNotBreakSameFloorMatch() {
        val room1 = RoomProfile(
            room = RoomZone(id = 31L, buildingId = 10L, floorNumber = 1, name = "Bedroom", pressureHpa = 1012.0f),
            fingerprints = mapOf("aa:11" to -48f, "aa:22" to -66f)
        )
        val room2 = RoomProfile(
            room = RoomZone(id = 32L, buildingId = 10L, floorNumber = 1, name = "Hall", pressureHpa = 1012.0f),
            fingerprints = mapOf("aa:11" to -68f, "aa:22" to -49f)
        )
        val driftedSample = IndoorScanSample(
            readings = listOf(WifiApReading("aa:11", rssiDbm = -50), WifiApReading("aa:22", rssiDbm = -67)),
            pressureHpa = 1015.0f // 3 hPa weather change on the same floor
        )
        val result = classifier.classify(driftedSample, listOf(room1, room2), currentlyInsideRoom = true)
        assertTrue(result is RoomMatchResult.Matched)
        assertEquals(31L, (result as RoomMatchResult.Matched).room.id)
    }

    @Test
    fun relativePatternMatchesAdjacentRoomsDespiteUniformGripShift() {
        val roomA = RoomProfile(
            room = RoomZone(id = 41L, buildingId = 10L, floorNumber = 1, name = "Room 101"),
            fingerprints = mapOf("aa:01" to -50f, "aa:02" to -66f, "aa:03" to -74f)
        )
        val roomB = RoomProfile(
            room = RoomZone(id = 42L, buildingId = 10L, floorNumber = 1, name = "Room 102"),
            fingerprints = mapOf("aa:01" to -64f, "aa:02" to -52f, "aa:03" to -70f)
        )
        // Uniform -6 dBm shift simulating phone placed in pocket/hand
        val shiftedInRoomA = IndoorScanSample(
            readings = listOf(
                WifiApReading("aa:01", rssiDbm = -56),
                WifiApReading("aa:02", rssiDbm = -72),
                WifiApReading("aa:03", rssiDbm = -80)
            )
        )
        val result = classifier.classify(shiftedInRoomA, listOf(roomA, roomB), currentlyInsideRoom = true)
        assertTrue(result is RoomMatchResult.Matched)
        assertEquals(41L, (result as RoomMatchResult.Matched).room.id)
    }
}
