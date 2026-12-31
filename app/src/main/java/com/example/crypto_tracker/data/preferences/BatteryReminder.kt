package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig
import java.util.concurrent.TimeUnit

/** Decides when to explain that Android's battery optimization stops the fixed notification. */
interface BatteryReminderStore {
    fun isDue(): Boolean
    fun markShown()

    /** The user read it and wants to leave things as they are. */
    fun markRefused()

    companion object {
        /** Never due; the default for tests and previews. */
        val None = object : BatteryReminderStore {
            override fun isDue() = false
            override fun markShown() = Unit
            override fun markRefused() = Unit
        }
    }
}

/**
 * Due only after the notification really stopped ([markStopped]), never on the first day, with some days between two
 * and not any more once it was refused a few times. Settings always has the option.
 */
class BatteryReminder(
    private val prefs: SharedPreferences,
    private val installedAtMillis: Long,
    private val now: () -> Long = System::currentTimeMillis
) : BatteryReminderStore {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_APP_STATE, Context.MODE_PRIVATE),
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
    )

    /** Android did not let the notification go on by itself. */
    fun markStopped() = prefs.edit().putBoolean(KEY_STOPPED, true).apply()

    override fun isDue(): Boolean = AppConfig.BatteryReminder.ENABLED &&
        prefs.getBoolean(KEY_STOPPED, false) &&
        prefs.getInt(KEY_REFUSALS, 0) < AppConfig.BatteryReminder.MAX_REFUSALS &&
        now() - installedAtMillis >= TimeUnit.HOURS.toMillis(AppConfig.BatteryReminder.QUIET_HOURS_AFTER_INSTALL) &&
        now() - prefs.getLong(KEY_SHOWN_AT, 0L) >= TimeUnit.DAYS.toMillis(AppConfig.BatteryReminder.DAYS_BETWEEN)

    /** Another stop has to happen before the next one. */
    override fun markShown() = prefs.edit().putLong(KEY_SHOWN_AT, now()).putBoolean(KEY_STOPPED, false).apply()

    override fun markRefused() = prefs.edit().putInt(KEY_REFUSALS, prefs.getInt(KEY_REFUSALS, 0) + 1).apply()

    private companion object {
        const val KEY_STOPPED = "fixed_notification_stopped"
        const val KEY_SHOWN_AT = "battery_reminder_shown_at"
        const val KEY_REFUSALS = "battery_reminder_refusals"
    }
}
