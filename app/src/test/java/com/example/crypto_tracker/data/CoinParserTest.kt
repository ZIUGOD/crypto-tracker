package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.repository.CoinParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoinParserTest {

    private val coinGeckoJson = """
        [
          {"id":"ethereum","name":"Ethereum","symbol":"eth","market_cap_rank":2,"current_price":3000.5,
           "price_change_percentage_24h":-1.25,"image":"https://img/eth.png","high_24h":3100.0,"low_24h":2900.0,
           "market_cap":360000000000,"total_volume":15000000000},
          {"id":"bitcoin","name":"Bitcoin","symbol":"btc","market_cap_rank":1,"current_price":60000.0,
           "price_change_percentage_24h":2.5,"image":"","high_24h":null}
        ]
    """.trimIndent()

    @Test
    fun coinGecko_isSortedByRankAndSymbolUppercased() {
        val coins = CoinParser.fromCoinGecko(coinGeckoJson)

        assertEquals(listOf("bitcoin", "ethereum"), coins.map { it.id })
        assertEquals("BTC", coins.first().symbol)
    }

    @Test
    fun coinGecko_missingOptionalFieldsBecomeNull() {
        val bitcoin = CoinParser.fromCoinGecko(coinGeckoJson).first()

        assertNull(bitcoin.high24h)
        assertNull(bitcoin.low24h)
        assertNull(bitcoin.imageUrl)
    }

    @Test
    fun coinGecko_mapsNumericFields() {
        val ethereum = CoinParser.fromCoinGecko(coinGeckoJson).last()

        assertEquals(3000.5, ethereum.currentPrice, 0.0)
        assertEquals(-1.25, ethereum.priceChangePercentage24h, 0.0)
        assertEquals(3100.0, ethereum.high24h!!, 0.0)
    }

    @Test
    fun aCoinWithoutAUsablePriceDoesNotTakeTheOthersDown() {
        val gecko = """
            [{"id":"a","name":"A","symbol":"a","current_price":null},
             {"id":"b","name":"B","symbol":"b"},
             {"id":"c","name":"C","symbol":"c","current_price":0},
             {"id":"d","name":"D","symbol":"d","current_price":2.0}]
        """
        val paprika = "[" + """{"id":"a-a","name":"A","symbol":"A","quotes":{}},""" +
            """{"id":"b-b","name":"B","symbol":"B","quotes":{"USD":{"price":null}}},""" + paprikaJson("doge-dogecoin", "DOGE", 1) + "]"

        assertEquals(listOf("d"), CoinParser.fromCoinGecko(gecko).map { it.id })
        assertEquals(listOf("dogecoin"), CoinParser.fromCoinPaprika(paprika).map { it.id })
    }

    private fun paprikaJson(id: String, symbol: String, rank: Int) = """
        {"id":"$id","name":"N","symbol":"$symbol","rank":$rank,
         "quotes":{"USD":{"price":60000.12,"volume_24h":500.0,"market_cap":1000.0,"percent_change_24h":1.5}}}
    """.trimIndent()

    @Test
    fun coinPaprika_mapsFieldsAndBuildsTheLogoUrl() {
        val coin = CoinParser.fromCoinPaprika("[${paprikaJson("btc-bitcoin", "BTC", 1)}]").single()

        assertEquals("bitcoin", coin.id)
        assertEquals(60000.12, coin.currentPrice, 0.0)
        assertEquals(1.5, coin.priceChangePercentage24h, 0.0)
        assertEquals(1000.0, coin.marketCap!!, 0.0)
        assertEquals(500.0, coin.totalVolume!!, 0.0)
        assertTrue(coin.imageUrl!!.endsWith("/btc-bitcoin/logo.png"))
    }

    @Test
    fun coinPaprika_idsMatchCoinGeckoSoPinsAndDescriptionsKeepWorking() {
        val json = "[" + listOf(
            paprikaJson("bnb-binance-coin", "BNB", 2),
            paprikaJson("xrp-xrp", "XRP", 3),
            paprikaJson("usdc-usd-coin", "USDC", 4)
        ).joinToString(",") + "]"

        assertEquals(listOf("binancecoin", "ripple", "usd-coin"), CoinParser.fromCoinPaprika(json).map { it.id })
    }

    /** "ff-falcon-finance" is not CoinGecko's "falcon-finance", which is another coin. */
    @Test
    fun coinPaprika_neverTakesTheIdOfAnotherCoin() {
        val json = "[" + paprikaJson("ff-falcon-finance", "FF", 1) + "," + paprikaJson("zz-not-in-the-map", "ZZ", 2) + "]"

        assertEquals(listOf("falcon-finance-ff"), CoinParser.fromCoinPaprika(json).map { it.id })
    }

    @Test
    fun aCoinWithoutARankGoesToTheEnd() {
        val json = """[{"id":"x","name":"X","symbol":"x","market_cap_rank":null,"current_price":1.0},
            {"id":"y","name":"Y","symbol":"y","market_cap_rank":900,"current_price":1.0}]"""

        assertEquals(listOf("y" to 900, "x" to 0), CoinParser.fromCoinGecko(json).map { it.id to it.rank })
    }
}
