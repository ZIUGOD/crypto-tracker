package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.InMemoryUsdRateStore
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.repository.CryptoRepository
import com.example.crypto_tracker.data.repository.FetchState
import com.example.crypto_tracker.data.repository.HttpGet
import com.example.crypto_tracker.data.repository.HttpStatusException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Prices in the chosen currency; CoinGecko's history always arrives in dollars and is converted. */
class CryptoRepositoryCurrencyTest {

    private val rateUrl = AppConfig.Network.coinGeckoUsdRateUrl(PriceCurrency.BRL)
    private val calls = mutableListOf<String>()
    private val rates = InMemoryUsdRateStore()
    private var now = 0L
    private var chosen = PriceCurrency.BRL
    private var rate: () -> String = { """{"bitcoin":{"usd":100.0,"brl":500.0}}""" }
    private var historyPrice = 100.0
    private var geckoDown = false

    private fun gecko(price: Double) = """[{"id":"bitcoin","name":"Bitcoin","symbol":"btc","market_cap_rank":1,
        "current_price":$price,"sparkline_in_7d":{"price":[${List(24) { historyPrice }.joinToString()}]}}]"""

    private val http = HttpGet { url ->
        calls += url
        when {
            url == rateUrl -> rate()
            url.contains("coinpaprika") -> """[{"id":"btc-bitcoin","name":"Bitcoin","symbol":"BTC","rank":1,
                "quotes":{"BRL":{"price":510.0,"percent_change_24h":0.0}}}]"""
            geckoDown -> throw HttpStatusException(429, null)
            !url.contains("&ids=") && url.contains("sparkline=true") -> error("the list must come without histories")
            url.contains("vs_currency=brl") -> gecko(505.0)
            else -> gecko(101.0)
        }
    }

    private fun repository(state: FetchState = FetchState { now }) =
        CryptoRepository(http, state, { chosen }, rates, { now }) { _, _ -> }

    private suspend fun CryptoRepository.coin() = fetchTopCryptos(setOf("bitcoin")).getOrThrow().single()

    @Test
    fun reais_convertTheHistoryAndLabelTheCoin() = runTest {
        val coin = repository().coin()

        assertEquals(505.0, coin.currentPrice, 0.0)
        assertEquals(PriceCurrency.BRL, coin.currency)
        assertEquals(List(24) { 500.0 }, coin.priceHistory24h)
    }

    @Test
    fun dollars_neverAskForARate() = runTest {
        chosen = PriceCurrency.USD

        assertEquals(List(24) { 100.0 }, repository().coin().priceHistory24h)
        assertTrue(rateUrl !in calls)
    }

    @Test
    fun theRateIsAskedOnlyWhenItIsOldEvenAcrossRestarts() = runTest {
        repository().coin()
        now = AppConfig.RateLimit.USD_RATE_INTERVAL_MS - 1
        repository().coin()
        assertEquals(1, calls.count { it == rateUrl })

        now = AppConfig.RateLimit.USD_RATE_INTERVAL_MS
        repository().coin()
        assertEquals(2, calls.count { it == rateUrl })
    }

    @Test
    fun withoutARateThePricesStayAndTheChartGoes() = runTest {
        rate = { throw HttpStatusException(429, null) }
        val coin = repository().coin()

        assertEquals(505.0, coin.currentPrice, 0.0)
        assertTrue(coin.priceHistory24h.isEmpty())
    }

    @Test
    fun anOldRateStillServesWhenTheNewOneFails() = runTest {
        repository().coin()
        now = AppConfig.RateLimit.USD_RATE_INTERVAL_MS * 2
        rate = { throw HttpStatusException(500, null) }

        assertEquals(List(24) { 500.0 }, repository().coin().priceHistory24h)
    }

    @Test
    fun aHistoryThatIsNotInDollarsIsDroppedInsteadOfConvertedTwice() = runTest {
        historyPrice = 500.0

        assertTrue(repository().coin().priceHistory24h.isEmpty())
    }

    @Test
    fun theFallbackAnswersInTheSameCurrency() = runTest {
        geckoDown = true
        val coin = repository().coin()

        assertEquals(510.0, coin.currentPrice, 0.0)
        assertEquals(PriceCurrency.BRL, coin.currency)
    }

    @Test
    fun aChangeAppliesAtOnceAndGoingBackReusesTheRecentList() = runTest {
        val repo = repository()
        repo.coin()
        chosen = PriceCurrency.USD
        assertEquals(PriceCurrency.USD, repo.coin().currency)
        val requests = calls.size

        chosen = PriceCurrency.BRL
        assertEquals(PriceCurrency.BRL, repo.coin().currency)
        assertEquals(requests, calls.size)
    }

    @Test
    fun theRateForLivePrices_isRenewed_andRefusedWhenTooOld() = runTest {
        assertEquals(5.0, repository().fetchUsdRate(PriceCurrency.BRL)!!, 0.0)
        assertEquals(1.0, repository().fetchUsdRate(PriceCurrency.USD)!!, 0.0)
        assertEquals(1, calls.count { it == rateUrl })

        rate = { throw HttpStatusException(500, null) }
        now = AppConfig.RateLimit.USD_RATE_MAX_AGE_MS - 1
        assertEquals("the last one still serves", 5.0, repository().fetchUsdRate(PriceCurrency.BRL)!!, 0.0)
        now = AppConfig.RateLimit.USD_RATE_MAX_AGE_MS
        assertEquals(null, repository().fetchUsdRate(PriceCurrency.BRL))
    }
}
