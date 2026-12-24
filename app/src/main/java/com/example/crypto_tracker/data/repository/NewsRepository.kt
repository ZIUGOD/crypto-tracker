package com.example.crypto_tracker.data.repository

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedNews
import com.example.crypto_tracker.data.cache.NewsCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Where the News tab gets its headlines. */
interface INewsRepository {
    /** What is saved for [topicId], however old; null when nothing was ever fetched. */
    fun saved(topicId: String): CachedNews?

    /** Whether [news] is young enough to show without asking the publisher again. */
    fun isFresh(news: CachedNews): Boolean

    /** Fetches [topicId] from the publisher and saves it; on failure the saved copy is left untouched. */
    suspend fun fetch(topicId: String): Result<CachedNews>
}

/** RSS feed of the publisher in [AppConfig.News], with the answer kept in a [NewsCache]. */
class NewsRepository(
    private val cache: NewsCache,
    private val http: HttpGet = RetryingGet(UrlConnectionGet),
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : INewsRepository {

    override fun saved(topicId: String): CachedNews? = cache.load(topicId)

    override fun isFresh(news: CachedNews): Boolean {
        val age = now() - news.savedAtMillis
        // A saved time in the future (clock changed) cannot be trusted, so it counts as old.
        return age in 0 until TimeUnit.HOURS.toMillis(AppConfig.News.REFRESH_INTERVAL_HOURS)
    }

    override suspend fun fetch(topicId: String): Result<CachedNews> = withContext(dispatcher) {
        try {
            val xml = http.get(AppConfig.News.FEED_URL_TEMPLATE.format(topicId))
            val articles = NewsParser.parse(xml, AppConfig.News.SOURCE_NAME)
            // An empty answer is a failure: showing "no news" would hide a feed that changed or broke.
            check(articles.isNotEmpty()) { "The feed for $topicId has no usable articles" }
            val savedAt = now()
            cache.save(topicId, articles, savedAt)
            Result.success(CachedNews(articles, savedAt))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
