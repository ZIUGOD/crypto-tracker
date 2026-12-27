package com.example.crypto_tracker.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.crypto_tracker.alerts.updateMoveAlertSchedule
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.live.LivePriceService
import com.example.crypto_tracker.widget.WidgetSync
import java.util.concurrent.TimeUnit

/**
 * Switches the periodic background price sync on or off. It must run only while something needs it
 * (a pinned coin); otherwise every install would poll the price providers for nothing.
 */
fun interface PriceSync {
    /** Starts (with the cadence of the chosen notification mode), re-times or stops the background sync. */
    fun setEnabled(enabled: Boolean)

    /** Runs one sync as soon as possible, e.g. so a notification shows right after a settings change. */
    fun refreshNow() = Unit

    companion object {
        /** Does nothing; the default for tests and previews. */
        val None = PriceSync { }
    }
}

/**
 * Android implementation. The fixed notification is kept up to date by [LivePriceService]; a WorkManager job every 15
 * minutes renews its charts and takes over whenever Android does not let the service run. Periodic notifications come
 * from the job alone, at the chosen interval.
 */
class WorkManagerPriceSync(
    context: Context,
    private val settings: NotificationSettingsStore = NotificationPreferences(context)
) : PriceSync {
    private val app = context.applicationContext
    private val workManager = WorkManager.getInstance(app)
    private val needsNetwork = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun setEnabled(enabled: Boolean) {
        if (enabled) {
            val request = PeriodicWorkRequestBuilder<CryptoPriceWorker>(syncIntervalMinutes(settings), TimeUnit.MINUTES)
                .setConstraints(needsNetwork)
                .build()
            // UPDATE keeps the running schedule when nothing changed and applies a new interval when it did.
            workManager.enqueueUniquePeriodicWork(
                AppConfig.Timing.PERIODIC_SYNC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        } else {
            workManager.cancelUniqueWork(AppConfig.Timing.PERIODIC_SYNC_WORK_NAME)
        }
        updateMoveAlertSchedule(app) // It depends on the same pins and mode.
        LivePriceService.update(app)
    }

    /** Runs the sync once, as soon as there is a network. Takes the place of one that failed and is waiting to retry. */
    override fun refreshNow() {
        if (NotificationPreferences(app).getSelectedCoinIds().isEmpty()) return
        if (LivePriceService.update(app)) return
        val request = OneTimeWorkRequestBuilder<CryptoPriceWorker>().setConstraints(needsNetwork).build()
        workManager.enqueueUniqueWork(AppConfig.Timing.REFRESH_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }
}

/**
 * The answer of a background job whose fetch failed: a few quick retries, then the next regular run. Without the
 * limit the wait doubles for as long as a failure lasts, and prices would stay old long after it ended.
 */
internal fun CoroutineWorker.retryOrWaitForNextRun(): ListenableWorker.Result =
    if (runAttemptCount < AppConfig.Timing.MAX_SYNC_RETRIES) ListenableWorker.Result.retry() else ListenableWorker.Result.failure()

/** Receives the Refresh action of the notification and of the widget. */
class PriceRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WidgetSync(context).refreshNow()
        WorkManagerPriceSync(context).refreshNow()
    }
}
