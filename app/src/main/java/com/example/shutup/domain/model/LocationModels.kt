package com.example.shutup.domain.model

import com.example.shutup.platform.QuietMode
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

data class BuildingZone(
    val id: Long = 0L,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 120f,
    val quietMode: QuietMode = QuietMode.DEFAULT,
    val enabled: Boolean = true,
    val anchorWifiSsid: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val geofenceRequestId: String
        get() = "building_$id"
}

data class RoomZone(
    val id: Long = 0L,
    val buildingId: Long,
    val floorNumber: Int = 0,
    val name: String,
    val quietMode: QuietMode = QuietMode.DEFAULT,
    val enabled: Boolean = true,
    val pressureHpa: Float? = null,
    val sampleCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class WifiFingerprintEntry(
    val id: Long = 0L,
    val roomId: Long,
    val bssid: String,
    val meanRssiDbm: Float,
    val sampleCount: Int = 1,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class QuietEventType(val label: String) {
    ENTERED_BUILDING("Entered building"),
    EXITED_BUILDING("Exited building"),
    APPLIED_MODE("Auto mode applied"),
    RESTORED_MODE("Previous mode restored"),
    MANUAL_OVERRIDE_PAUSED("Paused (manual override)"),
    HOLD_STATE_AP_DROP("Held state (signal drop)")
}

data class QuietEvent(
    val id: Long = 0L,
    val zoneKey: String,
    val zoneName: String,
    val eventType: QuietEventType,
    val detail: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Snapshot of the device sound state saved *before* ShutUp modifies it.
 */
data class SoundStateSnapshot(
    val ringerMode: Int,
    val interruptionFilter: Int
)

/**
 * Input validation & coordinate parsing (Rule 2: validate every user-supplied value).
 */
object ZoneValidators {
    const val MIN_RADIUS_METERS = 50f
    const val MAX_RADIUS_METERS = 500f
    const val MAX_NAME_LENGTH = 60

    fun sanitizeName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)

    fun isValidLatitude(lat: Double): Boolean = lat.isFinite() && lat in -90.0..90.0

    fun isValidLongitude(lon: Double): Boolean = lon.isFinite() && lon in -180.0..180.0

    fun clampRadius(radiusMeters: Float): Float =
        if (radiusMeters.isFinite()) radiusMeters.coerceIn(MIN_RADIUS_METERS, MAX_RADIUS_METERS)
        else 120f

    fun validateBuildingInput(
        name: String,
        latText: String,
        lonText: String,
        radiusMeters: Float
    ): Result<BuildingZone> {
        val cleanName = sanitizeName(name)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a location name."))
        }
        val lat = latText.trim().toDoubleOrNull()
            ?: return Result.failure(IllegalArgumentException("Latitude must be a valid decimal number."))
        val lon = lonText.trim().toDoubleOrNull()
            ?: return Result.failure(IllegalArgumentException("Longitude must be a valid decimal number."))
        if (!isValidLatitude(lat)) {
            return Result.failure(IllegalArgumentException("Latitude must be between -90 and 90."))
        }
        if (!isValidLongitude(lon)) {
            return Result.failure(IllegalArgumentException("Longitude must be between -180 and 180."))
        }
        return Result.success(
            BuildingZone(
                name = cleanName,
                latitude = lat,
                longitude = lon,
                radiusMeters = clampRadius(radiusMeters)
            )
        )
    }

    /**
     * Slippy-map Web Mercator projection helpers for OpenStreetMap tiles (256px tiles).
     */
    fun latLonToTileWorldXY(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val n = 2.0.pow(zoom.toDouble())
        val safeLat = lat.coerceIn(-85.05112878, 85.05112878)
        val x = ((lon + 180.0) / 360.0) * n
        val latRad = Math.toRadians(safeLat)
        val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / Math.PI) / 2.0) * n
        return x to y
    }

    fun tileWorldXYToLatLon(worldX: Double, worldY: Double, zoom: Int): Pair<Double, Double> {
        val n = 2.0.pow(zoom.toDouble())
        val lon = (worldX / n) * 360.0 - 180.0
        val latRad = Math.atan(kotlin.math.sinh(Math.PI * (1.0 - 2.0 * worldY / n)))
        val lat = Math.toDegrees(latRad).coerceIn(-85.05112878, 85.05112878)
        return lat to ((lon + 540.0) % 360.0 - 180.0)
    }
}
