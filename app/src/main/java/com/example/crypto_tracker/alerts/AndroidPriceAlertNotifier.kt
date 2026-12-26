package com.example.crypto_tracker.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.crypto_tracker.MainActivity
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.AppLocale
import com.example.crypto_tracker.format.formatExactPrice
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.notification.NotificationCategory
import com.example.crypto_tracker.notification.notifyInGroup

/** Posts one notification with sound per alert, on a channel of its own. */
class AndroidPriceAlertNotifier(baseContext: Context) : PriceAlertNotifier {
    // Localized with the language chosen in Settings, also when running from the background worker.
    private val context: Context = AppLocale.wrap(baseContext)
    private val locale = context.resources.configuration.locales[0]
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(
                AppConfig.Alerts.CHANNEL_ID,
                context.getString(R.string.alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.alert_channel_description)
                group = NotificationCategory.ALERTS.ensureGroup(manager, context)
            }
        )
    }

    override fun canNotify(): Boolean = NotificationCategory.ALERTS.canNotify(manager, AppConfig.Alerts.CHANNEL_ID)

    override fun notifyReached(alert: PriceAlert, price: Double) {
        val title = if (alert.direction == AlertDirection.FALLS) R.string.alert_notification_fell else R.string.alert_notification_rose
        val notification = NotificationCompat.Builder(context, AppConfig.Alerts.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(title, alert.name, formatExactPrice(alert.target, alert.currency, locale)))
            .setContentText(context.getString(R.string.alert_notification_text, formatSmartPrice(price, alert.currency, locale)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
        manager.notifyInGroup(
            context,
            notification,
            title = context.getString(R.string.alert_channel_name),
            channelId = AppConfig.Alerts.CHANNEL_ID,
            tag = alert.id,
            id = AppConfig.Alerts.NOTIFICATION_ID,
            groupSummaryId = AppConfig.Alerts.GROUP_SUMMARY_ID
        )
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, REQUEST_OPEN_APP, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val REQUEST_OPEN_APP = 3
    }
}
