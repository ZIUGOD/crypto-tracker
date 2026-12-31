package com.example.crypto_tracker.posting

import android.app.Notification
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
import com.example.crypto_tracker.data.preferences.NotificationMode
import com.example.crypto_tracker.data.preferences.NotificationPreferences
import com.example.crypto_tracker.data.preferences.NotificationSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Posts one notification that summarizes every pinned coin, and removes it when none is left. In fixed mode it is
 * ongoing and quietly kept up to date; in periodic mode each one is a new message. Swiped away, it comes back in
 * both, see `PriceReturnReceiver`.
 * Pinned coins missing from the latest list are left out instead of keeping a stale price on screen.
 * The notification is re-posted on every update so its time always says when the prices were fetched.
 */
class CryptoNotificationManager(
    baseContext: Context,
    private val settings: NotificationSettingsStore = NotificationPreferences(baseContext)
) : PriceNotifier {

    private val appContext: Context = baseContext.applicationContext

    private val systemManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createNotificationChannel(AppLocale.wrap(appContext))
    }

    override fun canNotify(): Boolean = notificationAccess(appContext) == NotificationAccess.ALLOWED

    override fun isLive(): Boolean = LiveNotification.isOn

    /** The price notification on screen, or one that announces it, for the service that has to show one at once. */
    fun current(): Notification = showing() ?: AppLocale.wrap(appContext).let { context ->
        NotificationCompat.Builder(context, AppConfig.Notifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_loading))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent(context))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) {
        val pinned = coins.filter { it.id in selectedCoinIds }
        if (pinned.isEmpty()) return cancel()
        val request = latestPost.begin()
        scope.launch {
            // Prices never wait for logos: they are shown at once, and again with the logos.
            post(request, pinned, fetchedAtMillis)
            if (CoinLogos.missing(pinned).isEmpty()) return@launch
            CoinLogos.load(appContext, pinned)
            post(request, pinned, fetchedAtMillis, isRepeat = true)
        }
    }

    override suspend fun showAndWait(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) {
        val pinned = coins.filter { it.id in selectedCoinIds }
        if (pinned.isEmpty()) return cancel()
        val request = latestPost.begin()
        withContext(Dispatchers.Default) {
            withTimeoutOrNull(AppConfig.Notifications.LOGO_TIMEOUT_MS) { CoinLogos.load(appContext, pinned) }
            post(request, pinned, fetchedAtMillis)
        }
    }

    override fun cancel() {
        latestPost.begin { systemManager.cancel(AppConfig.Notifications.SUMMARY_NOTIFICATION_ID) }
    }

    fun isShowing(): Boolean = showing() != null

    private fun showing(): Notification? =
        systemManager.activeNotifications.find { it.id == AppConfig.Notifications.SUMMARY_NOTIFICATION_ID }?.notification

    /** @param isRepeat The same prices again, which must not alert a second time. */
    private fun post(request: Int, pinned: List<CryptoCoin>, fetchedAtMillis: Long, isRepeat: Boolean = false) {
        val notification = build(pinned, fetchedAtMillis, isRepeat)
        latestPost.finish(request) {
            systemManager.notify(AppConfig.Notifications.SUMMARY_NOTIFICATION_ID, notification)
        }
    }

    private fun build(pinned: List<CryptoCoin>, fetchedAtMillis: Long, isRepeat: Boolean): Notification {
        // Localized on every post: the language may change while this object lives.
        val context = AppLocale.wrap(appContext)
        val locale = context.resources.configuration.locales[0]
        val views = PriceNotificationViews(context, appContext, locale)
        val rows = pinned.map { notificationRow(it, locale) }
        val fixed = settings.getMode() == NotificationMode.FIXED
        return NotificationCompat.Builder(context, AppConfig.Notifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(plainTitle(rows))
            .setContentText(plainText(rows))
            .setCustomContentView(views.collapsed(pinned, rows))
            .setCustomBigContentView(views.expanded(pinned, rows, fetchedAtMillis))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setWhen(fetchedAtMillis)
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(fixed || isRepeat) // A periodic one is a new message each time and must show again.
            .setOngoing(fixed)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE) // Or Android waits 10 s.
            .setContentIntent(openAppIntent(context))
            .setDeleteIntent(broadcast(context, REQUEST_DISMISSED, PRICE_RETURN_RECEIVER))
            .addAction(
                0,
                context.getString(R.string.notification_action_refresh),
                refreshIntent(context)
            )
            .build()
    }

    private fun createNotificationChannel(context: Context) {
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
        // Shared by every instance (screens, worker and receiver), as they all post the same notification.
        val latestPost = LatestPost()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

/** Whether the live price service has the price notification now. Only the service changes it. */
internal object LiveNotification {
    @Volatile
    var isOn = false
}

/** By name: the receivers start work of the whole app, which this package knows nothing about. A test compares them. */
internal const val PRICE_REFRESH_RECEIVER = "com.example.crypto_tracker.notification.PriceRefreshReceiver"
internal const val PRICE_RETURN_RECEIVER = "com.example.crypto_tracker.notification.PriceReturnReceiver"

private const val REQUEST_OPEN_APP = 1
private const val REQUEST_REFRESH = 2
private const val REQUEST_DISMISSED = 5

/** Brings the existing app task forward instead of clearing it, so tapping never loses the user's place. */
internal fun openAppIntent(context: Context): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    return PendingIntent.getActivity(context, REQUEST_OPEN_APP, intent, PendingIntent.FLAG_IMMUTABLE)
}

/** Asks for new prices, from the notification or the widget. */
internal fun refreshIntent(context: Context): PendingIntent =
    broadcast(context, REQUEST_REFRESH, PRICE_REFRESH_RECEIVER)

private fun broadcast(context: Context, request: Int, receiver: String): PendingIntent {
    // In the foreground, so Android delivers it at once even when the app is closed.
    val intent = Intent().setClassName(context, receiver).addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
    return PendingIntent.getBroadcast(context, request, intent, PendingIntent.FLAG_IMMUTABLE)
}
