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

/**
 * Posts one ongoing notification that summarizes every pinned coin, and removes it when none is left.
 * Pinned coins missing from the latest list are left out instead of keeping a stale price on screen.
 * The notification is re-posted on every update so its time always says when the prices were fetched.
 */
class CryptoNotificationManager(baseContext: Context) : PriceNotifier {

    // Localized with the language chosen in Settings, also when running from the background worker.
    private val context: Context = AppLocale.wrap(baseContext)
    private val locale = context.resources.configuration.locales[0]

    private val systemManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createNotificationChannel()
    }

    override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>) {
        val pinned = coins.filter { it.id in selectedCoinIds }
        if (pinned.isEmpty()) {
            systemManager.cancel(AppConfig.Notifications.SUMMARY_NOTIFICATION_ID)
            return
        }

        val summary = notificationSummary(pinned, locale)
        val expanded = NotificationCompat.InboxStyle().also { style -> summary.lines.forEach(style::addLine) }
        val notification = NotificationCompat.Builder(context, AppConfig.Notifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(summary.title)
            .setContentText(
                if (summary.hiddenCount > 0) context.getString(R.string.notification_more_coins, summary.hiddenCount)
                else summary.lines.first()
            )
            .setStyle(expanded)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openAppIntent())
            .addAction(0, context.getString(R.string.notification_action_refresh), refreshIntent())
            .build()
        systemManager.notify(AppConfig.Notifications.SUMMARY_NOTIFICATION_ID, notification)
    }

    /** Brings the existing app task forward instead of clearing it, so tapping never loses the user's place. */
    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, REQUEST_OPEN_APP, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun refreshIntent(): PendingIntent {
        val intent = Intent(context, PriceRefreshReceiver::class.java)
        return PendingIntent.getBroadcast(context, REQUEST_REFRESH, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            AppConfig.Notifications.CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            // DEFAULT (not LOW) so the small icon shows in the status bar; silent channels are hidden there.
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            setSound(null, null)
            enableVibration(false)
        }
        systemManager.createNotificationChannel(channel)
    }

    private companion object {
        const val REQUEST_OPEN_APP = 1
        const val REQUEST_REFRESH = 2
    }
}
