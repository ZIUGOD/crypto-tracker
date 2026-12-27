package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.repository.CryptoRepository
import com.example.crypto_tracker.data.repository.FetchState
import com.example.crypto_tracker.data.repository.HttpGet
import com.example.crypto_tracker.data.repository.HttpStatusException
import com.example.crypto_tracker.data.repository.ProviderGuard
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class CryptoRepositoryTest {

    private val geckoUrl = AppConfig.Network.coinGeckoTopCoinsUrl()
    private val paprikaUrl = AppConfig.Network.coinPaprikaTopCoinsUrl()

    private val geckoJson = """[{"id":"bitcoin","name":"Bitcoin","symbol":"btc","market_cap_rank":1,"current_price":1.0}]"""
    private val paprikaJson = """
        [{"id":"btc-bitcoin","name":"Bitcoin","symbol":"BTC","rank":1,
          "quotes":{"USD":{"price":2.0,"volume_24h":1.0,"market_cap":1.0,"percent_change_24h":0.0}}}]
    """.trimIndent()

    private var now = 0L
    private val state = FetchState { now }

    private val calls = mutableListOf<String>()
    private var gecko: () -> String = { geckoJson }
    private var paprika: () -> String = { paprikaJson }

    /** CoinGecko's answer about chosen coins: Bitcoin, and Pepe, which is not in the ranking above. */
    private var chosen: () -> String = { "[${chosenJson("bitcoin", 1, 1.0)},${chosenJson("pepe", 300, 5.0)}]" }

    private fun chosenJson(id: String, rank: Int, price: Double) =
        """{"id":"$id","name":"$id","symbol":"$id","market_cap_rank":$rank,"current_price":$price,
            "sparkline_in_7d":{"price":[${List(24) { price }.joinToString()}]}}"""

    private fun requestsForChosen() = calls.filter { "&ids=" in it }

    private val http = HttpGet { url ->
        calls += url
        when {
            url == geckoUrl -> gecko()
            "&ids=" in url -> chosen()
            else -> paprika()
        }
    }

    private fun repository() = CryptoRepository(http, state) { _, _ -> }

    private suspend fun CryptoRepository.price() = fetchTopCryptos().getOrThrow().single().currentPrice

    @Test
    fun usesCoinGeckoFirst() = runTest {
        assertEquals(1.0, repository().price(), 0.0)
        assertEquals(listOf(geckoUrl), calls)
    }

    @Test
    fun fallsBackToCoinPaprikaWhenCoinGeckoIsRateLimited() = runTest {
        gecko = { throw HttpStatusException(429, null) }

        assertEquals(2.0, repository().price(), 0.0)
        assertEquals(listOf(geckoUrl, paprikaUrl), calls)
    }

    @Test
    fun aGoodResultIsReusedInsideTheMinimumInterval() = runTest {
        val repo = repository()
        repo.price()
        now = AppConfig.RateLimit.MIN_FETCH_INTERVAL_MS - 1
        repo.price()

        assertEquals(1, calls.size)
    }

    @Test
    fun aNewRequestIsMadeOnceTheIntervalHasPassed() = runTest {
        val repo = repository()
        repo.price()
        now = AppConfig.RateLimit.MIN_FETCH_INTERVAL_MS
        repo.price()

        assertEquals(2, calls.size)
    }

    @Test
    fun aFailingProviderIsLeftAloneDuringItsBackoff() = runTest {
        gecko = { throw HttpStatusException(429, null) }
        val repo = repository()
        repo.price() // gecko fails -> cooling down, paprika answers

        now = AppConfig.RateLimit.MIN_FETCH_INTERVAL_MS + 1 // new fetch allowed, gecko still blocked (30 s)
        repo.price()
        assertEquals(1, calls.count { it == geckoUrl })

        now = AppConfig.RateLimit.BACKOFF_INITIAL_MS + 1 // gecko is tried again
        gecko = { geckoJson }
        assertEquals(1.0, repo.price(), 0.0)
        assertEquals(2, calls.count { it == geckoUrl })
    }

    @Test
    fun retryAfterFromTheServerIsHonouredUpToTheCap() = runTest {
        gecko = { throw HttpStatusException(429, 5 * 60_000L) }
        val repo = repository()
        repo.price()

        now = 4 * 60_000L
        repo.price()
        assertEquals(1, calls.count { it == geckoUrl })

        now = 5 * 60_000L + 1
        repo.price()
        assertEquals(2, calls.count { it == geckoUrl })
    }

    @Test
    fun failsWithTheLastErrorWhenEveryProviderFails() = runTest {
        gecko = { throw HttpStatusException(503, null) }
        paprika = { throw HttpStatusException(500, null) }

        val result = repository().fetchTopCryptos()

        assertTrue(result.exceptionOrNull() is HttpStatusException)
        assertEquals(500, (result.exceptionOrNull() as HttpStatusException).code)
    }

    @Test
    fun offlineKeepsTheUnknownHostErrorAndDoesNotPenaliseTheProviders() = runTest {
        gecko = { throw UnknownHostException("host") }
        paprika = { throw UnknownHostException("host") }
        val repo = repository()

        assertTrue(repo.fetchTopCryptos().exceptionOrNull() is UnknownHostException)

        // Back online right away: both providers are still available.
        gecko = { geckoJson }
        assertEquals(1.0, repo.price(), 0.0)
    }

    @Test
    fun backoffDoublesAndStopsAtTheCap() {
        var clock = 0L
        val guard = ProviderGuard { clock }

        repeat(3) { guard.recordFailure() } // 30 s, 60 s, 120 s -> blocked for 120 s
        clock = 119_999
        assertFalse(guard.canRequest())
        clock = 120_000
        assertTrue(guard.canRequest())

        repeat(20) { guard.recordFailure() }
        clock += AppConfig.RateLimit.BACKOFF_MAX_MS - 1
        assertFalse(guard.canRequest())
        clock += 1
        assertTrue(guard.canRequest())

        guard.recordSuccess()
        assertTrue(guard.canRequest())
    }

    @Test
    fun aFocusedCoinOutsideTheRankingIsAddedAndBothGetTheirHistory() = runTest {
        val coins = repository().fetchTopCryptos(setOf("bitcoin", "pepe")).getOrThrow()

        assertEquals(listOf("bitcoin", "pepe"), coins.map { it.id })
        assertTrue(coins.all { it.priceHistory24h.size == 24 })
        assertEquals(1, requestsForChosen().size)
    }

    @Test
    fun historiesAreAskedAgainOnlyAfterTheirInterval() = runTest {
        val repo = repository()
        repo.fetchTopCryptos(setOf("bitcoin"))
        now = AppConfig.Market.PRICE_HISTORY_INTERVAL_MS - 1
        repo.fetchTopCryptos(setOf("bitcoin"))
        assertEquals(1, requestsForChosen().size)

        now = AppConfig.Market.PRICE_HISTORY_INTERVAL_MS
        repo.fetchTopCryptos(setOf("bitcoin"))
        assertEquals(2, requestsForChosen().size)
    }

    @Test
    fun aRefusedHistoryKeepsTheListItsProviderAndTheOldChart() = runTest {
        val repo = repository()
        repo.fetchTopCryptos(setOf("bitcoin"))
        chosen = { throw HttpStatusException(429, null) }
        now = AppConfig.Market.PRICE_HISTORY_INTERVAL_MS

        val coins = repo.fetchTopCryptos(setOf("bitcoin", "pepe")).getOrThrow()

        assertEquals(listOf("bitcoin"), coins.map { it.id }) // Pepe has no current price to show.
        assertEquals(24, coins.single().priceHistory24h.size)
        assertFalse(paprikaUrl in calls)

        now = AppConfig.Market.PRICE_HISTORY_MAX_AGE_MS
        assertTrue(repo.fetchTopCryptos(setOf("bitcoin")).getOrThrow().single().priceHistory24h.isEmpty())
    }

    @Test
    fun aCoinWithoutHistoryIsNotAskedAboutOnEveryRefresh() = runTest {
        chosen = { """[{"id":"bitcoin","name":"Bitcoin","symbol":"btc","market_cap_rank":1,"current_price":1.0}]""" }
        val repo = repository()
        repo.fetchTopCryptos(setOf("bitcoin"))
        now = AppConfig.Timing.UI_POLLING_INTERVAL_MS
        repo.fetchTopCryptos(setOf("bitcoin"))

        assertEquals(1, requestsForChosen().size)
    }

    @Test
    fun fetchCoins_asksOnlyForThoseCoins() = runTest {
        val coins = repository().fetchCoins(setOf("bitcoin", "pepe")).getOrThrow()

        assertEquals(listOf(1.0, 5.0), coins.map { it.currentPrice })
        assertTrue(coins.all { it.priceHistory24h.isNotEmpty() })
        assertEquals(1, calls.size)
    }

    @Test
    fun fetchCoins_usesTheFallbackOnlyForCoinsItKnows() = runTest {
        chosen = { throw HttpStatusException(429, null) }

        assertEquals(2.0, repository().fetchCoins(setOf("bitcoin")).getOrThrow().single().currentPrice, 0.0)
        now = 2 * AppConfig.RateLimit.BACKOFF_INITIAL_MS
        assertTrue(repository().fetchCoins(setOf("pepe")).isFailure) // Tried again later, instead of an empty answer.
    }

    @Test
    fun fetchHistories_bringsSeveralInOneRequestAndReusesThem() = runTest {
        val repo = repository()
        val bitcoin = repo.fetchTopCryptos().getOrThrow().single()
        val pepe = bitcoin.copy(id = "pepe", currentPrice = 5.0)
        assertTrue(bitcoin.priceHistory24h.isEmpty())

        repeat(2) { assertEquals(listOf(24, 24), repo.fetchHistories(listOf(bitcoin, pepe)).values.map { it.size }) }
        assertEquals(1, requestsForChosen().size)
    }

    @Test
    fun fetchHistories_tellsNoHistoryFromNoAnswer() = runTest {
        val repo = repository()
        val coin = repo.fetchTopCryptos().getOrThrow().single()

        assertEquals(mapOf("other" to emptyList<Double>()), repo.fetchHistories(listOf(coin.copy(id = "other"))))

        chosen = { throw HttpStatusException(429, null) }
        assertTrue(repo.fetchHistories(listOf(coin)).isEmpty())
    }

    private val hour = 3_600_000L

    /** Bitcoin, which the fallback provider knows, and one it does not. */
    private fun savedList(currency: PriceCurrency = PriceCurrency.USD, at: Long = 0) = CachedCoins(
        listOf(
            CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 1.0, 0.0, currency = currency),
            CryptoCoin("unknown", 2, "UNK", "Unknown", 7.0, 0.0, currency = currency)
        ),
        savedAtMillis = at
    )

    private suspend fun duringAnOutage(saved: CachedCoins, wallTime: Long, focus: Set<String> = emptySet()): List<CryptoCoin> {
        gecko = { throw HttpStatusException(500, null) }
        return CryptoRepository(http, state, wallClock = { wallTime }, saved = { saved }) { _, _ -> }.fetchTopCryptos(focus).getOrThrow()
    }

    @Test
    fun aCoinTheFallbackDoesNotKnowKeepsItsLastPriceAndItsTime() = runTest {
        val coins = duringAnOutage(savedList(), wallTime = hour)

        assertEquals(listOf("bitcoin" to 2.0, "unknown" to 7.0), coins.map { it.id to it.currentPrice })
        assertEquals(listOf(null, 0L), coins.map { it.priceAtMillis })
    }

    @Test
    fun theTimeOfAnOldPriceIsKeptWhenTheListIsSavedAgain() = runTest {
        val savedAgain = savedList(at = hour).let { list -> list.copy(coins = list.coins.map { if (it.id == "unknown") it.copy(priceAtMillis = 5L) else it }) }

        assertEquals(5L, duringAnOutage(savedAgain, wallTime = 2 * hour).last().priceAtMillis)
    }

    @Test
    fun aPriceMoreThanADayOldOrInAnotherCurrencyIsNotShown() = runTest {
        val dayOld = savedList(at = 23 * hour).let { list -> list.copy(coins = list.coins.map { if (it.id == "unknown") it.copy(priceAtMillis = 0L) else it }) }
        assertEquals(listOf("bitcoin"), duringAnOutage(dayOld, wallTime = 24 * hour).map { it.id })

        now = AppConfig.RateLimit.MIN_FETCH_INTERVAL_MS
        assertEquals(listOf("bitcoin"), duringAnOutage(savedList(PriceCurrency.BRL), wallTime = hour).map { it.id })
    }

    @Test
    fun aPinnedCoinWithAnOldPriceIsStillAskedFor() = runTest {
        chosen = { "[${chosenJson("unknown", 2, 8.0)}]" }

        val coin = duringAnOutage(savedList(), wallTime = hour, focus = setOf("unknown")).single { it.id == "unknown" }

        assertEquals(8.0, coin.currentPrice, 0.0)
        assertEquals(null, coin.priceAtMillis)
    }

    @Test
    fun aListOfTheMainProviderIsNotMixedWithTheSavedOne() = runTest {
        val coins = CryptoRepository(http, state, wallClock = { hour }, saved = { savedList() }) { _, _ -> }.fetchTopCryptos().getOrThrow()

        assertEquals(listOf("bitcoin"), coins.map { it.id })
    }
}
