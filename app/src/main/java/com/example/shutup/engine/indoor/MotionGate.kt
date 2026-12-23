package com.example.shutup.engine.indoor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.SystemClock

/**
 * Low-power indoor movement & AP-roam gate (active ONLY inside a saved building):
 * 1. Hardware TYPE_STEP_DETECTOR fires after ~6 steps (normal room-to-room walk) with cooldown.
 * 2. Hardware TYPE_SIGNIFICANT_MOTION stays armed as backup for devices without a step detector.
 * 3. Zero-polling Wi-Fi NetworkCallback triggers a check when roaming/connecting to another AP.
 * While sitting still, ZERO Wi-Fi scans fire.
 */
class MotionGate(context: Context) {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(SensorManager::class.java)
    private val connectivityManager = appContext.getSystemService(ConnectivityManager::class.java)
    private val significantMotion: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)
    private val stepDetector: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    @Volatile
    private var activeTriggerListener: TriggerEventListener? = null

    @Volatile
    private var activeStepListener: SensorEventListener? = null

    @Volatile
    private var activeWifiCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var stepsSinceTrigger = 0

    @Volatile
    private var lastFireElapsedMs = 0L

    val isHardwareSupported: Boolean
        get() = stepDetector != null || significantMotion != null

    val usesStepDetector: Boolean
        get() = stepDetector != null

    fun arm(onMovementOrRoam: () -> Unit): Boolean = synchronized(this) {
        disarmInternal()
        stepsSinceTrigger = 0

        var armedAny = false
        val sm = sensorManager

        // 1. Hardware step detector for short room-to-room walks (6 steps + cooldown)
        if (sm != null && stepDetector != null) {
            val stepListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    stepsSinceTrigger += 1
                    val now = SystemClock.elapsedRealtime()
                    if (stepsSinceTrigger >= STEPS_PER_ROOM_CHECK &&
                        (now - lastFireElapsedMs) >= TRIGGER_COOLDOWN_MS
                    ) {
                        stepsSinceTrigger = 0
                        lastFireElapsedMs = now
                        onMovementOrRoam()
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            val ok = runCatching {
                sm.registerListener(stepListener, stepDetector, SensorManager.SENSOR_DELAY_NORMAL)
            }.getOrDefault(false)
            if (ok) {
                activeStepListener = stepListener
                armedAny = true
            }
        }

        // 2. Significant motion one-shot backup
        if (sm != null && significantMotion != null) {
            val listener = object : TriggerEventListener() {
                override fun onTrigger(event: TriggerEvent?) {
                    synchronized(this@MotionGate) {
                        if (activeTriggerListener === this) {
                            activeTriggerListener = null
                        }
                    }
                    val now = SystemClock.elapsedRealtime()
                    if ((now - lastFireElapsedMs) >= TRIGGER_COOLDOWN_MS) {
                        lastFireElapsedMs = now
                        onMovementOrRoam()
                    }
                }
            }
            val ok = runCatching { sm.requestTriggerSensor(listener, significantMotion) }.getOrDefault(false)
            if (ok) {
                activeTriggerListener = listener
                armedAny = true
            }
        }

        // 3. Zero-polling Wi-Fi network callback (catches AP roaming & RSSI shifts >= 6 dBm)
        val cm = connectivityManager
        if (cm != null) {
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            var lastSeenNetwork: Network? = null
            var lastSignalStrength: Int? = null
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (lastSeenNetwork != null && lastSeenNetwork != network) {
                        val now = SystemClock.elapsedRealtime()
                        if ((now - lastFireElapsedMs) >= ROAM_COOLDOWN_MS) {
                            lastFireElapsedMs = now
                            onMovementOrRoam()
                        }
                    }
                    lastSeenNetwork = network
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val rssi = caps.signalStrength
                    if (rssi == Int.MIN_VALUE || rssi !in -120..-1) return
                    val prev = lastSignalStrength
                    lastSignalStrength = rssi
                    if (prev != null && kotlin.math.abs(rssi - prev) >= RSSI_SHIFT_TRIGGER_DBM) {
                        val now = SystemClock.elapsedRealtime()
                        if ((now - lastFireElapsedMs) >= ROAM_COOLDOWN_MS) {
                            lastFireElapsedMs = now
                            onMovementOrRoam()
                        }
                    }
                }
            }
            val ok = runCatching {
                cm.registerNetworkCallback(request, callback)
                true
            }.getOrDefault(false)
            if (ok) {
                activeWifiCallback = callback
                armedAny = true
            }
        }

        armedAny
    }

    fun disarm() = synchronized(this) {
        disarmInternal()
    }

    private fun disarmInternal() {
        val sm = sensorManager
        if (sm != null) {
            activeStepListener?.let { listener ->
                runCatching { sm.unregisterListener(listener) }
                activeStepListener = null
            }
            val sig = significantMotion
            val existing = activeTriggerListener
            if (sig != null && existing != null) {
                runCatching { sm.cancelTriggerSensor(existing, sig) }
                activeTriggerListener = null
            }
        }
        activeWifiCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
            activeWifiCallback = null
        }
        stepsSinceTrigger = 0
    }

    private companion object {
        const val STEPS_PER_ROOM_CHECK = 4
        const val TRIGGER_COOLDOWN_MS = 6_000L
        const val ROAM_COOLDOWN_MS = 6_000L
        const val RSSI_SHIFT_TRIGGER_DBM = 6
    }
}
