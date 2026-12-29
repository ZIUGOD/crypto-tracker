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

    private val page = """<ul><li><span class="post-meta">Dec 11, 2026</span><h3><a class="post-link" href="/1">Hello</a></h3>Lead</li></ul>"""

    private var now = 10 * interval
    private var language = AppLanguage.ENGLISH
    private val cache = MemoryCache()
    private val requested = mutableListOf<String>()
    private var answer: () -> String = { page }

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
        assertEquals(news, cache.saved["optech-en_bitcoin"])
        assertEquals(listOf("https://bitcoinops.org/en/newsletters/"), requested)
    }

    @Test
    fun eachTopicHasItsOwnSavedCopy() = runTest {
        val repo = repository()

        repo.fetch("bitcoin")
        repo.fetch("solana")

        assertEquals(setOf("optech-en_bitcoin", "optech-en_solana"), cache.saved.keys)
        assertNull(repo.saved("ethereum"))
    }

    @Test
    fun portugueseHasItsOwnPageAndSavedCopy_andSpanishReadsTheEnglishOne() = runTest {
        val repo = repository()

        repo.fetch("bitcoin")
        language = AppLanguage.PORTUGUESE_BRAZIL
        assertNull(repo.saved("bitcoin"))
        repo.fetch("bitcoin")
        language = AppLanguage.SPANISH
        repo.fetch("bitcoin")

        assertEquals(
            listOf(
                "https://bitcoinops.org/en/newsletters/",
                "https://bitcoinops.org/pt/newsletters/",
                "https://bitcoinops.org/en/newsletters/"
            ),
            requested
        )
        assertEquals(setOf("optech-en_bitcoin", "optech-pt_bitcoin"), cache.saved.keys)
    }

    @Test
    fun aLanguageChangedDuringTheRequestDoesNotMixTheSavedCopies() = runTest {
        answer = { language = AppLanguage.PORTUGUESE_BRAZIL; page }

        repository().fetch("bitcoin")

        assertEquals(setOf("optech-en_bitcoin"), cache.saved.keys)
    }

    @Test
    fun aFailureKeepsWhatWasSaved() = runTest {
        val repo = repository()
        repo.fetch("bitcoin")
        val before = cache.saved.getValue("optech-en_bitcoin")
        answer = { throw IOException("offline") }
        now += 20 * hour

        assertTrue(repo.fetch("bitcoin").isFailure)
        assertEquals(before, cache.saved["optech-en_bitcoin"])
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
