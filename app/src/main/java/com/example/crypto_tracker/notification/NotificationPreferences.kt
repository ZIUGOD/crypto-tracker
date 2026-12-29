package com.example.crypto_tracker.notification

import android.content.Context
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences
import com.example.crypto_tracker.data.preferences.withHiddenOf
import com.example.crypto_tracker.data.preferences.withoutHidden

/**
 * SharedPreferences-backed [PinnedCoinsStore] and [NotificationPromptStore]. Holds up to
 * [AppConfig.Notifications.MAX_NOTIFIED_COINS] pinned coins.
 */
class NotificationPreferences(context: Context) : PinnedCoinsStore, NotificationPromptStore, NotificationSettingsStore {
    private val prefs = context.getSharedPreferences(AppConfig.Storage.PREF_NAME_NOTIFICATIONS, Context.MODE_PRIVATE)
    private val simpleMode = SimpleModePreferences(context)
    private val onlyBitcoin get() = simpleMode.hides(HideablePart.OTHER_COINS)

    private companion object {
        const val KEY_SELECTED_IDS = "selected_coin_ids"
        const val KEY_PERMISSION_REQUESTED = "permission_requested"
        const val KEY_MODE = "notification_mode"
        const val KEY_INTERVAL_MINUTES = "periodic_interval_minutes"
    }

    override fun getMode(): NotificationMode = NotificationMode.fromStored(prefs.getString(KEY_MODE, null))

    override fun setMode(mode: NotificationMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    override fun getIntervalMinutes(): Long = validPeriodicInterval(
        prefs.getLong(KEY_INTERVAL_MINUTES, AppConfig.Notifications.DEFAULT_PERIODIC_INTERVAL_MINUTES)
    )

    override fun setIntervalMinutes(minutes: Long) {
        prefs.edit().putLong(KEY_INTERVAL_MINUTES, validPeriodicInterval(minutes)).apply()
    }

    override fun hasSelection(): Boolean = prefs.contains(KEY_SELECTED_IDS)

    override fun wasPermissionRequested(): Boolean = prefs.getBoolean(KEY_PERMISSION_REQUESTED, false)

    override fun markPermissionRequested() {
        prefs.edit().putBoolean(KEY_PERMISSION_REQUESTED, true).apply()
    }

    private fun stored(): Set<String> = prefs.getStringSet(KEY_SELECTED_IDS, emptySet()).orEmpty()

    /** Only Bitcoin while the user hides the other coins. */
    override fun getSelectedCoinIds(): Set<String> = stored().withoutHidden(onlyBitcoin)

    override fun setSelectedCoinIds(coinIds: Set<String>) {
        val limitedIds = coinIds.take(AppConfig.Notifications.MAX_NOTIFIED_COINS).toSet()
        prefs.edit()
            .putStringSet(KEY_SELECTED_IDS, limitedIds.withHiddenOf(stored(), onlyBitcoin))
            .apply()
    }
}
