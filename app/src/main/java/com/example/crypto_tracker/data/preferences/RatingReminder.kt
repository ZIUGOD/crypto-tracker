package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig
import java.util.concurrent.TimeUnit

/** Decides when Settings asks for a rating: after some days of use, until the user answers once, whatever the answer. */
class RatingReminder(private val prefs: SharedPreferences, private val installedAtMillis: Long) {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_APP_STATE, Context.MODE_PRIVATE),
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
    )

    fun shouldShow(nowMillis: Long = System.currentTimeMillis()): Boolean =
        AppConfig.Rating.REMINDER_ENABLED &&
            !prefs.getBoolean(KEY_ANSWERED, false) &&
            nowMillis - installedAtMillis >= TimeUnit.DAYS.toMillis(AppConfig.Rating.REMINDER_AFTER_DAYS)

    /** The user went to rate the app, from the card or from the row that is always there, or does not want to. */
    fun markAnswered() = prefs.edit().putBoolean(KEY_ANSWERED, true).apply()

    private companion object {
        const val KEY_ANSWERED = "rating_reminder_answered"
    }
}
