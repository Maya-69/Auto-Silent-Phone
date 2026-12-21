package com.example.shutup.ui.location

import com.example.shutup.domain.model.ZoneValidators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class LocationSearchResult(
    val displayName: String,
    val shortTitle: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double? = null
)

/**
 * Pure Kotlin helpers for nearby-biased search, distance math & coordinate parsing.
 */
object LocationSearchHelper {
    const val MIN_QUERY_LENGTH = 2
    const val MAX_QUERY_LENGTH = 120
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun sanitizeQuery(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_QUERY_LENGTH)

    /**
     * Allows users to paste "19.0760, 72.8777" or "19.0760 72.8777" directly into search.
     */
    fun tryParseCoordinateQuery(raw: String): LocationSearchResult? {
        val cleaned = raw.trim()
        val match = Regex("""^\s*(-?\d+(?:\.\d+)?)\s*[,;\s]\s*(-?\d+(?:\.\d+)?)\s*$""")
            .matchEntire(cleaned) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        if (!ZoneValidators.isValidLatitude(lat) || !ZoneValidators.isValidLongitude(lon)) return null
        return LocationSearchResult(
            displayName = "Coordinates ($lat, $lon)",
            shortTitle = "$lat, $lon",
            latitude = lat,
            longitude = lon
        )
    }

    fun shortTitleFromDisplayName(displayName: String): String =
        displayName.substringBefore(",").trim().ifEmpty { displayName.trim() }

    /**
     * Computes Nominatim viewbox string "left,top,right,bottom" around (lat, lon).
     */
    fun buildViewbox(lat: Double, lon: Double, radiusKm: Double): String {
        val deltaLat = (radiusKm / 111.0).coerceAtLeast(0.05)
        val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.2)
        val deltaLon = (radiusKm / (111.0 * cosLat)).coerceAtLeast(0.05)

        val left = (lon - deltaLon).coerceIn(-180.0, 180.0)
        val right = (lon + deltaLon).coerceIn(-180.0, 180.0)
        val top = (lat + deltaLat).coerceIn(-85.05, 85.05)
        val bottom = (lat - deltaLat).coerceIn(-85.05, 85.05)
        return String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", left, top, right, bottom)
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun sortByDistance(
        results: List<LocationSearchResult>,
        originLat: Double,
        originLon: Double,
        maxResults: Int = 6
    ): List<LocationSearchResult> =
        results.map { item ->
            item.copy(
                distanceMeters = distanceMeters(originLat, originLon, item.latitude, item.longitude)
            )
        }
            .sortedBy { it.distanceMeters ?: Double.MAX_VALUE }
            .take(maxResults)

    fun formatDistance(distanceMeters: Double?): String {
        distanceMeters ?: return ""
        return when {
            distanceMeters < 1000.0 -> "${distanceMeters.roundToInt()} m"
            distanceMeters < 20_000.0 -> String.format(Locale.US, "%.1f km", distanceMeters / 1000.0)
            else -> "${(distanceMeters / 1000.0).roundToInt()} km"
        }
    }
}

/**
 * Privacy-friendly OpenStreetMap Nominatim place search scoped near the user's location:
 * 1) Strict ~60 km local box around user/map center
 * 2) Widens to same country only (never random results from other continents)
 * 3) Sorts results nearest-first by Haversine distance
 */
object OsmGeocoder {

    private const val USER_AGENT = "ShutUp-Android/1.0 (https://github.com/Maya-69/Auto-Silent-Phone)"
    private const val MAX_RESPONSE_BYTES = 128 * 1024
    private const val LOCAL_RADIUS_KM = 60.0

    @Volatile
    private var cachedCountryKey: String? = null

    @Volatile
    private var cachedCountryCode: String? = null

    suspend fun search(
        rawQuery: String,
        biasLat: Double,
        biasLon: Double,
        limit: Int = 6
    ): Result<List<LocationSearchResult>> = withContext(Dispatchers.IO) {
        val query = LocationSearchHelper.sanitizeQuery(rawQuery)
        if (query.length < LocationSearchHelper.MIN_QUERY_LENGTH) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter at least ${LocationSearchHelper.MIN_QUERY_LENGTH} characters.")
            )
        }

        // Instant offline jump when user pastes "lat, lon"
        LocationSearchHelper.tryParseCoordinateQuery(query)?.let { direct ->
            return@withContext Result.success(
                LocationSearchHelper.sortByDistance(listOf(direct), biasLat, biasLon, limit)
            )
        }

        val countryCode = resolveCountryCode(biasLat, biasLon)
        val localBox = LocationSearchHelper.buildViewbox(biasLat, biasLon, LOCAL_RADIUS_KM)

        // Pass 1: strictly bounded ~60 km around user/map center (nearest city/metro results)
        val localResult = queryNominatim(
            query = query,
            viewbox = localBox,
            bounded = true,
            countryCode = countryCode,
            limit = 12
        )
        localResult.getOrNull()?.let { hits ->
            if (hits.isNotEmpty()) {
                return@withContext Result.success(
                    LocationSearchHelper.sortByDistance(hits, biasLat, biasLon, limit)
                )
            }
        }

        // Pass 2: widen up to user's country (or ~400 km regional bias if country code unavailable)
        val widerResult = queryNominatim(
            query = query,
            viewbox = if (countryCode != null) localBox else LocationSearchHelper.buildViewbox(biasLat, biasLon, 400.0),
            bounded = countryCode == null,
            countryCode = countryCode,
            limit = 12
        )
        widerResult.map { hits ->
            LocationSearchHelper.sortByDistance(hits, biasLat, biasLon, limit)
        }
    }

    private suspend fun resolveCountryCode(lat: Double, lon: Double): String? {
        val key = String.format(Locale.US, "%.1f,%.1f", lat, lon)
        if (cachedCountryKey == key && !cachedCountryCode.isNullOrBlank()) {
            return cachedCountryCode
        }

        val urlString = String.format(
            Locale.US,
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=3&lat=%.4f&lon=%.4f",
            lat,
            lon
        )
        val body = httpGetBounded(urlString).getOrNull()
        val parsed = body?.let {
            runCatching {
                JSONObject(it).optJSONObject("address")?.optString("country_code")?.trim()?.lowercase(Locale.US)
            }.getOrNull()
        }?.takeIf { it.length == 2 }

        if (parsed != null) {
            cachedCountryKey = key
            cachedCountryCode = parsed
            return parsed
        }
        return Locale.getDefault().country.lowercase(Locale.US).takeIf { it.length == 2 }
    }

    private fun queryNominatim(
        query: String,
        viewbox: String,
        bounded: Boolean,
        countryCode: String?,
        limit: Int
    ): Result<List<LocationSearchResult>> {
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val lang = Locale.getDefault().language.ifBlank { "en" }
        val countryParam = if (!countryCode.isNullOrBlank()) "&countrycodes=$countryCode" else ""
        val boundedParam = if (bounded) "&bounded=1" else ""
        val urlString =
            "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=0&limit=${limit.coerceIn(1, 15)}" +
                "&accept-language=$lang&viewbox=$viewbox$boundedParam$countryParam&q=$encoded"

        return httpGetBounded(urlString).mapCatching { body ->
            val json = JSONArray(body)
            buildList {
                for (i in 0 until json.length()) {
                    val obj = json.optJSONObject(i) ?: continue
                    val displayName = obj.optString("display_name").trim()
                    val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                    val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                    if (!ZoneValidators.isValidLatitude(lat) || !ZoneValidators.isValidLongitude(lon)) {
                        continue
                    }
                    if (displayName.isEmpty()) continue
                    add(
                        LocationSearchResult(
                            displayName = displayName,
                            shortTitle = LocationSearchHelper.shortTitleFromDisplayName(displayName),
                            latitude = lat,
                            longitude = lon
                        )
                    )
                }
            }
        }
    }

    private fun httpGetBounded(urlString: String): Result<String> {
        val conn = runCatching {
            (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
                doInput = true
            }
        }.getOrElse { return Result.failure(it) }

        return try {
            val code = conn.responseCode
            if (code == 429) {
                return Result.failure(
                    IllegalStateException("Search rate limit reached. Wait a moment and retry.")
                )
            }
            if (code != HttpURLConnection.HTTP_OK) {
                return Result.failure(
                    IllegalStateException("Search failed (HTTP $code). Check your connection.")
                )
            }
            val bytes = conn.inputStream.use { stream ->
                val buffer = ByteArray(MAX_RESPONSE_BYTES + 1)
                var total = 0
                while (total < buffer.size) {
                    val read = stream.read(buffer, total, buffer.size - total)
                    if (read == -1) break
                    total += read
                }
                if (total > MAX_RESPONSE_BYTES) {
                    return Result.failure(IllegalStateException("Unexpectedly large search response."))
                }
                buffer.copyOf(total)
            }
            Result.success(String(bytes, Charsets.UTF_8))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(
                IllegalStateException("Couldn't reach map search. Check internet or drag the map.")
            )
        } finally {
            conn.disconnect()
        }
    }
}
