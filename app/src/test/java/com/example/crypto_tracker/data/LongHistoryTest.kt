package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.ChartPeriod
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.LongHistory
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.model.changeOver
import com.example.crypto_tracker.data.model.thinned
import com.example.crypto_tracker.data.repository.CoinParser
import com.example.crypto_tracker.data.repository.CryptoRepository
import com.example.crypto_tracker.data.repository.FetchState
import com.example.crypto_tracker.data.repository.HttpGet
import com.example.crypto_tracker.data.repository.HttpStatusException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LongHistoryTest {

    private val hour = 3_600_000L

    /** One price an hour, each the number of its hour. */
    private fun hours(count: Int) = LongHistory(List(count) { it * hour }, List(count) { it + 1.0 }, PriceCurrency.USD)

    @Test
    fun eachPeriodIsCutFromTheSameHistory() {
        val month = hours(30 * 24 + 1)

        val week = month.pricesOf(ChartPeriod.WEEK)
        assertEquals(30 * 24 + 1.0, week.last(), 0.0)
        assertEquals(23 * 24 + 1.0, week.first(), 0.0)
        assertEquals(1.0, month.pricesOf(ChartPeriod.MONTH).first(), 0.0)
        assertTrue(month.pricesOf(ChartPeriod.MONTH).size <= AppConfig.Market.LONG_CHART_MAX_POINTS)
    }

    @Test
    fun aCoinTooYoungForAPeriodHasNoChartOfIt() {
        val tenDays = hours(10 * 24)
        assertTrue(tenDays.pricesOf(ChartPeriod.WEEK).isNotEmpty())
        assertTrue(tenDays.pricesOf(ChartPeriod.MONTH).isEmpty())
        assertTrue(LongHistory(emptyList(), emptyList(), PriceCurrency.USD).pricesOf(ChartPeriod.WEEK).isEmpty())
    }

    @Test
    fun thinningKeepsBothEnds() {
        assertEquals(listOf(1.0, 3.0, 5.0), thinned(listOf(1.0, 2.0, 3.0, 4.0, 5.0), 3))
        assertEquals(listOf(1.0, 2.0), thinned(listOf(1.0, 2.0), 3))
    }

    @Test
    fun theChangeComparesTheEnds() {
        assertEquals(50.0, changeOver(listOf(2.0, 9.0, 3.0))!!, 1e-9)
        assertNull(changeOver(emptyList()))
    }

    @Test
    fun badPointsAreLeftOut() {
        val history = CoinParser.longHistory("""{"prices":[[1000,2.5],[2000,null],[3000,0],[4000,3]]}""", PriceCurrency.BRL)
        assertEquals(listOf(1000L, 4000L), history.times)
        assertEquals(listOf(2.5, 3.0), history.prices)
        assertEquals(PriceCurrency.BRL, history.currency)
    }

    private var now = 0L
    private val calls = mutableListOf<String>()
    private var answer: () -> String = { """{"prices":[[1000,2.5]]}""" }
    private val repository = CryptoRepository(HttpGet { calls += it; answer() }, FetchState { now }) { _, _ -> }
    private val coin = CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 1.0, 0.0, currency = PriceCurrency.BRL)

    @Test
    fun oneRequestServesUntilItIsTimeForAnother() = runTest {
        repository.fetchLongHistory(coin)
        repository.fetchLongHistory(coin)
        assertEquals(listOf(AppConfig.Network.coinGeckoLongHistoryUrl("bitcoin", PriceCurrency.BRL)), calls)

        repository.fetchLongHistory(coin.copy(currency = PriceCurrency.USD))
        assertEquals(2, calls.size)

        now = AppConfig.Market.PRICE_HISTORY_INTERVAL_MS
        repository.fetchLongHistory(coin)
        assertEquals(3, calls.size)
    }

    @Test
    fun afterAFailureTheOldOneServesForAWhile() = runTest {
        repository.fetchLongHistory(coin)
        answer = { throw HttpStatusException(429, null) }

        now = AppConfig.Market.PRICE_HISTORY_INTERVAL_MS
        assertNotNull(repository.fetchLongHistory(coin))
        now = AppConfig.Market.PRICE_HISTORY_MAX_AGE_MS
        assertNull(repository.fetchLongHistory(coin))
    }
}
