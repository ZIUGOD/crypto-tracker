package com.example.crypto_tracker.ui.news

import androidx.lifecycle.viewModelScope
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedNews
import com.example.crypto_tracker.data.model.NewsArticle
import com.example.crypto_tracker.data.model.NewsTopic
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.data.repository.INewsRepository
import com.example.crypto_tracker.ui.home.HomeError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.UnknownHostException

class NewsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private fun article(n: Int) = NewsArticle("title $n", "summary $n", "https://e.com/$n", "S", null)
    private fun news(vararg n: Int, savedAt: Long = 1L) = CachedNews(n.map(::article), savedAt)

    private class FakeRepository : INewsRepository {
        var language = AppLanguage.ENGLISH
        override fun edition() = AppConfig.News.editionFor(language)

        val saved = mutableMapOf<String, CachedNews>()
        val fresh = mutableSetOf<String>()
        val fetched = mutableListOf<String>()
        var result: (String) -> Result<CachedNews> = { Result.failure(UnknownHostException()) }
        var gate: CompletableDeferred<Unit>? = null

        override fun saved(topicId: String) = saved[topicId]
        override fun isFresh(news: CachedNews) = saved.entries.any { it.value === news && it.key in fresh }
        override suspend fun fetch(topicId: String): Result<CachedNews> {
            fetched += topicId
            gate?.await()
            return result(topicId).onSuccess { saved[topicId] = it; fresh += topicId }
        }
    }

    private val repo = FakeRepository()

    /** More than the app has today, which is a single one. */
    private val topics = listOf(
        NewsTopic("bitcoin", "Bitcoin"), NewsTopic("ethereum", "Ethereum"),
        NewsTopic("xrp", "XRP", coinId = "ripple"), NewsTopic("dogecoin", "Dogecoin")
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = NewsViewModel(repo, topics)

    private fun NewsViewModel.settle(): NewsViewModel {
        dispatcher.scheduler.runCurrent()
        return this
    }

    private fun NewsViewModel.articles() = (uiState.value.content as NewsContent.Articles)

    @Test
    fun startsOnBitcoinAndListsEveryTopicWithBitcoinFirst() {
        val vm = viewModel()

        assertEquals("bitcoin", vm.uiState.value.selectedTopicId)
        assertEquals("bitcoin", vm.uiState.value.topics.first().id)
        assertEquals(topics, vm.uiState.value.topics)
        vm.viewModelScope.cancel()
    }

    @Test
    fun eachTopicGetsTheLogoOfItsCoin_andATopicWithoutOneGetsNone() {
        val logos = mapOf("bitcoin" to "https://i.example/btc.png", "ripple" to "https://i.example/xrp.png")

        val vm = NewsViewModel(repo, topics, coinLogos = logos)

        // "xrp" is the news tag, "ripple" the coin id in the market list.
        assertEquals(mapOf("bitcoin" to "https://i.example/btc.png", "xrp" to "https://i.example/xrp.png"), vm.uiState.value.topicLogos)
        assertNull(vm.uiState.value.topicLogos["dogecoin"])
        vm.viewModelScope.cancel()
    }

    @Test
    fun withNothingSavedItLoadsThenShowsTheArticles() {
        repo.result = { Result.success(news(1, 2)) }
        val vm = viewModel()
        assertEquals(NewsContent.Loading, vm.uiState.value.content)
        assertTrue(vm.uiState.value.isRefreshing)

        vm.settle()

        assertEquals(listOf(article(1), article(2)), vm.articles().articles)
        assertEquals(false, vm.articles().isStale)
        assertEquals(false, vm.uiState.value.isRefreshing)
        vm.viewModelScope.cancel()
    }

    @Test
    fun anotherLanguageReplacesTheHeadlinesOnTheNextVisit() {
        repo.result = { Result.success(news(1)) }
        val vm = viewModel().settle()
        vm.toggleExpanded("https://e.com/1")

        repo.language = AppLanguage.PORTUGUESE_BRAZIL
        repo.saved.clear()
        repo.result = { Result.success(news(2)) }
        vm.onScreenShown()
        assertEquals(NewsContent.Loading, vm.uiState.value.content)
        assertNull(vm.uiState.value.expandedUrl)

        vm.settle()
        assertEquals(listOf(article(2)), vm.articles().articles)
        vm.viewModelScope.cancel()
    }

    @Test
    fun anAnswerInThePreviousLanguageIsNotShown() {
        val oldAnswer = CompletableDeferred<Unit>()
        repo.gate = oldAnswer
        repo.result = { Result.success(news(1)) }
        val vm = viewModel().settle()

        repo.language = AppLanguage.PORTUGUESE_BRAZIL
        repo.gate = CompletableDeferred()
        vm.onScreenShown()
        vm.settle()
        oldAnswer.complete(Unit)
        vm.settle()

        assertEquals(NewsContent.Loading, vm.uiState.value.content)
        assertTrue(vm.uiState.value.isRefreshing)
        assertEquals(listOf("bitcoin", "bitcoin"), repo.fetched)
        vm.viewModelScope.cancel()
    }

    @Test
    fun freshSavedNewsShowAtOnceAndNothingIsFetched() {
        repo.saved["bitcoin"] = news(1); repo.fresh += "bitcoin"

        val vm = viewModel().settle()

        assertEquals(listOf(article(1)), vm.articles().articles)
        assertTrue(repo.fetched.isEmpty())
        vm.viewModelScope.cancel()
    }

    @Test
    fun oldSavedNewsShowAtOnceMarkedAsSavedWhileTheyAreRefreshed() {
        repo.saved["bitcoin"] = news(1)
        repo.result = { Result.success(news(2)) }
        val vm = viewModel()

        assertEquals(listOf(article(1)), vm.articles().articles)
        assertTrue(vm.articles().isStale)

        vm.settle()

        assertEquals(listOf(article(2)), vm.articles().articles)
        assertEquals(false, vm.articles().isStale)
        vm.viewModelScope.cancel()
    }

    @Test
    fun whenTheRefreshFailsTheSavedNewsStayAndStayMarked() {
        repo.saved["bitcoin"] = news(1)

        val vm = viewModel().settle()

        assertEquals(listOf(article(1)), vm.articles().articles)
        assertTrue(vm.articles().isStale)
        vm.viewModelScope.cancel()
    }

    @Test
    fun withNothingSavedAFailureShowsTheErrorAndRetryRecovers() {
        val vm = viewModel().settle()
        assertEquals(NewsContent.Error(HomeError.NO_CONNECTION), vm.uiState.value.content)

        repo.result = { Result.success(news(7)) }
        vm.retry()
        assertEquals(NewsContent.Loading, vm.uiState.value.content)
        vm.settle()

        assertEquals(listOf(article(7)), vm.articles().articles)
        vm.viewModelScope.cancel()
    }

    @Test
    fun otherTopicsAreFetchedOnlyWhenChosen() {
        repo.result = { Result.success(news(1)) }
        val vm = viewModel().settle()
        assertEquals(listOf("bitcoin"), repo.fetched)

        vm.selectTopic("ethereum")
        vm.settle()

        assertEquals(listOf("bitcoin", "ethereum"), repo.fetched)
        assertEquals("ethereum", vm.uiState.value.selectedTopicId)
        vm.viewModelScope.cancel()
    }

    @Test
    fun goingBackToATopicReusesItsFreshNewsWithoutAnotherRequest() {
        repo.result = { Result.success(news(1)) }
        val vm = viewModel().settle()
        vm.selectTopic("ethereum").also { vm.settle() }

        vm.selectTopic("bitcoin")
        vm.settle()

        assertEquals(listOf("bitcoin", "ethereum"), repo.fetched)
        vm.viewModelScope.cancel()
    }

    @Test
    fun anUnknownTopicIsIgnored() {
        val vm = viewModel().settle()

        vm.selectTopic("not-a-topic")

        assertEquals("bitcoin", vm.uiState.value.selectedTopicId)
        vm.viewModelScope.cancel()
    }

    @Test
    fun oneArticleIsOpenAtATime_andOnlyTheSameOneClosesIt() {
        repo.result = { Result.success(news(1, 2)) }
        val vm = viewModel().settle()

        vm.toggleExpanded("https://e.com/1")
        assertEquals("https://e.com/1", vm.uiState.value.expandedUrl)
        vm.toggleExpanded("https://e.com/2")
        assertEquals("https://e.com/2", vm.uiState.value.expandedUrl)
        vm.toggleExpanded("https://e.com/2")
        assertNull(vm.uiState.value.expandedUrl)
        vm.viewModelScope.cancel()
    }

    @Test
    fun changingTopicClosesTheOpenArticle() {
        repo.result = { Result.success(news(1)) }
        val vm = viewModel().settle()
        vm.toggleExpanded("https://e.com/1")

        vm.selectTopic("xrp")

        assertNull(vm.uiState.value.expandedUrl)
        vm.viewModelScope.cancel()
    }

    @Test
    fun comingBackToTheTabNeverRefreshesFreshNewsNorStacksRequests() {
        repo.saved["bitcoin"] = news(1); repo.fresh += "bitcoin"
        val vm = viewModel().settle()

        repeat(5) { vm.onScreenShown() }
        vm.settle()

        assertTrue(repo.fetched.isEmpty())
        vm.viewModelScope.cancel()
    }

    @Test
    fun whileARequestIsRunningAnotherIsNotStarted() {
        repo.gate = CompletableDeferred()
        repo.result = { Result.success(news(1)) }
        val vm = viewModel().settle()

        vm.onScreenShown()
        vm.retry()
        vm.settle()
        assertEquals(1, repo.fetched.size)

        repo.gate!!.complete(Unit)
        vm.settle()
        vm.viewModelScope.cancel()
    }

    @Test
    fun aRefreshThatDropsTheOpenArticleClosesItInsteadOfLeavingAGhost() {
        repo.saved["bitcoin"] = news(1, 2)
        repo.gate = CompletableDeferred()
        repo.result = { Result.success(news(3)) }
        val vm = viewModel().settle()
        vm.toggleExpanded("https://e.com/1")

        repo.gate!!.complete(Unit)
        vm.settle()

        assertNull(vm.uiState.value.expandedUrl)
        vm.viewModelScope.cancel()
    }

    @Test
    fun aRefreshThatKeepsTheOpenArticleLeavesItOpen() {
        repo.saved["bitcoin"] = news(1, 2)
        repo.gate = CompletableDeferred()
        repo.result = { Result.success(news(2, 1, 3)) }
        val vm = viewModel().settle()
        vm.toggleExpanded("https://e.com/1")

        repo.gate!!.complete(Unit)
        vm.settle()

        assertEquals("https://e.com/1", vm.uiState.value.expandedUrl)
        vm.viewModelScope.cancel()
    }
}

class NewsConfigTest {

    @Test
    fun theDefaultTopicIsBitcoinAndIsListedFirst() {
        assertEquals("bitcoin", AppConfig.News.DEFAULT_TOPIC_ID)
        assertEquals(AppConfig.News.DEFAULT_TOPIC_ID, AppConfig.News.TOPICS.first().id)
    }

    @Test
    fun topicIdsAreUniqueAndSafeInAFeedUrl() {
        val ids = AppConfig.News.TOPICS.map { it.id }

        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { Regex("[a-z0-9-]+").matches(it) })
        assertTrue(AppConfig.News.TOPICS.all { it.name.isNotBlank() })
    }

    @Test
    fun everyTopicNamesItsCoinInTheMarketList() {
        // The logos come from the market list, whose ids are CoinGecko's.
        assertTrue(AppConfig.News.TOPICS.all { it.coinId.isNotBlank() })
    }

    @Test
    fun everyLanguageHasNewsAndEditionsAreNotMixed() {
        val editions = AppConfig.News.EDITIONS.values
        assertEquals(editions.size, editions.map { it.id }.toSet().size)
        assertEquals(editions.size, editions.map { it.listUrl }.toSet().size)
        AppLanguage.entries.map(AppConfig.News::editionFor).forEach {
            assertTrue(it.listUrl.startsWith("https://"))
            assertTrue(it.sourceName.isNotBlank())
        }
    }

    @Test
    fun theLimitsAreSensible() {
        assertTrue(AppConfig.News.ARTICLES_PER_TOPIC in 1..10)
        assertTrue(AppConfig.News.REFRESH_INTERVAL_HOURS >= 1)
        assertTrue(AppConfig.News.SUMMARY_MAX_CHARS >= 100)
    }
}
