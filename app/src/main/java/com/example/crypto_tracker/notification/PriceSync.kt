package com.example.crypto_tracker.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import com.example.crypto_tracker.alerts.updateMoveAlertSchedule
import com.example.crypto_tracker.background.runOnce
import com.example.crypto_tracker.background.runPeriodically
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.NotificationPreferences
import com.example.crypto_tracker.data.preferences.NotificationSettingsStore
import com.example.crypto_tracker.data.preferences.syncIntervalMinutes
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

    override fun setEnabled(enabled: Boolean) {
        if (enabled) {
            workManager.runPeriodically<CryptoPriceWorker>(
                AppConfig.Timing.PERIODIC_SYNC_WORK_NAME, syncIntervalMinutes(settings), TimeUnit.MINUTES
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
        workManager.runOnce<CryptoPriceWorker>(AppConfig.Timing.REFRESH_WORK_NAME)
    }
}

/** Receives the Refresh action of the notification and of the widget. */
class PriceRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WidgetSync(context).refreshNow()
        WorkManagerPriceSync(context).refreshNow()
    }
}
