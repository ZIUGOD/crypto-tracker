package com.example.crypto_tracker.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.data.repository.appCryptoRepository

/**
 * Background worker: refreshes the price notification for the pinned coins.
 * A failed fetch is reported as [Result.retry] so WorkManager backs off and tries again.
 */
class CryptoPriceWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val repository: ICryptoRepository = appCryptoRepository(appContext)
    private val notifier: PriceNotifier = CryptoNotificationManager(appContext)
    private val pinnedStore: PinnedCoinsStore = NotificationPreferences(appContext)

    override suspend fun doWork(): Result =
        if (syncPinnedPrices(repository, notifier, pinnedStore)) Result.success() else Result.retry()
}

/**
 * One sync pass. With nothing pinned it does no network call at all.
 * @return false when the fetch failed and should be retried.
 */
internal suspend fun syncPinnedPrices(
    repository: ICryptoRepository,
    notifier: PriceNotifier,
    pinnedStore: PinnedCoinsStore
): Boolean {
    val pinned = pinnedStore.getSelectedCoinIds()
    if (pinned.isEmpty()) return true

    return repository.fetchTopCryptos().fold(
        onSuccess = { coins ->
            if (coins.isNotEmpty()) {
                val fetchedAt = System.currentTimeMillis()
                notifier.prepare(coins, pinned)
                notifier.showPortfolioNotification(coins, pinned, fetchedAt)
            }
            true
        },
        onFailure = { false }
    )
}
