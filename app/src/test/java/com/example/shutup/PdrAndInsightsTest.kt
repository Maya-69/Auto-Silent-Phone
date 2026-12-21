package com.example.shutup

import com.example.shutup.domain.mapping.PdrPolygonBuilder
import com.example.shutup.domain.model.QuietEvent
import com.example.shutup.domain.model.QuietEventType
import com.example.shutup.ui.insights.InsightsAggregator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdrAndInsightsTest {

    @Test
    fun pdrSquareWalkComputesNormalizedOutlineAndArea() {
        val builder = PdrPolygonBuilder(stepLengthMeters = 1.0f)
        // Walk a 4m x 4m square: North, East, South, West
        repeat(4) { builder.recordStep(0f) }
        repeat(4) { builder.recordStep(90f) }
        repeat(4) { builder.recordStep(180f) }
        repeat(4) { builder.recordStep(270f) }

        val summary = builder.buildSummary()
        assertEquals(16, summary.stepCount)
        assertEquals(16f, summary.perimeterMeters, 0.01f)
        assertEquals(16f, summary.estimatedAreaSqMeters, 0.2f)
        assertTrue(summary.normalizedPoints.all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test
    fun insightsAggregatorBuildsSevenDayBuckets() {
        val now = 1_760_000_000_000L
        val events = listOf(
            QuietEvent(1, "room_1", "Lab", QuietEventType.APPLIED_MODE, "Vibrate", now - 1000L),
            QuietEvent(2, "room_1", "Lab", QuietEventType.APPLIED_MODE, "Vibrate", now - 2000L),
            QuietEvent(3, "room_1", "Lab", QuietEventType.MANUAL_OVERRIDE_PAUSED, "Paused", now - 500L)
        )
        val buckets = InsightsAggregator.buildLast7Days(events, nowMillis = now)
        assertEquals(7, buckets.size)
        assertEquals(2, buckets.sumOf { it.autoQuietCount })
        assertEquals(1, buckets.sumOf { it.overrideCount })
    }
}
