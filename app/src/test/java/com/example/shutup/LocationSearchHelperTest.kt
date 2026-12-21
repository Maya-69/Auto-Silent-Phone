package com.example.shutup

import com.example.shutup.ui.location.LocationSearchHelper
import com.example.shutup.ui.location.LocationSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationSearchHelperTest {

    @Test
    fun sanitizeQueryTrimsCollapsesAndBounds() {
        assertEquals("IIT Bombay Main Gate", LocationSearchHelper.sanitizeQuery("   IIT   Bombay   Main Gate  "))
        val tooLong = "a".repeat(200)
        assertEquals(LocationSearchHelper.MAX_QUERY_LENGTH, LocationSearchHelper.sanitizeQuery(tooLong).length)
    }

    @Test
    fun tryParseCoordinateQueryHandlesValidAndInvalidStrings() {
        val comma = LocationSearchHelper.tryParseCoordinateQuery("19.0760, 72.8777")
        assertNotNull(comma)
        assertEquals(19.0760, comma!!.latitude, 0.0001)
        assertEquals(72.8777, comma.longitude, 0.0001)

        val space = LocationSearchHelper.tryParseCoordinateQuery("-33.8688 151.2093")
        assertNotNull(space)
        assertEquals(-33.8688, space!!.latitude, 0.0001)
        assertEquals(151.2093, space.longitude, 0.0001)

        assertNull(LocationSearchHelper.tryParseCoordinateQuery("IIT Bombay"))
        assertNull(LocationSearchHelper.tryParseCoordinateQuery("99.0, 72.8"))
        assertNull(LocationSearchHelper.tryParseCoordinateQuery("19.0, 200.0"))
    }

    @Test
    fun shortTitleTakesFirstCommaSegment() {
        assertEquals(
            "Central Library",
            LocationSearchHelper.shortTitleFromDisplayName("Central Library, Powai, Mumbai, India")
        )
    }

    @Test
    fun sortByDistanceOrdersNearestFirstAndFormatsLabels() {
        val originLat = 19.2276
        val originLon = 73.1156
        val far = LocationSearchResult("Far Mall", "Far Mall", 22.1987, 113.5439)
        val near = LocationSearchResult("Metro Junction Mall", "Metro Junction Mall", 19.2285, 73.1280)
        val mid = LocationSearchResult("City Mall", "City Mall", 19.1900, 73.0800)

        val sorted = LocationSearchHelper.sortByDistance(listOf(far, mid, near), originLat, originLon)
        assertEquals("Metro Junction Mall", sorted[0].shortTitle)
        assertEquals("City Mall", sorted[1].shortTitle)
        assertEquals("Far Mall", sorted[2].shortTitle)
        assertTrue(LocationSearchHelper.formatDistance(850.0) == "850 m")
        assertTrue(LocationSearchHelper.formatDistance(3450.0) == "3.5 km")
        assertTrue(LocationSearchHelper.formatDistance(48_200.0) == "48 km")
    }

    @Test
    fun buildViewboxWrapsCoordinatesCleanly() {
        val box = LocationSearchHelper.buildViewbox(19.2276, 73.1156, 60.0)
        val parts = box.split(",").map { it.toDouble() }
        assertEquals(4, parts.size)
        assertTrue(parts[0] < 73.1156 && parts[2] > 73.1156) // left < lon < right
        assertTrue(parts[1] > 19.2276 && parts[3] < 19.2276) // top > lat > bottom
    }
}
