package com.example.shutup.engine.indoor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Single-shot low-power barometer reader for floor differentiation.
 * Unregisters immediately after one sample or timeout (never runs continuously).
 */
class BarometerReader(context: Context) {

    private val sensorManager = context.applicationContext.getSystemService(SensorManager::class.java)
    private val pressureSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE)

    val isAvailable: Boolean
        get() = pressureSensor != null

    suspend fun readOnce(): Float? {
        val sm = sensorManager ?: return null
        val sensor = pressureSensor ?: return null
        return withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val value = event.values.firstOrNull()?.takeIf { it.isFinite() }
                        sm.unregisterListener(this)
                        if (cont.isActive) cont.resume(value)
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                val registered = sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                if (!registered) {
                    if (cont.isActive) cont.resume(null)
                    return@suspendCancellableCoroutine
                }
                cont.invokeOnCancellation { sm.unregisterListener(listener) }
            }
        }
    }

    private companion object {
        const val TIMEOUT_MS = 800L
    }
}
