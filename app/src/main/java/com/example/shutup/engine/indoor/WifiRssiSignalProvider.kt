package com.example.shutup.engine.indoor

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.shutup.domain.classifier.IndoorScanSample
import com.example.shutup.domain.classifier.WifiApReading
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Battery-friendly single-shot Multi-AP Wi-Fi RSSI scanner.
 * Reports actionable diagnostics (Wi-Fi off, Location off, missing permission, OS scan throttle)
 * and respects Android scan throttling gracefully instead of busy-looping.
 */
class WifiRssiSignalProvider(
    private val context: Context
) : SignalProvider {

    override val name: String = "Multi-AP Wi-Fi"

    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(WifiManager::class.java)
    private val locationManager = appContext.getSystemService(LocationManager::class.java)

    val supportsWifiRtt: Boolean
        get() = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_RTT)

    override suspend fun scanOnce(pressureHpa: Float?): IndoorScanSample {
        val wm = wifiManager ?: return IndoorScanSample(
            readings = emptyList(),
            pressureHpa = pressureHpa,
            isFresh = false,
            diagnosticMessage = "Wi-Fi unavailable on this device"
        )
        if (!hasWifiScanPermission()) {
            return IndoorScanSample(
                readings = emptyList(),
                pressureHpa = pressureHpa,
                isFresh = false,
                diagnosticMessage = "Grant Precise Location & Nearby Wi-Fi"
            )
        }
        if (locationManager?.isLocationEnabled == false) {
            return IndoorScanSample(
                readings = emptyList(),
                pressureHpa = pressureHpa,
                isFresh = false,
                diagnosticMessage = "Turn on Location Services for Wi-Fi scans"
            )
        }
        if (!runCatching { wm.isWifiEnabled }.getOrDefault(true)) {
            return IndoorScanSample(
                readings = emptyList(),
                pressureHpa = pressureHpa,
                isFresh = false,
                diagnosticMessage = "Wi-Fi is turned off"
            )
        }

        // Request a single scan; if OS throttling blocks it, fall back to latest cached results
        // and clearly report freshness so the user knows why a room switch might wait.
        val receivedFresh = triggerSingleScan(wm)
        val (readings, newestAgeSec) = readCurrentResultsWithAge(wm)
        val isFresh = receivedFresh || (newestAgeSec != null && newestAgeSec <= FRESH_CACHE_MAX_AGE_SEC)
        val diagnostic = when {
            readings.isEmpty() -> "No Wi-Fi APs visible right now"
            !isFresh && newestAgeSec != null -> "Cached Wi-Fi (${newestAgeSec}s old • OS throttled)"
            !receivedFresh -> "Using recent Wi-Fi cache"
            else -> null
        }

        return IndoorScanSample(
            readings = readings,
            pressureHpa = pressureHpa,
            timestampMillis = System.currentTimeMillis(),
            isFresh = isFresh,
            diagnosticMessage = diagnostic
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun triggerSingleScan(wm: WifiManager): Boolean {
        return withTimeoutOrNull(SCAN_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        if (intent.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                            val updated = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
                            runCatching { appContext.unregisterReceiver(this) }
                            if (cont.isActive) cont.resume(updated)
                        }
                    }
                }
                val registered = runCatching {
                    ContextCompat.registerReceiver(
                        appContext,
                        receiver,
                        IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
                        ContextCompat.RECEIVER_NOT_EXPORTED
                    )
                    true
                }.getOrDefault(false)

                if (!registered) {
                    if (cont.isActive) cont.resume(false)
                    return@suspendCancellableCoroutine
                }

                cont.invokeOnCancellation {
                    runCatching { appContext.unregisterReceiver(receiver) }
                }

                val started = runCatching { wm.startScan() }.getOrDefault(false)
                if (!started) {
                    runCatching { appContext.unregisterReceiver(receiver) }
                    if (cont.isActive) cont.resume(false)
                }
            }
        } ?: false
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun readCurrentResultsWithAge(wm: WifiManager): Pair<List<WifiApReading>, Long?> = runCatching {
        val raw = wm.scanResults.filter { !it.BSSID.isNullOrBlank() }
        val nowUs = SystemClock.elapsedRealtimeNanos() / 1000L
        val newestUs = raw.maxOfOrNull { it.timestamp }
        val ageSec = newestUs?.let { ((nowUs - it).coerceAtLeast(0L)) / 1_000_000L }
        val readings = raw.map { result ->
            WifiApReading(
                bssid = result.BSSID.lowercase(),
                ssid = result.wifiSsid?.toString()?.trim('"')?.takeIf { it.isNotEmpty() },
                rssiDbm = result.level,
                frequencyMhz = result.frequency
            )
        }
        readings to ageSec
    }.getOrDefault(emptyList<WifiApReading>() to null)

    private fun hasWifiScanPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val nearby = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.NEARBY_WIFI_DEVICES
        ) == PackageManager.PERMISSION_GRANTED
        return fine && nearby
    }

    private companion object {
        const val SCAN_TIMEOUT_MS = 4500L
        const val FRESH_CACHE_MAX_AGE_SEC = 45L
    }
}
