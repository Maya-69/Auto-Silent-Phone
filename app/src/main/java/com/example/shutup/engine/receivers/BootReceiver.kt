package com.example.shutup.engine.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.shutup.ShutUpApplication

/**
 * Restores OS geofence registrations after a phone reboot (Android clears them on shutdown).
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? ShutUpApplication ?: return
        app.geofenceManager.syncAllEnabledBuildings()
    }
}
