package com.example.shutup.platform

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class DeviceSensorCapabilities(
    val hasBarometer: Boolean,
    val hasSignificantMotion: Boolean,
    val hasStepDetector: Boolean,
    val hasWifiRtt: Boolean
)

/**
 * Android 15+ permission checker, hardware capability detector, and safe system settings launcher.
 */
object PermissionManager {

    fun snapshot(context: Context, store: OnboardingStore): PermissionStateSnapshot {
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val powerManager = context.getSystemService(PowerManager::class.java)

        return PermissionStateSnapshot(
            locationGranted = isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION),
            backgroundLocationGranted = isGranted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION),
            nearbyWifiGranted = isGranted(context, Manifest.permission.NEARBY_WIFI_DEVICES),
            notificationPolicyGranted = notificationManager?.isNotificationPolicyAccessGranted == true,
            activityRecognitionGranted = isGranted(context, Manifest.permission.ACTIVITY_RECOGNITION),
            batteryUnrestricted = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true,
            autoStartReviewed = store.autoStartReviewed,
            notificationsGranted = isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        )
    }

    fun detectCapabilities(context: Context): DeviceSensorCapabilities {
        val sensorManager = context.getSystemService(SensorManager::class.java)
        val pm = context.packageManager
        return DeviceSensorCapabilities(
            hasBarometer = sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE) != null,
            hasSignificantMotion = sensorManager?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) != null,
            hasStepDetector = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null,
            hasWifiRtt = pm.hasSystemFeature(PackageManager.FEATURE_WIFI_RTT)
        )
    }

    fun openNotificationPolicySettings(context: Context): Boolean =
        startSafe(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))

    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimizations(context: Context): Boolean {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        if (startSafe(context, directIntent)) return true
        return startSafe(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    fun openAppDetailsForBackgroundLocation(context: Context): Boolean =
        OemBatteryHelper.openAppDetails(context)

    fun openWifiSettings(context: Context): Boolean =
        startSafe(context, Intent(Settings.ACTION_WIFI_SETTINGS))

    fun openDeveloperSettings(context: Context): Boolean {
        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        return startSafe(context, devIntent)
    }

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun startSafe(context: Context, intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
