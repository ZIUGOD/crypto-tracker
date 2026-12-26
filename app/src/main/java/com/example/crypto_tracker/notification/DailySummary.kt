package com.example.crypto_tracker.notification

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
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.sortedByRank
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.data.repository.appCryptoRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** The daily summary of the pinned coins: whether it is on, when it comes and the last day it came. */
interface DailySummaryStore {
    fun isEnabled(): Boolean
    fun setEnabled(enabled: Boolean)

    /** Time of the day on the phone's clock, in minutes from midnight. */
    fun getMinuteOfDay(): Int
    fun setMinuteOfDay(minute: Int)

    fun lastDay(): LocalDate?
    fun rememberDay(day: LocalDate)
}

/** SharedPreferences-backed [DailySummaryStore]. Off by default. */
class DailySummaryPreferences(private val prefs: SharedPreferences) : DailySummaryStore {
    constructor(context: Context) :
        this(context.getSharedPreferences(AppConfig.Storage.PREF_NAME_DAILY_SUMMARY, Context.MODE_PRIVATE))

    override fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    override fun setEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()

    override fun getMinuteOfDay(): Int =
        prefs.getInt(KEY_MINUTE, AppConfig.DailySummary.DEFAULT_MINUTE_OF_DAY).coerceIn(0, LAST_MINUTE)

    override fun setMinuteOfDay(minute: Int) = prefs.edit().putInt(KEY_MINUTE, minute.coerceIn(0, LAST_MINUTE)).apply()

    override fun lastDay(): LocalDate? = prefs.getLong(KEY_LAST_DAY, NEVER).takeIf { it != NEVER }?.let(LocalDate::ofEpochDay)

    override fun rememberDay(day: LocalDate) = prefs.edit().putLong(KEY_LAST_DAY, day.toEpochDay()).apply()

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_MINUTE = "minute_of_day"
        const val KEY_LAST_DAY = "last_day"
        const val NEVER = -1L
        const val LAST_MINUTE = 24 * 60 - 1
    }
}

/** Shows the summary. */
interface DailySummaryNotifier {
    /** False while Android would not show it. */
    fun canNotify(): Boolean

    /** @param coins By rank, never empty. */
    fun notifySummary(coins: List<CryptoCoin>)
}

/**
 * When the next summary comes: today at the chosen time if that is still ahead and today's has not come, otherwise
 * tomorrow. Asked again after each one, so it follows a change of clock or time zone.
 */
internal fun nextSummaryAt(now: ZonedDateTime, minuteOfDay: Int, lastDay: LocalDate?): ZonedDateTime {
    val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
    val today = now.toLocalDate()
    val todayAt = today.atTime(time).atZone(now.zone)
    return if (todayAt.isAfter(now) && lastDay != today) todayAt else today.plusDays(1).atTime(time).atZone(now.zone)
}

/**
 * Sends the summary of today, once. A phone that was off at the chosen time gets it late, but not past midnight: the
 * next one is then already on its way. Without pins, or while notifications are blocked, it makes no network call.
 *
 * @return false when the prices could not be fetched and it should be retried.
 */
internal suspend fun sendDailySummary(
    store: DailySummaryStore,
    pinnedStore: PinnedCoinsStore,
    repository: ICryptoRepository,
    notifier: DailySummaryNotifier,
    now: ZonedDateTime
): Boolean {
    val today = now.toLocalDate()
    val isDue = now.hour * 60 + now.minute >= store.getMinuteOfDay() && store.lastDay() != today
    val pinned = pinnedStore.getSelectedCoinIds()
    if (!store.isEnabled() || !isDue || pinned.isEmpty() || !notifier.canNotify()) return true

    val coins = repository.fetchCoins(pinned).getOrElse { return false }
    if (coins.isEmpty()) return false
    store.rememberDay(today)
    notifier.notifySummary(coins.sortedByRank())
    return true
}

class DailySummaryWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val sent = sendDailySummary(
            DailySummaryPreferences(applicationContext),
            NotificationPreferences(applicationContext),
            appCryptoRepository(applicationContext),
            AndroidDailySummaryNotifier(applicationContext),
            ZonedDateTime.now()
        )
        if (!sent && runAttemptCount < AppConfig.Timing.MAX_SYNC_RETRIES) return Result.retry()
        updateDailySummarySchedule(applicationContext)
        return Result.success()
    }
}

/** Schedules the next summary, or cancels it. Call it after the switch or the time changed, and after each one. */
fun updateDailySummarySchedule(context: Context) {
    val workManager = WorkManager.getInstance(context.applicationContext)
    val store = DailySummaryPreferences(context)
    if (!store.isEnabled()) {
        workManager.cancelUniqueWork(AppConfig.DailySummary.WORK_NAME)
        return
    }
    val next = nextSummaryAt(ZonedDateTime.now(), store.getMinuteOfDay(), store.lastDay())
    // Each run sets the time of the next; a plain daily period would drift with every delay.
    val request = PeriodicWorkRequestBuilder<DailySummaryWorker>(1, TimeUnit.DAYS)
        .setNextScheduleTimeOverride(next.toInstant().toEpochMilli())
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    workManager.enqueueUniquePeriodicWork(AppConfig.DailySummary.WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
}
