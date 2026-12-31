package com.example.crypto_tracker.background

import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.crypto_tracker.config.AppConfig
import java.util.concurrent.TimeUnit

/** Every background job of the app asks for something on the internet. */
@PublishedApi
internal val needsNetwork: Constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

/**
 * Keeps [W] running under [name], once every [every]. Asked again, the running schedule stays when nothing changed, so
 * a change elsewhere does not postpone the next run, and a new interval applies when it did.
 */
internal inline fun <reified W : ListenableWorker> WorkManager.runPeriodically(
    name: String,
    every: Long,
    unit: TimeUnit,
    adjust: PeriodicWorkRequest.Builder.() -> Unit = {}
) {
    val request = PeriodicWorkRequestBuilder<W>(every, unit).setConstraints(needsNetwork).apply(adjust).build()
    enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, request)
}

/** Runs [W] once, as soon as there is a network. Takes the place of one that failed and is waiting to retry. */
internal inline fun <reified W : ListenableWorker> WorkManager.runOnce(name: String) {
    enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<W>().setConstraints(needsNetwork).build())
}

/**
 * The answer of a background job whose fetch failed: a few quick retries, then the next regular run. Without the
 * limit the wait doubles for as long as a failure lasts, and prices would stay old long after it ended.
 */
internal fun CoroutineWorker.retryOrWaitForNextRun(): ListenableWorker.Result =
    if (runAttemptCount < AppConfig.Timing.MAX_SYNC_RETRIES) ListenableWorker.Result.retry() else ListenableWorker.Result.failure()
