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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

/**
 * Posts one notification that summarizes every pinned coin, and removes it when none is left. In fixed mode it
 * is ongoing (cannot be swiped away); in periodic mode it is an ordinary one that alerts on every post.
 * Pinned coins missing from the latest list are left out instead of keeping a stale price on screen.
 * The notification is re-posted on every update so its time always says when the prices were fetched.
 */
class CryptoNotificationManager(
    baseContext: Context,
    private val settings: NotificationSettingsStore = NotificationPreferences(baseContext)
) : PriceNotifier {

    // Localized with the language chosen in Settings, also when running from the background worker.
    private val context: Context = AppLocale.wrap(baseContext)
    private val locale = context.resources.configuration.locales[0]
    private val views = PriceNotificationViews(context, locale)

    private val systemManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createNotificationChannel()
    }

    override suspend fun prepare(coins: List<CryptoCoin>, selectedCoinIds: Set<String>) {
        withTimeoutOrNull(AppConfig.Notifications.LOGO_TIMEOUT_MS) {
            CoinLogos.load(context, coins.filter { it.id in selectedCoinIds })
        }
    }

    override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) {
        val pinned = coins.filter { it.id in selectedCoinIds }
        if (pinned.isEmpty()) {
            cancel()
            return
        }
        val post = latestPost.incrementAndGet()
        val fixed = settings.getMode() == NotificationMode.FIXED
        // A periodic one is a new message each time and must show again.
        notify(pinned, fetchedAtMillis, fixed, alertOnce = fixed)

        // Prices never wait for logos: they are shown at once, and again with the logos if nothing newer came.
        if (CoinLogos.missing(pinned).isEmpty()) return
        logoScope.launch {
            CoinLogos.load(context, pinned)
            if (latestPost.get() == post) notify(pinned, fetchedAtMillis, fixed, alertOnce = true)
        }
    }

    private fun notify(pinned: List<CryptoCoin>, fetchedAtMillis: Long, fixed: Boolean, alertOnce: Boolean) {
        val rows = pinned.map { notificationRow(it, locale) }
        val notification = NotificationCompat.Builder(context, AppConfig.Notifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(plainTitle(rows))
            .setContentText(plainText(rows))
            .setCustomContentView(views.collapsed(pinned, rows, fetchedAtMillis))
            .setCustomBigContentView(views.expanded(pinned, rows))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setWhen(fetchedAtMillis)
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(alertOnce)
            .setOngoing(fixed)
            .setAutoCancel(!fixed)
            .setContentIntent(openAppIntent())
            .addAction(0, context.getString(R.string.notification_action_refresh), refreshIntent())
            .build()
        systemManager.notify(AppConfig.Notifications.SUMMARY_NOTIFICATION_ID, notification)
    }

    override fun cancel() {
        latestPost.incrementAndGet() // A post still waiting for logos must not bring it back.
        systemManager.cancel(AppConfig.Notifications.SUMMARY_NOTIFICATION_ID)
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
            group = NotificationCategory.PRICES.ensureGroup(systemManager, context)
            setSound(null, null)
            enableVibration(false)
        }
        systemManager.createNotificationChannel(channel)
    }

    private companion object {
        const val REQUEST_OPEN_APP = 1
        const val REQUEST_REFRESH = 2

        // Shared by every instance (screens and worker), as they all post the same notification.
        val latestPost = AtomicInteger()
        val logoScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
