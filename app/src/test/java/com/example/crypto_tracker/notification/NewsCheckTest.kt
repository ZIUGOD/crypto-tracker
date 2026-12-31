package com.example.crypto_tracker.notification

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedNews
import com.example.crypto_tracker.data.model.NewsArticle
import com.example.crypto_tracker.data.model.NewsTopic
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.preferences.NewsNotificationPreferences
import com.example.crypto_tracker.data.preferences.activeTopics
import com.example.crypto_tracker.data.repository.INewsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class NewsCheckTest {

    /** Serves [feeds] and saves each answer, like the real repository. A topic without a feed fails. */
    private class FakeRepository : INewsRepository {
        override fun edition() = AppConfig.News.editionFor(AppLanguage.ENGLISH)
        val feeds = mutableMapOf<String, List<NewsArticle>>()
        val saved = mutableMapOf<String, CachedNews>()
        var requests = 0
        override fun saved(topicId: String) = saved[topicId]
        override fun isFresh(news: CachedNews) = true
        override suspend fun fetch(topicId: String): Result<CachedNews> {
            requests++
            val articles = feeds[topicId] ?: return Result.failure(IOException("offline"))
            return Result.success(CachedNews(articles, 0L).also { saved[topicId] = it })
        }
    }

    private class FakeNotifier(var allowed: Boolean = true) : NewsNotifier {
        val sent = mutableListOf<List<String>>()
        override fun canNotify() = allowed
        override fun notifyNew(headlines: List<NewsHeadline>) { sent += headlines.map { it.article.title } }
    }

    /** More than the app has today, which is a single one. */
    private val topics = listOf(NewsTopic("bitcoin", "Bitcoin"), NewsTopic("ethereum", "Ethereum"), NewsTopic("solana", "Solana"))
    private val prefs = FakeSharedPreferences()
    private val store = NewsNotificationPreferences(prefs)
    private val repository = FakeRepository()
    private val notifier = FakeNotifier()

    /** Headline "n", published at time n. */
    private fun article(n: Int, published: Long? = n.toLong()) = NewsArticle("$n", "", "https://news/$n", "Source", published)

    /** The publisher puts the topic in the link, as its real feeds do. */
    private fun List<NewsArticle>.linkedFrom(topic: String) = map { it.copy(url = "${it.url}?utm_medium=rss_tag_$topic") }

    private fun feed(vararg numbers: Int) = numbers.sortedDescending().map { article(it) }

    private suspend fun check() = checkNews(store, repository, notifier, topics)

    @Test
    fun offByDefault_soNothingIsFetched() = runTest {
        assertFalse(store.isEnabled())
        assertTrue(store.activeTopics(topics).isEmpty())

        assertTrue(check())

        assertEquals(0, repository.requests)
    }

    @Test
    fun switchedOn_followsTheDefaultTopicUntilTheUserPicks() {
        store.setEnabled(true)
        assertEquals(listOf(AppConfig.News.DEFAULT_TOPIC_ID), store.activeTopics(topics).map { it.id })

        store.setTopicIds(setOf("solana", "a topic that no longer exists"))
        assertEquals(listOf("solana"), store.activeTopics(topics).map { it.id })

        store.setTopicIds(emptySet())
        assertTrue("no topics, nothing to schedule", store.activeTopics(topics).isEmpty())
    }

    @Test
    fun theOnlyTopicIsFollowedByWhoeverHadPickedOthers() {
        store.setEnabled(true)
        store.setTopicIds(setOf("solana"))

        assertEquals(listOf("bitcoin"), store.activeTopics().map { it.id })
    }

    @Test
    fun theFirstCheckOnlyLearnsWhatAlreadyExisted() = runTest {
        store.setEnabled(true)
        repository.feeds["bitcoin"] = feed(1, 2, 3)

        assertTrue(check())

        assertTrue(notifier.sent.isEmpty())
    }

    @Test
    fun aHeadlineIsNotifiedOnce() = runTest {
        store.setEnabled(true)
        repository.feeds["bitcoin"] = feed(1, 2, 3)
        check()

        repository.feeds["bitcoin"] = feed(2, 3, 4)
        check()
        check()
        check()

        assertEquals(listOf(listOf("4")), notifier.sent)
    }

    @Test
    fun severalNewHeadlinesComeTogether_newestFirst() = runTest {
        store.setEnabled(true)
        repository.feeds["bitcoin"] = feed(1, 2)
        check()

        repository.feeds["bitcoin"] = feed(2, 3, 4)
        check()

        assertEquals(listOf(listOf("4", "3")), notifier.sent)
    }

    @Test
    fun anArticleOfTwoTopicsIsNotifiedOnce_evenInDifferentChecks() = runTest {
        store.setEnabled(true)
        store.setTopicIds(setOf("bitcoin", "ethereum", "solana"))
        listOf("bitcoin", "ethereum", "solana").forEach { repository.feeds[it] = feed(1).linkedFrom(it) }
        check()

        repository.feeds["bitcoin"] = feed(1, 2).linkedFrom("bitcoin")
        repository.feeds["ethereum"] = feed(1, 2).linkedFrom("ethereum")
        check()
        repository.feeds["solana"] = feed(1, 2).linkedFrom("solana")
        check()

        assertEquals(listOf(listOf("2")), notifier.sent)
    }

    @Test
    fun aHeadlineTakenDownAndBackIsNotNewAgain() = runTest {
        store.setEnabled(true)
        repository.feeds["bitcoin"] = feed(2, 3)
        check()
        repository.feeds["bitcoin"] = feed(2, 3, 4)
        check()

        repository.feeds["bitcoin"] = feed(1, 2, 3) // 4 is gone and the older 1 is back on the list
        check()
        repository.feeds["bitcoin"] = feed(2, 3, 4)
        check()

        assertEquals(listOf(listOf("4")), notifier.sent)
    }

    @Test
    fun headlinesAlreadyOpenedInTheNewsTabAreNotAnnounced() = runTest {
        store.setEnabled(true)
        repository.saved["bitcoin"] = CachedNews(feed(1, 2, 3), 0L)
        repository.feeds["bitcoin"] = feed(1, 2, 3)

        check()

        assertTrue(notifier.sent.isEmpty())
    }

    @Test
    fun withoutADateANewLinkStillCounts() {
        val new = newArticles(listOf(article(1)), listOf(article(2, published = null), article(1)))

        assertEquals(listOf("2"), new.map { it.title })
    }

    @Test
    fun blockedNotifications_makeNoRequestAndLoseNothing() = runTest {
        store.setEnabled(true)
        repository.feeds["bitcoin"] = feed(1)
        check()
        repository.feeds["bitcoin"] = feed(1, 2)
        notifier.allowed = false
        val before = repository.requests

        assertTrue(check())
        assertEquals(before, repository.requests)

        notifier.allowed = true
        check()
        assertEquals(listOf(listOf("2")), notifier.sent)
    }

    @Test
    fun retriesOnlyWhenNoTopicAnswered() = runTest {
        store.setEnabled(true)
        store.setTopicIds(setOf("bitcoin", "ethereum"))
        assertFalse(check())

        repository.feeds["ethereum"] = feed(1)
        assertTrue(check())
    }

    @Test
    fun theMemoryOfSentHeadlinesIsBounded() {
        repeat(AppConfig.News.NOTIFIED_MEMORY + 10) { store.rememberNotified(listOf("https://news/$it")) }

        val keys = store.notifiedKeys()
        assertEquals(AppConfig.News.NOTIFIED_MEMORY, keys.size)
        assertEquals("https://news/${AppConfig.News.NOTIFIED_MEMORY + 9}", keys.first())
    }

    @Test
    fun theThreeKindsOfNotificationShareNothing() {
        fun assertDistinct(vararg values: Any) = assertEquals(values.size, values.toSet().size)
        assertDistinct(AppConfig.Notifications.CHANNEL_ID, AppConfig.Alerts.CHANNEL_ID, AppConfig.News.CHANNEL_ID)
        assertDistinct(
            AppConfig.Notifications.SUMMARY_NOTIFICATION_ID, AppConfig.Alerts.NOTIFICATION_ID, AppConfig.News.NOTIFICATION_ID,
            AppConfig.News.GROUP_SUMMARY_ID
        )
        assertDistinct(
            AppConfig.Timing.PERIODIC_SYNC_WORK_NAME, AppConfig.Timing.REFRESH_WORK_NAME,
            AppConfig.Alerts.CHECK_WORK_NAME, AppConfig.News.CHECK_WORK_NAME
        )
    }
}
