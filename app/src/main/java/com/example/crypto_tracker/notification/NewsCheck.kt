package com.example.crypto_tracker.notification

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.NewsCachePreferences
import com.example.crypto_tracker.data.model.NewsArticle
import com.example.crypto_tracker.data.model.NewsTopic
import com.example.crypto_tracker.data.preferences.LanguagePreferences
import com.example.crypto_tracker.data.repository.INewsRepository
import com.example.crypto_tracker.data.repository.NewsRepository
import java.util.concurrent.TimeUnit

data class NewsHeadline(val article: NewsArticle, val topic: NewsTopic)

/** Tells the user about new headlines. */
interface NewsNotifier {
    /** False while Android would not show them. */
    fun canNotify(): Boolean

    /** @param headlines Newest first, never empty. */
    fun notifyNew(headlines: List<NewsHeadline>)
}

/** Keeps the background check scheduled only while a topic is followed. Call it after every change. */
fun interface NewsSync {
    fun update()

    companion object {
        /** Does nothing; the default for tests and previews. */
        val None = NewsSync { }
    }
}

/**
 * What tells two headlines apart: the link without its parameters. The publisher adds the feed's topic to them, so
 * one article has a different link in each topic.
 */
internal val NewsArticle.key: String get() = url.substringBefore('?').substringBefore('#')

/**
 * Headlines of [current] that were not in [previous], the last ones the app had saved. Older ones that only now
 * reached the short list, because a newer one was taken down, are not news.
 */
internal fun newArticles(previous: List<NewsArticle>, current: List<NewsArticle>): List<NewsArticle> {
    val known = previous.mapTo(HashSet()) { it.key }
    val newestKnown = previous.mapNotNull { it.publishedAtMillis }.maxOrNull()
    return current.filter { article ->
        val published = article.publishedAtMillis
        article.key !in known && (published == null || newestKnown == null || published > newestKnown)
    }
}

/**
 * One check of every followed topic. With none, or while notifications are blocked, it makes no network call.
 * The first check of a topic, or of a language, never notifies: it only learns which headlines already existed. The News tab saves
 * to the same place, so what was read there is not announced later.
 *
 * @return false when no topic could be fetched and it should be retried.
 */
internal suspend fun checkNews(
    store: NewsNotificationStore,
    repository: INewsRepository,
    notifier: NewsNotifier,
    allTopics: List<NewsTopic> = AppConfig.News.TOPICS
): Boolean {
    val topics = store.activeTopics(allTopics)
    if (topics.isEmpty() || !notifier.canNotify()) return true

    var answered = false
    val found = LinkedHashMap<String, NewsHeadline>()
    for (topic in topics) {
        val previous = repository.saved(topic.id)
        val current = repository.fetch(topic.id).getOrNull() ?: continue
        answered = true
        if (previous == null) continue
        newArticles(previous.articles, current.articles).forEach { found.putIfAbsent(it.key, NewsHeadline(it, topic)) }
    }

    found.keys.removeAll(store.notifiedKeys().toSet())
    if (found.isNotEmpty()) {
        store.rememberNotified(found.keys.toList())
        notifier.notifyNew(found.values.sortedByDescending { it.article.publishedAtMillis ?: Long.MIN_VALUE })
    }
    return answered
}

/** Runs [checkNews] in the background. Separate from the price and alert jobs in name, schedule, channel and id. */
class NewsWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val done = checkNews(
            NewsNotificationPreferences(applicationContext),
            NewsRepository(NewsCachePreferences(applicationContext), LanguagePreferences(applicationContext)::getLanguage),
            AndroidNewsNotifier(applicationContext)
        )
        return if (done) Result.success() else retryOrWaitForNextRun()
    }
}

class WorkManagerNewsSync(
    private val context: Context,
    private val store: NewsNotificationStore = NewsNotificationPreferences(context)
) : NewsSync {
    override fun update() {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (store.activeTopics().isEmpty()) {
            workManager.cancelUniqueWork(AppConfig.News.CHECK_WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<NewsWorker>(AppConfig.News.NOTIFY_INTERVAL_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // UPDATE keeps the running schedule, so following another topic does not postpone the next check.
        workManager.enqueueUniquePeriodicWork(
            AppConfig.News.CHECK_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
