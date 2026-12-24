package com.example.crypto_tracker.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.data.repository.appCryptoRepository

/**
 * Background worker: refreshes the price notification for the pinned coins.
 * A failed fetch is tried again a few times, see [retryOrWaitForNextRun].
 */
class CryptoPriceWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val repository: ICryptoRepository = appCryptoRepository(appContext)
    private val notifier: PriceNotifier = CryptoNotificationManager(appContext)
    private val pinnedStore: PinnedCoinsStore = NotificationPreferences(appContext)

    override suspend fun doWork(): Result =
        if (syncPinnedPrices(repository, notifier, pinnedStore)) Result.success() else retryOrWaitForNextRun()
}

/**
 * One sync pass. With nothing pinned, or while notifications are blocked, it does no network call at all.
 * @return false when the fetch failed and should be retried.
 */
internal suspend fun syncPinnedPrices(
    repository: ICryptoRepository,
    notifier: PriceNotifier,
    pinnedStore: PinnedCoinsStore
): Boolean {
    val pinned = pinnedStore.getSelectedCoinIds()
    if (pinned.isEmpty() || !notifier.canNotify()) return true

    return repository.fetchCoins(pinned).fold(
        onSuccess = { coins ->
            if (coins.isNotEmpty()) {
                // Read again: the user may have unpinned a coin while the prices were on their way.
                notifier.showAndWait(coins, pinnedStore.getSelectedCoinIds(), System.currentTimeMillis())
            }
            true
        },
        onFailure = { false }
    )
}
