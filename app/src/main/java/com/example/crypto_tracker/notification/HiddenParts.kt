package com.example.crypto_tracker.notification

import android.app.NotificationManager
import android.content.Context
import com.example.crypto_tracker.alerts.PriceAlertStore
import com.example.crypto_tracker.alerts.WorkManagerPriceAlertSync
import com.example.crypto_tracker.alerts.updateMoveAlertSchedule
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences

/**
 * Cancels the background jobs of the parts that were just hidden, with the notifications they left, and schedules those
 * of the parts that came back. The prices, their notification and the widget are up to the Home screen.
 */
fun applyHiddenParts(context: Context) {
    val simpleMode = SimpleModePreferences(context)
    PriceAlertStore.shared(context).forgetSidesOfHidden()
    WorkManagerPriceAlertSync(context).update()
    updateMoveAlertSchedule(context)
    WorkManagerNewsSync(context).update()

    val channels = buildSet {
        if (simpleMode.hides(HideablePart.NEWS)) add(AppConfig.News.CHANNEL_ID)
        if (simpleMode.hides(HideablePart.ALERTS)) {
            add(AppConfig.Alerts.CHANNEL_ID)
            add(AppConfig.MoveAlerts.CHANNEL_ID)
        }
    }
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    manager.activeNotifications.filter { it.notification.channelId in channels }.forEach { manager.cancel(it.tag, it.id) }
}
