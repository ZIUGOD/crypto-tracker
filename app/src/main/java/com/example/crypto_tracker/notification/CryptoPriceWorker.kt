package com.example.crypto_tracker.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.crypto_tracker.alerts.MoveAlerts
import com.example.crypto_tracker.alerts.MoveWatcher
import com.example.crypto_tracker.background.retryOrWaitForNextRun
import com.example.crypto_tracker.data.preferences.NotificationPreferences
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.data.repository.appCryptoRepository
import com.example.crypto_tracker.live.LivePriceService
import com.example.crypto_tracker.posting.CryptoNotificationManager
import com.example.crypto_tracker.posting.PriceNotifier
import com.example.crypto_tracker.widget.AndroidPriceWidget
import com.example.crypto_tracker.widget.PriceWidget

/**
 * Background worker: refreshes the price notification of the pinned coins. The widget has its own (WidgetSync).
 * A failed fetch is tried again a few times, see [retryOrWaitForNextRun].
 */
class CryptoPriceWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val repository: ICryptoRepository = appCryptoRepository(appContext)
    private val notifier: PriceNotifier = CryptoNotificationManager(appContext)
    private val pinnedStore: PinnedCoinsStore = NotificationPreferences(appContext)
    private val widget: PriceWidget = AndroidPriceWidget(appContext)

    override suspend fun doWork(): Result {
        // Android may have ended the service. It only lets the job start it again while the battery use is not optimized.
        if (!notifier.isLive()) LivePriceService.update(applicationContext)
        return if (syncPinnedPrices(repository, notifier, pinnedStore, widget, MoveAlerts(applicationContext))) Result.success() else retryOrWaitForNextRun()
    }
}

/**
 * One sync pass. With nothing pinned, or while nothing would show the prices (notifications blocked, no
 * alert of big moves), it does no network call at all. The live price service posts what is saved here by itself.
 * @return false when the fetch failed and should be retried.
 */
internal suspend fun syncPinnedPrices(
    repository: ICryptoRepository,
    notifier: PriceNotifier,
    pinnedStore: PinnedCoinsStore,
    widget: PriceWidget = PriceWidget.None,
    moves: MoveWatcher = MoveWatcher.None
): Boolean {
    val pinned = pinnedStore.getSelectedCoinIds()
    val canNotify = notifier.canNotify()
    if (pinned.isEmpty() || !(canNotify || moves.isWanted())) return true

    return repository.fetchCoins(pinned).fold(
        onSuccess = { coins ->
            if (coins.isNotEmpty() && canNotify && !notifier.isLive()) {
                // Read again: the user may have unpinned a coin while the prices were on their way.
                notifier.showAndWait(coins, pinnedStore.getSelectedCoinIds(), System.currentTimeMillis())
            }
            moves.check(coins)
            widget.updateAndWait() // It takes these prices for the favorites that are also pinned.
            true
        },
        onFailure = { false }
    )
}
