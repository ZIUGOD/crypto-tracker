package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.marketTotalOf
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.preferences.MarketSummaryPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketTotalTest {

    private fun coin(id: String, cap: Double?, change: Double = 0.0) =
        CryptoCoin(id, 1, id, id, 1.0, change, marketCap = cap)

    @Test
    fun addsUpTheCoins_andWeighsEachChangeByItsSize() {
        // Yesterday 200 + 100, today 220 + 90.
        val total = marketTotalOf(listOf(coin("a", 220.0, 10.0), coin("b", 90.0, -10.0), coin("unknown", null, 50.0)))!!

        assertEquals(310.0, total.value, 1e-9)
        assertEquals(10.0 / 300 * 100, total.change24h, 1e-9)
    }

    @Test
    fun coinsOutsideTheRankingDoNotCount() {
        val ranking = List(AppConfig.Market.LISTED_COINS_COUNT) { coin("c$it", 2.0) }
        assertEquals(ranking.size * 2.0, marketTotalOf(ranking + coin("mine", 1.0))!!.value, 1e-9)
    }

    @Test
    fun withoutMarketValues_thereIsNothingToShow_andALostCoinIsSafe() {
        assertNull(marketTotalOf(emptyList()))
        assertNull(marketTotalOf(listOf(coin("a", null), coin("b", 0.0))))
        assertTrue(marketTotalOf(listOf(coin("a", 1.0, -100.0)))!!.change24h.isFinite())
    }

    @Test
    fun theLineEndsAtTheValue_andTheCoinsWithoutPricesGoStraight() {
        val big = coin("a", 900.0).copy(currentPrice = 2.0, priceHistory24h = listOf(1.0, 4.0))
        val total = marketTotalOf(listOf(big, coin("b", 100.0, 100.0)))!!

        // The big one from its prices; the small one from 50 yesterday to 100 now, halfway in the middle.
        assertEquals(listOf(450.0 + 50, 1800.0 + 75, 1000.0), total.trend)
    }

    @Test
    fun withPricesOfTooFewCoins_thereIsNoLine() {
        val small = coin("a", 100.0).copy(priceHistory24h = listOf(1.0, 1.0))
        assertTrue(marketTotalOf(listOf(small, coin("b", 900.0)))!!.trend.isEmpty())
        assertTrue(marketTotalOf(listOf(coin("b", 900.0)))!!.trend.isEmpty())
    }

    @Test
    fun theSummaryIsOnUntilSwitchedOff() {
        val saved = FakeSharedPreferences()
        assertTrue(MarketSummaryPreferences(saved).isShown)
        MarketSummaryPreferences(saved).isShown = false
        assertFalse(MarketSummaryPreferences(saved).isShown)
    }
}
