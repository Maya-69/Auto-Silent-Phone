package com.example.shutup.engine

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.service.notification.Condition
import com.example.shutup.MainActivity
import com.example.shutup.domain.model.SoundStateSnapshot
import com.example.shutup.platform.QuietMode
import java.util.concurrent.atomic.AtomicLong

/**
 * Safely applies Vibrate (default), Silent, or DND (AutomaticZenRule on Android 15+)
 * and restores the user's prior sound state when exiting a zone.
 */
class AudioModeController(private val context: Context) {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    private val lastSelfChangeElapsedMs = AtomicLong(0L)
    private var activeZenRuleId: String? = null

    fun currentSnapshot(): SoundStateSnapshot = SoundStateSnapshot(
        ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL,
        interruptionFilter = notificationManager?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
    )

    fun isLikelySelfChange(): Boolean {
        val elapsed = SystemClock.elapsedRealtime() - lastSelfChangeElapsedMs.get()
        return elapsed in 0L..SELF_CHANGE_SUPPRESSION_MS
    }

    /**
     * Checks whether the device's current audio & DND state already matches the given mode,
     * preventing sticky/redundant system broadcasts from falsely triggering a manual override.
     */
    fun matchesMode(mode: QuietMode): Boolean {
        val am = audioManager ?: return true
        val nm = notificationManager
        val hasDndPolicy = nm?.isNotificationPolicyAccessGranted == true
        val ringer = am.ringerMode
        val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        val dndActive = hasDndPolicy && filter != NotificationManager.INTERRUPTION_FILTER_ALL

        return when (mode) {
            QuietMode.RING -> ringer == AudioManager.RINGER_MODE_NORMAL && !dndActive
            QuietMode.VIBRATE -> ringer == AudioManager.RINGER_MODE_VIBRATE && !dndActive
            QuietMode.SILENT -> ringer == AudioManager.RINGER_MODE_SILENT
            QuietMode.DND -> dndActive
        }
    }

    fun applyMode(mode: QuietMode): Boolean {
        val am = audioManager ?: return false
        val nm = notificationManager
        val hasDndPolicy = nm?.isNotificationPolicyAccessGranted == true

        return try {
            markSelfChange()
            val result = when (mode) {
                QuietMode.VIBRATE -> {
                    clearZenRuleIfAny(nm)
                    if (hasDndPolicy && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    }
                    am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    true
                }

                QuietMode.SILENT -> {
                    if (!hasDndPolicy) return false
                    clearZenRuleIfAny(nm)
                    if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    }
                    am.ringerMode = AudioManager.RINGER_MODE_SILENT
                    true
                }

                QuietMode.DND -> {
                    if (!hasDndPolicy) return false
                    enableDndRule(nm)
                    true
                }

                QuietMode.RING -> {
                    clearZenRuleIfAny(nm)
                    if (hasDndPolicy && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    }
                    am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    true
                }
            }
            markSelfChange()
            result
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun restoreSnapshot(snapshot: SoundStateSnapshot): Boolean {
        val am = audioManager ?: return false
        val nm = notificationManager
        val hasDndPolicy = nm?.isNotificationPolicyAccessGranted == true

        return try {
            markSelfChange()
            if (hasDndPolicy) {
                clearZenRuleIfAny(nm)
                if (nm.currentInterruptionFilter != snapshot.interruptionFilter) {
                    nm.setInterruptionFilter(snapshot.interruptionFilter)
                }
            }
            if (snapshot.ringerMode == AudioManager.RINGER_MODE_SILENT && !hasDndPolicy) {
                false
            } else {
                am.ringerMode = snapshot.ringerMode
                true
            }
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun enableDndRule(nm: NotificationManager) {
        val existingId = activeZenRuleId ?: findExistingRuleId(nm)
        val conditionUri = Uri.parse("shutup://zen/active")
        val rule = AutomaticZenRule.Builder("ShutUp Quiet Zone", conditionUri)
            .setConfigurationActivity(ComponentName(context, MainActivity::class.java))
            .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            .setEnabled(true)
            .setManualInvocationAllowed(true)
            .setType(AutomaticZenRule.TYPE_OTHER)
            .setTriggerDescription("Inside a saved ShutUp quiet zone")
            .build()

        val id = if (existingId != null) {
            nm.updateAutomaticZenRule(existingId, rule)
            existingId
        } else {
            nm.addAutomaticZenRule(rule)
        }
        activeZenRuleId = id
        if (id != null) {
            nm.setAutomaticZenRuleState(
                id,
                Condition(conditionUri, "Inside quiet zone", Condition.STATE_TRUE)
            )
        } else {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }
    }

    private fun clearZenRuleIfAny(nm: NotificationManager?) {
        nm ?: return
        val id = activeZenRuleId ?: findExistingRuleId(nm) ?: return
        val conditionUri = Uri.parse("shutup://zen/active")
        runCatching {
            nm.setAutomaticZenRuleState(
                id,
                Condition(conditionUri, "Outside quiet zone", Condition.STATE_FALSE)
            )
        }
    }

    private fun findExistingRuleId(nm: NotificationManager): String? = runCatching {
        nm.automaticZenRules.entries.firstOrNull { (_, rule) ->
            rule.name == "ShutUp Quiet Zone"
        }?.key
    }.getOrNull()

    private fun markSelfChange() {
        lastSelfChangeElapsedMs.set(SystemClock.elapsedRealtime())
    }

    private companion object {
        const val SELF_CHANGE_SUPPRESSION_MS = 3500L
    }
}
