package com.example.shutup

import com.example.shutup.domain.model.ZoneValidators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoneValidatorsTest {

    @Test
    fun validateBuildingRejectsInvalidInputs() {
        assertTrue(ZoneValidators.validateBuildingInput("   ", "19.0", "72.8", 120f).isFailure)
        assertTrue(ZoneValidators.validateBuildingInput("Library", "99.0", "72.8", 120f).isFailure)
        assertTrue(ZoneValidators.validateBuildingInput("Library", "19.0", "200.0", 120f).isFailure)
        assertTrue(ZoneValidators.validateBuildingInput("Library", "abc", "72.8", 120f).isFailure)
    }

    @Test
    fun validateBuildingSanitizesNameAndClampsRadius() {
        val result = ZoneValidators.validateBuildingInput(
            name = "  College   Main   Block  ",
            latText = "19.0760",
            lonText = "72.8777",
            radiusMeters = 9999f
        )
        assertTrue(result.isSuccess)
        val zone = result.getOrThrow()
        assertEquals("College Main Block", zone.name)
        assertEquals(ZoneValidators.MAX_RADIUS_METERS, zone.radiusMeters, 0.001f)
    }

    @Test
    fun mercatorTileProjectionRoundTripsCleanly() {
        val lat = 19.0760
        val lon = 72.8777
        val zoom = 16
        val (wx, wy) = ZoneValidators.latLonToTileWorldXY(lat, lon, zoom)
        val (lat2, lon2) = ZoneValidators.tileWorldXYToLatLon(wx, wy, zoom)
        assertEquals(lat, lat2, 0.0001)
        assertEquals(lon, lon2, 0.0001)
    }
}
