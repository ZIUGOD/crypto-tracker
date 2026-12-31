package com.example.crypto_tracker.live

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.crypto_tracker.alerts.AndroidPriceAlertNotifier
import com.example.crypto_tracker.alerts.MoveAlerts
import com.example.crypto_tracker.alerts.PriceAlertStore
import com.example.crypto_tracker.alerts.checkPriceAlerts
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.BatteryReminder
import com.example.crypto_tracker.data.preferences.CurrencyPreferences
import com.example.crypto_tracker.data.preferences.NotificationMode
import com.example.crypto_tracker.data.preferences.NotificationPreferences
import com.example.crypto_tracker.data.repository.appCryptoRepository
import com.example.crypto_tracker.data.repository.currentNetwork
import com.example.crypto_tracker.data.repository.pinnedCoinCache
import com.example.crypto_tracker.posting.CryptoNotificationManager
import com.example.crypto_tracker.posting.LiveNotification
import com.example.crypto_tracker.posting.NotificationAccess
import com.example.crypto_tracker.posting.isBatteryOptimized
import com.example.crypto_tracker.posting.notificationAccess
import com.example.crypto_tracker.widget.AndroidPriceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while the fixed notification is on, so [LivePriceUpdater] can refresh it every minute, which
 * WorkManager (15 minutes at least) cannot. The notification of the service is the price notification itself.
 */
class LivePriceService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val orders = MutableStateFlow(0)
    private val awake = MutableStateFlow(true)
    private val notifier by lazy { CryptoNotificationManager(this) }
    private var isUpdating = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            awake.value = intent.action == Intent.ACTION_SCREEN_ON
            if (awake.value && !isWanted(context)) stop() // E.g. notifications were blocked meanwhile.
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        awake.value = getSystemService(PowerManager::class.java).isInteractive
        val screen = IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) }
        ContextCompat.registerReceiver(this, screenReceiver, screen, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // First of all: Android closes the app when a service it was asked to start does not get here.
        if (!enterForeground()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        orders.value = startId
        if (!isWanted(this)) {
            stop()
            return START_NOT_STICKY
        }
        if (!isUpdating) startUpdating()
        return START_STICKY
    }

    private fun enterForeground(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, AppConfig.Notifications.SUMMARY_NOTIFICATION_ID, notifier.current(), type)
        running = this
        true
    } catch (e: RuntimeException) {
        // Android restarted the service in the background, where it may not always run. The background job goes on.
        Log.w(TAG, "Not allowed in the foreground", e)
        false
    }

    private fun startUpdating() {
        isUpdating = true
        val pinnedCache = pinnedCoinCache(this)
        val updater = LivePriceUpdater(
            feed = BinanceFeed(),
            repository = appCryptoRepository(this),
            caches = listOf(CoinCachePreferences(this), pinnedCache),
            pinnedCache = pinnedCache,
            pinnedStore = NotificationPreferences(this),
            notifier = notifier,
            widget = AndroidPriceWidget(this),
            currency = CurrencyPreferences(this)::getCurrency,
            onLivePrices = ::checkAlerts,
            elapsed = SystemClock::elapsedRealtime
        )
        scope.launch { updater.run(orders, awake, currentNetwork(this@LivePriceService)) }
    }

    /** Alerts of the pinned coins do not have to wait for their own check, which runs every 15 minutes at best. */
    private suspend fun checkAlerts(coins: List<CryptoCoin>) {
        val store = PriceAlertStore.shared(this)
        // A new notifier each time: the language may have changed.
        if (store.hasActive) checkPriceAlerts(store, coins, AndroidPriceAlertNotifier(this))
        MoveAlerts(this).check(coins)
    }

    /** Unless another start is on its way, which then decides for itself. */
    private fun stop() {
        if (!stopSelfResult(orders.value)) return
        running = null
        scope.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        if (running === this) running = null
        scope.cancel()
        unregisterReceiver(screenReceiver)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "LivePriceService"

        @Volatile
        private var running: LivePriceService? = null
            set(value) {
                field = value
                LiveNotification.isOn = value != null
            }

        private fun isWanted(context: Context): Boolean {
            val preferences = NotificationPreferences(context)
            return AppConfig.LivePrices.ENABLED &&
                preferences.getMode() == NotificationMode.FIXED &&
                preferences.getSelectedCoinIds().isNotEmpty() &&
                notificationAccess(context) == NotificationAccess.ALLOWED
        }

        /**
         * Call when anything it depends on changed: starts it, updates the notification at once, or stops it.
         *
         * @return whether it now takes care of the notification.
         */
        fun update(context: Context): Boolean {
            if (!isWanted(context)) {
                running?.stop()
                return false
            }
            return try {
                ContextCompat.startForegroundService(context, Intent(context, LivePriceService::class.java))
                true
            } catch (e: IllegalStateException) {
                // Android 12+ refuses most starts from the background while it optimizes the app's battery use.
                Log.w(TAG, "Not allowed to start now", e)
                if (running == null && isBatteryOptimized(context)) BatteryReminder(context).markStopped()
                running != null
            }
        }
    }
}
