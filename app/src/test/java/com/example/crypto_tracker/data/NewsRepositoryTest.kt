package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedNews
import com.example.crypto_tracker.data.cache.NewsCache
import com.example.crypto_tracker.data.cache.NewsCacheJson
import com.example.crypto_tracker.data.model.NewsArticle
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.data.repository.HttpGet
import com.example.crypto_tracker.data.repository.NewsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class NewsRepositoryTest {

    private val hour = TimeUnit.HOURS.toMillis(1)
    private val interval = TimeUnit.HOURS.toMillis(AppConfig.News.REFRESH_INTERVAL_HOURS)

    private class MemoryCache : NewsCache {
        val saved = mutableMapOf<String, CachedNews>()
        override fun load(topicId: String) = saved[topicId]
        override fun save(topicId: String, articles: List<NewsArticle>, savedAtMillis: Long) {
            saved[topicId] = CachedNews(articles, savedAtMillis)
        }
    }

    private val rss = """<rss><channel><item><title>Hello</title><link>https://e.com/1</link>
        <pubDate>Wed, 09 Dec 2026 11:05:16 +0000</pubDate></item></channel></rss>"""

    private var now = 10 * interval
    private var language = AppLanguage.ENGLISH
    private val cache = MemoryCache()
    private val requested = mutableListOf<String>()
    private var answer: () -> String = { rss }

    private fun repository() = NewsRepository(
        cache = cache,
        language = { language },
        http = HttpGet { url -> requested += url; answer() },
        now = { now },
        dispatcher = Dispatchers.Unconfined
    )

    private fun article() = NewsArticle("t", "s", "https://e.com/1", "S", null)

    @Test
    fun aFetchIsParsedSavedAndReturned() = runTest {
        val news = repository().fetch("bitcoin").getOrThrow()

        assertEquals("Hello", news.articles.single().title)
        assertEquals(now, news.savedAtMillis)
        assertEquals(news, cache.saved["bitcoin"])
        assertEquals(listOf("https://cointelegraph.com/rss/tag/bitcoin"), requested)
    }

    @Test
    fun eachTopicHasItsOwnFeedAndItsOwnSavedCopy() = runTest {
        val repo = repository()

        repo.fetch("bitcoin")
        repo.fetch("solana")

        assertEquals(setOf("bitcoin", "solana"), cache.saved.keys)
        assertTrue(requested.last().endsWith("/solana"))
        assertNull(repo.saved("ethereum"))
    }

    @Test
    fun eachLanguageHasItsOwnFeedAndSavedCopy_andEnglishKeepsTheKeyOfOlderVersions() = runTest {
        val repo = repository()

        repo.fetch("bitcoin")
        language = AppLanguage.PORTUGUESE_BRAZIL
        assertNull(repo.saved("bitcoin"))
        repo.fetch("bitcoin")
        language = AppLanguage.SPANISH
        repo.fetch("bitcoin")

        assertEquals(
            listOf(
                "https://cointelegraph.com/rss/tag/bitcoin",
                "https://cointelegraph.com.br/rss/tag/bitcoin",
                "https://cointelegraph.es/rss/tag/bitcoin"
            ),
            requested
        )
        assertEquals(setOf("bitcoin", "pt-BR_bitcoin", "es_bitcoin"), cache.saved.keys)
    }

    @Test
    fun aLanguageChangedDuringTheRequestDoesNotMixTheSavedCopies() = runTest {
        answer = { language = AppLanguage.SPANISH; rss }

        repository().fetch("bitcoin")

        assertEquals(setOf("bitcoin"), cache.saved.keys)
    }

    @Test
    fun aFailureKeepsWhatWasSaved() = runTest {
        val repo = repository()
        repo.fetch("bitcoin")
        val before = cache.saved["bitcoin"]
        answer = { throw IOException("offline") }
        now += 20 * hour

        assertTrue(repo.fetch("bitcoin").isFailure)
        assertEquals(before, cache.saved["bitcoin"])
    }

    @Test
    fun anEmptyOrBrokenFeedIsAFailureAndSavesNothing() = runTest {
        val repo = repository()
        listOf("<rss><channel></channel></rss>", "<html>blocked</html>", "").forEach { body ->
            answer = { body }
            assertTrue("'$body'", repo.fetch("bitcoin").isFailure)
        }
        assertTrue(cache.saved.isEmpty())
    }

    @Test
    fun savedNewsAreFreshOnlyUntilTheRefreshInterval() {
        val repo = repository()

        assertTrue(repo.isFresh(CachedNews(listOf(article()), now)))
        assertTrue(repo.isFresh(CachedNews(listOf(article()), now - interval + 1)))
        assertFalse(repo.isFresh(CachedNews(listOf(article()), now - interval)))
        assertFalse(repo.isFresh(CachedNews(listOf(article()), now - 3 * interval)))
    }

    @Test
    fun aSavedTimeInTheFutureCannotBeTrusted() {
        assertFalse(repository().isFresh(CachedNews(listOf(article()), now + hour)))
    }

    @Test
    fun theCacheRoundTripKeepsEveryField() {
        val full = NewsArticle("Title “quoted”", "Line one\n\nLine two", "https://e.com/a?x=1&y=2", "Src", 1_796_814_316_000L, "https://i.example/a.jpg")
        val bare = NewsArticle("Bare", "", "https://e.com/b", "Src", null, null)

        assertEquals(listOf(full, bare), NewsCacheJson.decode(NewsCacheJson.encode(listOf(full, bare))))
    }

    @Test
    fun aDamagedCacheEntryIsSkippedNotFatal() {
        val json = """[{"title":"ok","url":"https://e.com/1"},{"title":"","url":"https://e.com/2"},{"url":"https://e.com/3"},"junk",null]"""

        assertEquals(listOf("ok"), NewsCacheJson.decode(json).map { it.title })
    }
}
