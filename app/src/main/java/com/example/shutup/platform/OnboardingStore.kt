package com.example.shutup.platform

import android.content.Context
import androidx.core.content.edit

/**
 * Lightweight Phase 1 preferences store.
 * Phase 2 introduces DataStore/Room for full room/fingerprint persistence.
 */
class OnboardingStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        set(value) = prefs.edit { putBoolean(KEY_ONBOARDING_COMPLETED, value) }

    var autoStartReviewed: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START_REVIEWED, false)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_START_REVIEWED, value) }

    var defaultQuietMode: QuietMode
        get() = QuietMode.fromStorageKey(prefs.getString(KEY_DEFAULT_QUIET_MODE, null))
        set(value) = prefs.edit { putString(KEY_DEFAULT_QUIET_MODE, value.name) }

    private companion object {
        const val PREFS_NAME = "shutup_onboarding_prefs"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_AUTO_START_REVIEWED = "auto_start_reviewed"
        const val KEY_DEFAULT_QUIET_MODE = "default_quiet_mode"
    }
}
