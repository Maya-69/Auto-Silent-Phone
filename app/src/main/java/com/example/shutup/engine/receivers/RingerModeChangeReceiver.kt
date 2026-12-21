package com.example.shutup.engine.receivers

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import com.example.shutup.ShutUpApplication

/**
 * Detects when the user manually changes ringer/DND mode while inside an automated zone
 * and pauses automation until they exit and re-enter that zone.
 */
class RingerModeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != AudioManager.RINGER_MODE_CHANGED_ACTION &&
            action != NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED
        ) return

        val app = context.applicationContext as? ShutUpApplication ?: return
        app.zoneCoordinator.onExternalSoundModeChanged()
    }
}
