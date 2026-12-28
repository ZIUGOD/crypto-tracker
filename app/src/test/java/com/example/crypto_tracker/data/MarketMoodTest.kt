package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.cache.CoinCacheJson
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.marketMoodOf
import com.example.crypto_tracker.data.repository.CoinParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarketMoodTest {
    private fun coin(id: String, rank: Int, month: Double?) = CryptoCoin(id, rank, id, id, 1.0, 0.0, priceChangePercentage30d = month)

    private val coins = listOf(coin("btc", 1, -10.0), coin("eth", 2, 5.0), coin("sol", 3, 15.0), coin("new", 4, null))

    @Test
    fun onlyTheChosenCoinsCountAndAllTheSame() {
        assertEquals(0.5, marketMoodOf(coins, setOf("eth", "sol"))!!, 1e-9) // +10% of the 20% that is the most.
        assertEquals(0.75, marketMoodOf(coins, setOf("sol", "new"))!!, 1e-9)
    }

    @Test
    fun withoutAChoiceTheBiggestCoinSpeaksForTheMarket() {
        assertEquals(-0.5, marketMoodOf(coins, emptySet())!!, 1e-9)
        assertEquals(-0.5, marketMoodOf(coins, setOf("new"))!!, 1e-9)
        assertNull(marketMoodOf(listOf(coin("new", 1, null)), emptySet()))
    }

    @Test
    fun aHugeChangeStaysWithinTheScale() {
        assertEquals(1.0, marketMoodOf(listOf(coin("a", 1, 900.0)), emptySet())!!, 0.0)
        assertEquals(-1.0, marketMoodOf(listOf(coin("a", 1, -90.0)), emptySet())!!, 0.0)
    }

    @Test
    fun bothProvidersAndTheSavedListKeepTheMonth() {
        val gecko = CoinParser.fromCoinGecko(
            """[{"id":"bitcoin","name":"Bitcoin","symbol":"btc","current_price":1,"price_change_percentage_30d_in_currency":-19.3}]"""
        )
        val paprika = CoinParser.fromCoinPaprika(
            """[{"id":"btc-bitcoin","name":"Bitcoin","symbol":"BTC","rank":1,"quotes":{"USD":{"price":1,"percent_change_30d":-16.9}}}]"""
        )
        assertEquals(-19.3, gecko.single().priceChangePercentage30d!!, 0.0)
        assertEquals(-16.9, paprika.single().priceChangePercentage30d!!, 0.0)
        assertEquals(gecko, CoinCacheJson.decode(CoinCacheJson.encode(gecko)))
    }
}
