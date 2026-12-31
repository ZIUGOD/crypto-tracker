package com.example.crypto_tracker.notification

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
import com.example.crypto_tracker.posting.NotificationCategory
import com.example.crypto_tracker.posting.notificationRow
import com.example.crypto_tracker.posting.openAppIntent

/** Posts one silent notification with a line per coin. The one of the next day takes its place. */
class AndroidDailySummaryNotifier(baseContext: Context) : DailySummaryNotifier {
    // Localized with the language chosen in Settings, also when running from the background worker.
    private val context: Context = AppLocale.wrap(baseContext)
    private val locale = context.resources.configuration.locales[0]
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(
                AppConfig.DailySummary.CHANNEL_ID,
                context.getString(R.string.summary_title),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.summary_channel_description)
                group = NotificationCategory.PRICES.ensureGroup(manager, context)
            }
        )
    }

    override fun canNotify(): Boolean = NotificationCategory.PRICES.canNotify(manager, AppConfig.DailySummary.CHANNEL_ID)

    override fun notifySummary(coins: List<CryptoCoin>) {
        val lines = coins.map { coin ->
            notificationRow(coin, locale).let { "${it.symbol} ${it.price} ${if (it.isRising) "▲" else "▼"} ${it.change}" }
        }
        val style = NotificationCompat.InboxStyle().also { inbox -> lines.forEach(inbox::addLine) }
        manager.notify(
            AppConfig.DailySummary.NOTIFICATION_ID,
            builder().setContentText(lines.joinToString(" · ")).setStyle(style).build()
        )
        // Makes the group complete: Android 16+ would otherwise bundle it with the pinned prices (AndroidNewsNotifier).
        manager.notify(AppConfig.DailySummary.GROUP_SUMMARY_ID, builder().setGroupSummary(true).build())
    }

    private fun builder() = NotificationCompat.Builder(context, AppConfig.DailySummary.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(context.getString(R.string.summary_title))
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setAutoCancel(true)
        .setGroup(AppConfig.DailySummary.CHANNEL_ID)
        .setContentIntent(openAppIntent())

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, REQUEST_OPEN_APP, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val REQUEST_OPEN_APP = 6
    }
}
