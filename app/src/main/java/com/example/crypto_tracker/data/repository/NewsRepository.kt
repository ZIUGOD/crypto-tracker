package com.example.crypto_tracker.data.repository

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedNews
import com.example.crypto_tracker.data.cache.NewsCache
import com.example.crypto_tracker.data.model.NewsEdition
import com.example.crypto_tracker.data.preferences.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Where the News tab gets its headlines. */
interface INewsRepository {
    /** The news of the language in use now; it changes when the user picks another language. */
    fun edition(): NewsEdition

    /** What is saved for [topicId], however old; null when nothing was ever fetched. */
    fun saved(topicId: String): CachedNews?

    /** Whether [news] is young enough to show without asking the publisher again. */
    fun isFresh(news: CachedNews): Boolean

    /** Fetches [topicId] from the publisher and saves it; on failure the saved copy is left untouched. */
    suspend fun fetch(topicId: String): Result<CachedNews>
}

/** RSS feeds of [AppConfig.News.EDITIONS], with each answer kept in a [NewsCache]. */
class NewsRepository(
    private val cache: NewsCache,
    private val language: () -> AppLanguage,
    private val http: HttpGet = RetryingGet(UrlConnectionGet),
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : INewsRepository {

    override fun edition(): NewsEdition = AppConfig.News.editionFor(language())

    override fun saved(topicId: String): CachedNews? = cache.load(cacheKey(edition(), topicId))

    /** English keeps the bare topic id it had when it was the only language, so an update loses nothing saved. */
    private fun cacheKey(edition: NewsEdition, topicId: String): String =
        if (edition == AppConfig.News.editionFor(AppLanguage.ENGLISH)) topicId else "${edition.id}_$topicId"

    override fun isFresh(news: CachedNews): Boolean {
        val age = now() - news.savedAtMillis
        // A saved time in the future (clock changed) cannot be trusted, so it counts as old.
        return age in 0 until TimeUnit.HOURS.toMillis(AppConfig.News.REFRESH_INTERVAL_HOURS)
    }

    override suspend fun fetch(topicId: String): Result<CachedNews> = withContext(dispatcher) {
        try {
            // Read once: the language may change while the feed is on its way.
            val edition = edition()
            val articles = NewsParser.parse(http.get(edition.feedUrl(topicId)), edition.sourceName)
            // An empty answer is a failure: showing "no news" would hide a feed that changed or broke.
            check(articles.isNotEmpty()) { "The feed for $topicId has no usable articles" }
            val savedAt = now()
            cache.save(cacheKey(edition, topicId), articles, savedAt)
            Result.success(CachedNews(articles, savedAt))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
