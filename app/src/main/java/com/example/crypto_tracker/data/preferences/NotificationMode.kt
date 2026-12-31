package com.example.crypto_tracker.data.preferences

import com.example.crypto_tracker.config.AppConfig

/** How the price notification behaves; chosen in Settings. */
enum class NotificationMode {
    /** One ongoing notification that stays in the bar and is kept up to date. The app's main purpose. */
    FIXED,

    /** A dismissible notification posted every [NotificationSettingsStore.getIntervalMinutes] minutes. */
    PERIODIC;

    companion object {
        /** Maps a stored name to a mode; a missing or unknown value means [FIXED]. */
        fun fromStored(name: String?): NotificationMode = entries.firstOrNull { it.name == name } ?: FIXED
    }
}

/** Persistence contract for the notification mode and, for [NotificationMode.PERIODIC], its interval. */
interface NotificationSettingsStore {
    fun getMode(): NotificationMode
    fun setMode(mode: NotificationMode)

    /** Always one of [AppConfig.Notifications.PERIODIC_INTERVAL_OPTIONS_MINUTES]. */
    fun getIntervalMinutes(): Long
    fun setIntervalMinutes(minutes: Long)
}

/** Keeps the settings in memory only; the default for tests and previews. */
class InMemoryNotificationSettings(
    private var mode: NotificationMode = NotificationMode.FIXED,
    private var intervalMinutes: Long = AppConfig.Notifications.DEFAULT_PERIODIC_INTERVAL_MINUTES
) : NotificationSettingsStore {
    override fun getMode() = mode
    override fun setMode(mode: NotificationMode) { this.mode = mode }
    override fun getIntervalMinutes() = intervalMinutes
    override fun setIntervalMinutes(minutes: Long) { intervalMinutes = minutes }
}

/** [minutes] when it is an offered option, otherwise the default; protects against stale or edited storage. */
internal fun validPeriodicInterval(minutes: Long): Long =
    if (minutes in AppConfig.Notifications.PERIODIC_INTERVAL_OPTIONS_MINUTES) minutes
    else AppConfig.Notifications.DEFAULT_PERIODIC_INTERVAL_MINUTES

/** How often the background job runs: the fixed notification is refreshed on the standard cadence. */
internal fun syncIntervalMinutes(settings: NotificationSettingsStore): Long = when (settings.getMode()) {
    NotificationMode.FIXED -> AppConfig.Timing.BACKGROUND_SYNC_INTERVAL_MINUTES
    NotificationMode.PERIODIC -> validPeriodicInterval(settings.getIntervalMinutes())
        .coerceAtLeast(AppConfig.Timing.BACKGROUND_SYNC_INTERVAL_MINUTES) // WorkManager's minimum period
}
