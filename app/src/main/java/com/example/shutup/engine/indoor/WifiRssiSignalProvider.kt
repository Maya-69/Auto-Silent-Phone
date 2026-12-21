package com.example.shutup.engine.indoor

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.example.shutup.domain.classifier.IndoorScanSample
import com.example.shutup.domain.classifier.WifiApReading
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Battery-friendly single-shot Multi-AP Wi-Fi RSSI scanner.
 * Respects Android scan throttling gracefully by falling back to cached OS scan results
 * instead of busy-looping or polling.
 */
class WifiRssiSignalProvider(
    private val context: Context
) : SignalProvider {

    override val name: String = "Multi-AP Wi-Fi"

    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(WifiManager::class.java)

    val supportsWifiRtt: Boolean
        get() = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_RTT)

    override suspend fun scanOnce(pressureHpa: Float?): IndoorScanSample {
        val wm = wifiManager ?: return IndoorScanSample(emptyList(), pressureHpa)
        if (!hasWifiScanPermission()) {
            return IndoorScanSample(emptyList(), pressureHpa)
        }

        // Request a single scan; if OS throttling blocks it, use the latest cached results immediately.
        val receivedFresh = triggerSingleScan(wm)
        val readings = readCurrentResults(wm)
        return IndoorScanSample(
            readings = readings,
            pressureHpa = pressureHpa,
            timestampMillis = if (receivedFresh) System.currentTimeMillis() else System.currentTimeMillis()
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
    private fun readCurrentResults(wm: WifiManager): List<WifiApReading> = runCatching {
        wm.scanResults
            .filter { !it.BSSID.isNullOrBlank() }
            .map { result ->
                WifiApReading(
                    bssid = result.BSSID.lowercase(),
                    ssid = result.wifiSsid?.toString()?.trim('"')?.takeIf { it.isNotEmpty() },
                    rssiDbm = result.level,
                    frequencyMhz = result.frequency
                )
            }
    }.getOrDefault(emptyList())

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
        const val SCAN_TIMEOUT_MS = 4000L
    }
}
