package com.example.crypto_tracker.notification

import android.content.Context
import com.example.crypto_tracker.config.AppConfig

/**
 * SharedPreferences-backed [PinnedCoinsStore] and [NotificationPromptStore]. Holds up to
 * [AppConfig.Notifications.MAX_NOTIFIED_COINS] pinned coins.
 */
class NotificationPreferences(context: Context) : PinnedCoinsStore, NotificationPromptStore {
    private val prefs = context.getSharedPreferences(AppConfig.Storage.PREF_NAME_NOTIFICATIONS, Context.MODE_PRIVATE)

    private companion object {
        const val KEY_SELECTED_IDS = "selected_coin_ids"
        const val KEY_PERMISSION_REQUESTED = "permission_requested"
    }

    override fun hasSelection(): Boolean = prefs.contains(KEY_SELECTED_IDS)

    override fun wasPermissionRequested(): Boolean = prefs.getBoolean(KEY_PERMISSION_REQUESTED, false)

    override fun markPermissionRequested() {
        prefs.edit().putBoolean(KEY_PERMISSION_REQUESTED, true).apply()
    }

    override fun getSelectedCoinIds(): Set<String> =
        prefs.getStringSet(KEY_SELECTED_IDS, emptySet()) ?: emptySet()

    override fun setSelectedCoinIds(coinIds: Set<String>) {
        val limitedIds = coinIds.take(AppConfig.Notifications.MAX_NOTIFIED_COINS).toSet()
        prefs.edit()
            .putStringSet(KEY_SELECTED_IDS, limitedIds)
            .apply()
    }
}
