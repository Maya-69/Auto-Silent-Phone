package com.example.shutup.engine.indoor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener

/**
 * Ultra-low-power hardware motion gate using Android's one-shot TYPE_SIGNIFICANT_MOTION sensor.
 * While the user sits still inside a room, ZERO Wi-Fi scans fire.
 */
class MotionGate(context: Context) {

    private val sensorManager = context.applicationContext.getSystemService(SensorManager::class.java)
    private val significantMotion: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)

    private var activeListener: TriggerEventListener? = null

    val isHardwareSupported: Boolean
        get() = significantMotion != null

    fun arm(onSignificantMotion: () -> Unit): Boolean {
        val sm = sensorManager ?: return false
        val sensor = significantMotion ?: return false
        disarm()

        val listener = object : TriggerEventListener() {
            override fun onTrigger(event: TriggerEvent?) {
                activeListener = null
                onSignificantMotion()
            }
        }
        val ok = runCatching { sm.requestTriggerSensor(listener, sensor) }.getOrDefault(false)
        if (ok) activeListener = listener
        return ok
    }

    fun disarm() {
        val sm = sensorManager ?: return
        val sensor = significantMotion ?: return
        val existing = activeListener ?: return
        runCatching { sm.cancelTriggerSensor(existing, sensor) }
        activeListener = null
    }
}
