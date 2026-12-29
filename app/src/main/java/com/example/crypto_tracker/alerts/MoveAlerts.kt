package com.example.crypto_tracker.alerts

import android.content.Context
import android.content.SharedPreferences
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.data.repository.appCryptoRepository
import com.example.crypto_tracker.format.roundedChange
import com.example.crypto_tracker.notification.NotificationMode
import com.example.crypto_tracker.notification.NotificationPreferences
import com.example.crypto_tracker.notification.PinnedCoinsStore
import com.example.crypto_tracker.notification.retryOrWaitForNextRun
import com.example.crypto_tracker.widget.AndroidPriceWidget
import com.example.crypto_tracker.widget.PriceWidget
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** The alert for a pinned coin that moved a lot in 24 hours: whether it is on, from how much, and what was told. */
interface MoveAlertStore {
    fun isEnabled(): Boolean

    /** Switching it on forgets what was told, so it starts afresh. */
    fun setEnabled(enabled: Boolean)

    /** The change that sets it off, in percent, up or down. */
    fun getPercent(): Double
    fun setPercent(percent: Double)

    /** False when [coinId] was already told about less than a day ago; otherwise remembers that it is told now. */
    fun claim(coinId: String, nowMillis: Long): Boolean
}

/** To one decimal and within the limits; also protects against edited storage. */
internal fun validMovePercent(percent: Double): Double =
    if (!percent.isFinite()) AppConfig.MoveAlerts.DEFAULT_PERCENT
    else (Math.round(percent * 10) / 10.0).coerceIn(AppConfig.MoveAlerts.MIN_PERCENT, AppConfig.MoveAlerts.MAX_PERCENT)

/** SharedPreferences-backed [MoveAlertStore]. Off by default. */
class MoveAlertPreferences(private val prefs: SharedPreferences) : MoveAlertStore {
    constructor(context: Context) :
        this(context.getSharedPreferences(AppConfig.Storage.PREF_NAME_MOVE_ALERTS, Context.MODE_PRIVATE))

    override fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    override fun setEnabled(enabled: Boolean) {
        val editor = prefs.edit().putBoolean(KEY_ENABLED, enabled)
        if (enabled) toldKeys().forEach(editor::remove)
        editor.apply()
    }

    override fun getPercent(): Double =
        validMovePercent(prefs.getString(KEY_PERCENT, null)?.toDoubleOrNull() ?: AppConfig.MoveAlerts.DEFAULT_PERCENT)

    override fun setPercent(percent: Double) =
        prefs.edit().putString(KEY_PERCENT, validMovePercent(percent).toString()).apply()

    // One lock for the whole app: the live service and the background job may look at the same coin at once.
    override fun claim(coinId: String, nowMillis: Long): Boolean = synchronized(lock) {
        val toldAt = prefs.getLong(KEY_TOLD + coinId, 0L)
        // A time in the future (clock changed) says nothing.
        if (toldAt > 0 && nowMillis - toldAt in 0 until AppConfig.MoveAlerts.REPEAT_AFTER_MS) return false
        prefs.edit().putLong(KEY_TOLD + coinId, nowMillis).apply()
        true
    }

    private fun toldKeys() = prefs.all.keys.filter { it.startsWith(KEY_TOLD) }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_PERCENT = "percent"
        const val KEY_TOLD = "told_at_"
        val lock = Any()
    }
}

/** Tells the user that a coin moved a lot. */
interface MoveAlertNotifier {
    /** False while Android would not show the alert. */
    fun canNotify(): Boolean
    fun notifyMoved(coin: CryptoCoin)
}

/** Looks at prices that were fetched for something else, so most checks cost no request of their own. */
interface MoveWatcher {
    fun isWanted(): Boolean
    fun check(coins: List<CryptoCoin>)

    companion object {
        /** Watches nothing; the default for tests. */
        val None = object : MoveWatcher {
            override fun isWanted() = false
            override fun check(coins: List<CryptoCoin>) = Unit
        }
    }
}

class MoveAlerts(
    private val store: MoveAlertStore,
    private val pinnedStore: PinnedCoinsStore,
    private val notifier: MoveAlertNotifier,
    /** Whether the user hides the alerts now. */
    private val isHidden: () -> Boolean = { false },
    private val now: () -> Long = System::currentTimeMillis
) : MoveWatcher {
    constructor(context: Context) :
        this(
            MoveAlertPreferences(context), NotificationPreferences(context), AndroidMoveAlertNotifier(context),
            isHidden = { SimpleModePreferences(context).hides(HideablePart.ALERTS) }
        )

    override fun isWanted(): Boolean =
        store.isEnabled() && !isHidden() && pinnedStore.getSelectedCoinIds().isNotEmpty() && notifier.canNotify()

    /** @param coins With prices of now, never saved ones. Those that are not pinned are ignored. */
    override fun check(coins: List<CryptoCoin>) {
        if (!isWanted()) return
        val pinned = pinnedStore.getSelectedCoinIds()
        val percent = store.getPercent()
        coins.filter { it.id in pinned && abs(roundedChange(it.priceChangePercentage24h)) >= percent }
            .forEach { if (store.claim(it.id, now())) notifier.notifyMoved(it) }
    }
}

/**
 * The check for periodic notifications, whose own job may run hours apart. With the fixed one this is not scheduled:
 * the live service and the 15-minute job already bring the prices.
 */
class MoveAlertWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val done = checkMoves(
            MoveAlerts(applicationContext),
            appCryptoRepository(applicationContext),
            NotificationPreferences(applicationContext),
            AndroidPriceWidget(applicationContext)
        )
        return if (done) Result.success() else retryOrWaitForNextRun()
    }
}

/** @return false when the prices could not be fetched and it should be retried. */
internal suspend fun checkMoves(
    moves: MoveWatcher,
    repository: ICryptoRepository,
    pinnedStore: PinnedCoinsStore,
    widget: PriceWidget = PriceWidget.None
): Boolean {
    if (!moves.isWanted()) return true
    val coins = repository.fetchCoins(pinnedStore.getSelectedCoinIds()).getOrElse { return false }
    moves.check(coins)
    widget.updateAndWait() // The prices were saved, so it can show them too.
    return true
}

/** Whether [MoveAlertWorker] has to run. */
internal fun needsOwnMoveCheck(enabled: Boolean, hasPins: Boolean, mode: NotificationMode): Boolean =
    enabled && hasPins && mode == NotificationMode.PERIODIC

/** Schedules or cancels [MoveAlertWorker]. Call it after the switch, the pins or the notification mode changed. */
fun updateMoveAlertSchedule(context: Context) {
    val workManager = WorkManager.getInstance(context.applicationContext)
    val preferences = NotificationPreferences(context)
    val enabled = MoveAlertPreferences(context).isEnabled() && !SimpleModePreferences(context).hides(HideablePart.ALERTS)
    if (!needsOwnMoveCheck(enabled, preferences.getSelectedCoinIds().isNotEmpty(), preferences.getMode())) {
        workManager.cancelUniqueWork(AppConfig.MoveAlerts.CHECK_WORK_NAME)
        return
    }
    val request = PeriodicWorkRequestBuilder<MoveAlertWorker>(AppConfig.Alerts.CHECK_INTERVAL_MINUTES, TimeUnit.MINUTES)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    workManager.enqueueUniquePeriodicWork(AppConfig.MoveAlerts.CHECK_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
}
