package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CoinCacheJson
import com.example.crypto_tracker.data.repository.CoinParser
import com.example.crypto_tracker.data.model.CryptoCoin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceHistoryTest {

    private fun history(sparkline: String): List<Double> {
        val json = """[{"id":"bitcoin","name":"Bitcoin","symbol":"btc","current_price":1.0$sparkline}]"""
        return CoinParser.fromCoinGecko(json).single().priceHistory24h
    }

    private fun sparkline(values: List<Any?>) = ""","sparkline_in_7d":{"price":[${values.joinToString(",")}]}"""

    @Test
    fun keepsOnlyTheLast24HoursOfTheWeek() {
        val prices = history(sparkline((1..168).toList()))

        assertEquals((145..168).map { it.toDouble() }, prices)
    }

    @Test
    fun invalidEntriesAreSkipped() {
        val prices = history(sparkline(listOf(null, "\"x\"", 0, -5) + (1..20).toList()))

        assertEquals((1..20).map { it.toDouble() }, prices)
    }

    @Test
    fun aSeriesTooShortIsDropped() {
        assertTrue(history(sparkline((1 until AppConfig.Market.PRICE_HISTORY_MIN_POINTS).toList())).isEmpty())
    }

    @Test
    fun missingOrMalformedHistoryNeverFailsTheList() {
        assertTrue(history("").isEmpty())
        assertTrue(history(""","sparkline_in_7d":null""").isEmpty())
        assertTrue(history(""","sparkline_in_7d":"x"""").isEmpty())
        assertTrue(history(""","sparkline_in_7d":{"price":null}""").isEmpty())
    }

    @Test
    fun aCacheSavedBeforeTheChartStillLoads() {
        val old = """[{"id":"bitcoin","rank":1,"symbol":"BTC","name":"Bitcoin","price":1.0,"change24h":0.0}]"""

        assertTrue(CoinCacheJson.decode(old).single().priceHistory24h.isEmpty())
    }
}

/** Hard criteria for the history: boundaries, hostile payloads and a lossless cache round trip. */
class PriceHistoryHardTest {

    private fun coinJson(prices: String) =
        """[{"id":"x","name":"X","symbol":"x","current_price":1.0,"sparkline_in_7d":{"price":$prices}}]"""

    private fun parse(prices: String) = CoinParser.fromCoinGecko(coinJson(prices)).single().priceHistory24h

    private fun series(count: Int) = (1..count).joinToString(prefix = "[", postfix = "]")

    @Test
    fun exactlyTheMinimumIsKeptAndOneLessIsDropped() {
        val min = AppConfig.Market.PRICE_HISTORY_MIN_POINTS

        assertEquals(min, parse(series(min)).size)
        assertTrue(parse(series(min - 1)).isEmpty())
    }

    @Test
    fun theWindowIsExactlyTheConfiguredHours() {
        val hours = AppConfig.Market.PRICE_HISTORY_HOURS

        assertEquals(hours, parse(series(hours)).size)
        assertEquals(hours, parse(series(hours + 1)).size)
        assertEquals((2..hours + 1).map { it.toDouble() }, parse(series(hours + 1)))
    }

    @Test
    fun invalidValuesInsideTheWindowAreRemovedWithoutReorderingTheRest() {
        val prices = parse("""[1,2,null,3,"abc",4,0,5,-1,6,7,8,9,10,11,12,13,14,15,16]""")

        assertEquals(listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0, 12.0, 13.0, 14.0, 15.0, 16.0), prices)
    }

    @Test
    fun overflowingNumbersNeverReachTheChart() {
        val prices = parse("""[1e999,-1e999,1,2,3,4,5,6,7,8,9,10,11,12,13]""")

        assertTrue(prices.all { it.isFinite() && it > 0.0 })
    }

    @Test
    fun theHistoryNeverChangesTheRestOfTheCoin() {
        val coin = CoinParser.fromCoinGecko(coinJson("null")).single()

        assertEquals("x", coin.id)
        assertEquals(1.0, coin.currentPriceUsd, 0.0)
        assertTrue(coin.priceHistory24h.isEmpty())
    }

    @Test
    fun theCacheRoundTripKeepsEveryPriceExactly() {
        val prices = (1..24).map { 0.1 + it * 1.0000000001e-7 }
        val coin = CryptoCoin("x", 1, "X", "X", 1.0, 0.0, priceHistory24h = prices)

        val back = CoinCacheJson.decode(CoinCacheJson.encode(listOf(coin))).single()

        assertEquals(prices, back.priceHistory24h)
    }

    @Test
    fun aCoinWithoutHistorySurvivesTheCacheRoundTrip() {
        val coin = CryptoCoin("x", 1, "X", "X", 1.0, 0.0)

        assertTrue(CoinCacheJson.decode(CoinCacheJson.encode(listOf(coin))).single().priceHistory24h.isEmpty())
    }

    @Test
    fun aCorruptCachedHistoryDropsOnlyTheChart() {
        val json = """[{"id":"x","rank":1,"symbol":"X","name":"X","price":2.0,"change24h":0.0,"history24h":"broken"}]"""

        val coin = CoinCacheJson.decode(json).single()

        assertEquals(2.0, coin.currentPriceUsd, 0.0)
        assertTrue(coin.priceHistory24h.isEmpty())
    }
}
