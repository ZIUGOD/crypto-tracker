package com.example.crypto_tracker.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.crypto_tracker.config.AppConfig
import java.util.concurrent.TimeUnit

/**
 * Switches the periodic background price sync on or off. It must run only while something needs it
 * (a pinned coin); otherwise every install would poll the price providers for nothing.
 */
fun interface PriceSync {
    fun setEnabled(enabled: Boolean)

    companion object {
        /** Does nothing; the default for tests and previews. */
        val None = PriceSync { }
    }
}

/** WorkManager implementation: a 15-minute periodic job, plus a one-off refresh for the notification action. */
class WorkManagerPriceSync(context: Context) : PriceSync {
    private val workManager = WorkManager.getInstance(context.applicationContext)
    private val needsNetwork = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun setEnabled(enabled: Boolean) {
        if (enabled) {
            val request = PeriodicWorkRequestBuilder<CryptoPriceWorker>(
                AppConfig.Timing.BACKGROUND_SYNC_INTERVAL_MINUTES,
                TimeUnit.MINUTES
            ).setConstraints(needsNetwork).build()
            workManager.enqueueUniquePeriodicWork(
                AppConfig.Timing.PERIODIC_SYNC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } else {
            workManager.cancelUniqueWork(AppConfig.Timing.PERIODIC_SYNC_WORK_NAME)
        }
    }

    /** Runs the sync once, as soon as there is a network. A tap while one is already queued is ignored. */
    fun refreshNow() {
        val request = OneTimeWorkRequestBuilder<CryptoPriceWorker>().setConstraints(needsNetwork).build()
        workManager.enqueueUniqueWork(AppConfig.Timing.REFRESH_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }
}

/** Receives the notification's Refresh action. */
class PriceRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WorkManagerPriceSync(context).refreshNow()
    }
}
