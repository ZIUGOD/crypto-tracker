package com.example.crypto_tracker.notification

import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import androidx.annotation.StringRes
import com.example.crypto_tracker.R

/**
 * Kinds of notification, each a group of its own in Android's settings, where the user can silence one without
 * touching the others. A channel joins its group the next time it is created; its importance stays as it was.
 */
enum class NotificationCategory(private val groupId: String, @param:StringRes private val nameRes: Int) {
    PRICES("prices", R.string.notification_group_prices),
    ALERTS("alerts", R.string.notification_group_alerts),
    NEWS("news", R.string.notification_group_news);

    /** True when the user silenced this whole category in Android's settings; its channels do not show it. */
    fun isSilenced(manager: NotificationManager): Boolean =
        manager.getNotificationChannelGroup(groupId)?.isBlocked == true

    /** Whether Android would show a notification of [channelId], a channel of this category. */
    fun canNotify(manager: NotificationManager, channelId: String): Boolean =
        manager.areNotificationsEnabled() && !isSilenced(manager) &&
            manager.getNotificationChannel(channelId)?.importance != NotificationManager.IMPORTANCE_NONE

    /** Creates the group, or renames it after a language change, and returns the id a channel needs to join it. */
    fun ensureGroup(manager: NotificationManager, localizedContext: Context): String {
        manager.createNotificationChannelGroup(NotificationChannelGroup(groupId, localizedContext.getString(nameRes)))
        return groupId
    }
}
