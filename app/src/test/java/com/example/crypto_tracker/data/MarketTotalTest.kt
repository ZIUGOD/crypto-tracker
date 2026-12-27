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
        val ranking = List(AppConfig.Market.TOP_COINS_COUNT) { coin("c$it", 2.0) }
        assertEquals(ranking.size * 2.0, marketTotalOf(ranking + coin("mine", 1.0))!!.value, 1e-9)
    }

    @Test
    fun withoutMarketValues_thereIsNothingToShow_andALostCoinIsSafe() {
        assertNull(marketTotalOf(emptyList()))
        assertNull(marketTotalOf(listOf(coin("a", null), coin("b", 0.0))))
        assertTrue(marketTotalOf(listOf(coin("a", 1.0, -100.0)))!!.change24h.isFinite())
    }

    @Test
    fun theSummaryIsOnUntilSwitchedOff() {
        val saved = FakeSharedPreferences()
        assertTrue(MarketSummaryPreferences(saved).isShown)
        MarketSummaryPreferences(saved).isShown = false
        assertFalse(MarketSummaryPreferences(saved).isShown)
    }
}
