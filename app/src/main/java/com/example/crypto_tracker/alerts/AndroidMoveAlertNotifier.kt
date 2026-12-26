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
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.AppLocale
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.notification.NotificationCategory
import com.example.crypto_tracker.notification.notifyInGroup

/** Posts one notification with sound per coin, on a channel of its own in the group of the alerts. */
class AndroidMoveAlertNotifier(baseContext: Context) : MoveAlertNotifier {
    // Localized with the language chosen in Settings, also when running from the background worker.
    private val context: Context = AppLocale.wrap(baseContext)
    private val locale = context.resources.configuration.locales[0]
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(
                AppConfig.MoveAlerts.CHANNEL_ID,
                context.getString(R.string.move_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.move_channel_description)
                group = NotificationCategory.ALERTS.ensureGroup(manager, context)
            }
        )
    }

    override fun canNotify(): Boolean = NotificationCategory.ALERTS.canNotify(manager, AppConfig.MoveAlerts.CHANNEL_ID)

    override fun notifyMoved(coin: CryptoCoin) {
        val change = formatChange(coin.priceChangePercentage24h, locale)
        val notification = NotificationCompat.Builder(context, AppConfig.MoveAlerts.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.move_notification_title, coin.name, change))
            .setContentText(
                context.getString(R.string.move_notification_text, formatSmartPrice(coin.currentPrice, coin.currency, locale))
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
        manager.notifyInGroup(
            context,
            notification,
            title = context.getString(R.string.move_channel_name),
            channelId = AppConfig.MoveAlerts.CHANNEL_ID,
            tag = coin.id,
            id = AppConfig.MoveAlerts.NOTIFICATION_ID,
            groupSummaryId = AppConfig.MoveAlerts.GROUP_SUMMARY_ID
        )
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, REQUEST_OPEN_APP, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val REQUEST_OPEN_APP = 5
    }
}
