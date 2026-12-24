package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/**
 * Remembers that the welcome screen was read. Clearing the app's data brings it back, and so does a new
 * installation: this file stays out of Android's backup.
 */
class OnboardingPreferences(private val prefs: SharedPreferences) {
    constructor(context: Context) :
        this(context.getSharedPreferences(AppConfig.Storage.PREF_NAME_ONBOARDING, Context.MODE_PRIVATE))

    fun shouldShowWelcome(): Boolean = AppConfig.Onboarding.WELCOME_ENABLED && !prefs.getBoolean(KEY_WELCOME_SEEN, false)

    fun markWelcomeSeen() = prefs.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()

    private companion object {
        const val KEY_WELCOME_SEEN = "welcome_seen"
    }
}
