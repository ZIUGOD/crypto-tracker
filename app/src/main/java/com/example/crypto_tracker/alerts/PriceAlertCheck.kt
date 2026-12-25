package com.example.crypto_tracker.alerts

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.repository.CoinPriceRepository
import com.example.crypto_tracker.data.repository.CoinPriceSource
import com.example.crypto_tracker.notification.retryOrWaitForNextRun
import java.util.concurrent.TimeUnit

/** Tells the user that an alert was reached. */
interface PriceAlertNotifier {
    /** False while Android would not show the alert. */
    fun canNotify(): Boolean
    fun notifyReached(alert: PriceAlert, price: Double)
}

/** Keeps the background check scheduled only while an alert is on. Call it after every change. */
fun interface PriceAlertSync {
    fun update()
}

/**
 * One check of every active alert. Without active alerts, or while notifications are blocked, it makes no
 * network call; a blocked alert stays on instead of firing unseen.
 *
 * @return false when the prices could not be fetched and it should be retried.
 */
internal suspend fun checkPriceAlerts(
    store: PriceAlertStore,
    prices: CoinPriceSource,
    notifier: PriceAlertNotifier
): Boolean {
    val active = store.alerts.value.filter { it.active }
    if (active.isEmpty() || !notifier.canNotify()) return true

    val current = prices.pricesOf(
        coinIds = active.mapTo(LinkedHashSet()) { it.coinId },
        currencies = active.mapTo(LinkedHashSet()) { it.currency }
    ).getOrElse { return false }

    for (alert in active) {
        val price = current[alert.coinId]?.get(alert.currency) ?: continue
        when {
            alert.direction == null ->
                store.replace(alert, alert.copy(direction = AlertDirection.towards(alert.target, price)))
            alert.isReachedBy(price) ->
                if (store.replace(alert, alert.copy(active = false))) notifier.notifyReached(alert, price)
        }
    }
    return true
}

/** The same check with prices already at hand. Alerts of other coins, or in another currency, wait for the worker. */
internal suspend fun checkPriceAlerts(store: PriceAlertStore, coins: List<CryptoCoin>, notifier: PriceAlertNotifier) {
    val prices = coins.associate { it.id to mapOf(it.currency to it.currentPrice) }
    checkPriceAlerts(store, { _, _ -> Result.success(prices) }, notifier)
}

/** Runs [checkPriceAlerts] in the background, also with the app closed. */
class PriceAlertWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val store = PriceAlertStore.shared(applicationContext)
        val done = checkPriceAlerts(store, CoinPriceRepository(), AndroidPriceAlertNotifier(applicationContext))
        // The last alert may just have fired: nothing left to check for.
        if (!store.hasActive) WorkManagerPriceAlertSync(applicationContext).update()
        return if (done) Result.success() else retryOrWaitForNextRun()
    }
}

class WorkManagerPriceAlertSync(private val context: Context) : PriceAlertSync {
    override fun update() {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!PriceAlertStore.shared(context).hasActive) {
            workManager.cancelUniqueWork(AppConfig.Alerts.CHECK_WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<PriceAlertWorker>(AppConfig.Alerts.CHECK_INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // UPDATE keeps the running schedule, so adding an alert does not postpone the next check.
        workManager.enqueueUniquePeriodicWork(
            AppConfig.Alerts.CHECK_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
