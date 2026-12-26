package com.example.crypto_tracker.notification

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.example.crypto_tracker.R

/**
 * Posts an alert in a complete group, the one of its channel. Android 16+ bundles notifications outside a complete
 * group with the others of the app, which would hide the pinned prices behind the alert. The group summary is only
 * seen as the header of several alerts, and makes no sound of its own.
 *
 * @param title Names the kind of alert, for that header.
 * @param tag Tells the alerts apart.
 */
internal fun NotificationManager.notifyInGroup(
    context: Context,
    alert: NotificationCompat.Builder,
    title: String,
    channelId: String,
    tag: String,
    id: Int,
    groupSummaryId: Int
) {
    val notification = alert.setGroup(channelId)
        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
        .build()
    val summary = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setGroup(channelId)
        .setGroupSummary(true)
        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
        .setAutoCancel(true)
        .setContentIntent(notification.contentIntent)
        .build()
    notify(tag, id, notification)
    notify(groupSummaryId, summary)
}
