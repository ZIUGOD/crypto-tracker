package com.example.crypto_tracker.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.crypto_tracker.background.retryOrWaitForNextRun
import com.example.crypto_tracker.background.runOnce
import com.example.crypto_tracker.background.runPeriodically
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.FavoriteCoinsStore
import com.example.crypto_tracker.data.preferences.FavoritePreferences
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.data.repository.appCryptoRepository
import com.example.crypto_tracker.data.repository.widgetCoinCache
import java.util.concurrent.TimeUnit

/**
 * New prices for the widget, whatever happens to the notification: it works with nothing pinned and with notifications
 * blocked. Runs only while a widget is placed and a coin has a star.
 */
class WidgetSync(context: Context) {
    private val app = context.applicationContext
    private val workManager = WorkManager.getInstance(app)

    private fun isWanted() = AndroidPriceWidget(app).isPlaced() && !FavoritePreferences(app).load().isNullOrEmpty()

    /** Call when the widgets or the favorites changed: starts or stops the job. */
    fun update() {
        if (!isWanted()) {
            workManager.cancelUniqueWork(AppConfig.Widget.SYNC_WORK_NAME)
            return
        }
        workManager.runPeriodically<WidgetWorker>(AppConfig.Widget.SYNC_WORK_NAME, AppConfig.Widget.SYNC_INTERVAL_MINUTES, TimeUnit.MINUTES)
    }

    /** Runs once, as soon as there is a network. */
    fun refreshNow() {
        if (!isWanted()) return
        workManager.runOnce<WidgetWorker>(AppConfig.Widget.REFRESH_WORK_NAME)
    }
}

class WidgetWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val repository = appCryptoRepository(applicationContext, focused = widgetCoinCache(applicationContext))
        val ok = syncWidget(repository, FavoritePreferences(applicationContext), AndroidPriceWidget(applicationContext))
        return if (ok) Result.success() else retryOrWaitForNextRun()
    }
}

/** @return false when the prices could not be fetched and should be asked for again. */
internal suspend fun syncWidget(repository: ICryptoRepository, favorites: FavoriteCoinsStore, widget: PriceWidget): Boolean {
    val wanted = favorites.load().orEmpty()
    if (wanted.isEmpty() || !widget.isPlaced()) return true
    // The repository saves its answer, which is what the widget draws.
    if (repository.fetchCoins(wanted).isFailure) return false
    widget.updateAndWait()
    return true
}
