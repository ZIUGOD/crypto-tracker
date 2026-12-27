package com.example.crypto_tracker.live

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveMarketTest {

    private val bitcoin = CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 90.0, 1.0, currency = PriceCurrency.USD)
    private val tether = bitcoin.copy(id = "tether", symbol = "USDT")
    private val tickers = mapOf("BTCUSDT" to Ticker(110.0, 100.0, 1_000L), "USDTBRL" to Ticker(5.0, 4.0, 2_000L))

    @Test
    fun aPriceInDollars_withTheChangeOf24Hours() {
        val (coin, at) = LiveMarket(tickers, connectedAtMillis = 500L).priceOf(bitcoin, 50_000L, 1.0)!!

        assertEquals(110.0, coin.currentPrice, 1e-9)
        assertEquals(10.0, coin.priceChangePercentage24h, 1e-9)
        assertEquals("a silent stream means nothing changed", 50_000L, at)
    }

    @Test
    fun aPriceInAnotherCurrency_usesTheRateOfTheList_andCountsTheChangeOfTheDollar() {
        val (coin, _) = LiveMarket(tickers, 500L).priceOf(bitcoin.copy(currency = PriceCurrency.BRL), 3_000L, 4.9)!!

        assertEquals("with the rate of the list, not the price of Tether", 539.0, coin.currentPrice, 1e-9)
        assertEquals(37.5, coin.priceChangePercentage24h, 1e-9) // 1.1 times 1.25

        assertNull(LiveMarket(tickers - "USDTBRL", 500L).priceOf(bitcoin.copy(currency = PriceCurrency.BRL), 3_000L, 4.9))
    }

    @Test
    fun aPriceInEuros_usesThePairOfTheEuroTheOtherWayAround() {
        val withEuro = tickers + ("EURUSDT" to Ticker(1.25, 1.0, 2_000L))
        val (coin, _) = LiveMarket(withEuro, 500L).priceOf(bitcoin.copy(currency = PriceCurrency.EUR), 3_000L, 0.9)!!

        assertEquals(99.0, coin.currentPrice, 1e-9)
        assertEquals("the euro rose more than the coin", -12.0, coin.priceChangePercentage24h, 1e-9) // 1.1 over 1.25
        assertEquals(setOf("BTCUSDT", "EURUSDT"), symbolsFor(setOf("bitcoin"), PriceCurrency.EUR))
    }

    @Test
    fun aCoinBinanceDoesNotTrade_hasNoPrice() {
        assertNull(LiveMarket(tickers, 500L).priceOf(tether, 3_000L, 1.0))
        assertTrue(symbolsFor(setOf("tether"), PriceCurrency.BRL).isEmpty())
    }

    @Test
    fun withoutConnection_aPriceKeepsItsTimeAndThenExpires() {
        val market = LiveMarket(tickers, connectedAtMillis = null)

        assertEquals(1_000L, market.priceOf(bitcoin, 30_000L, 1.0)?.second)
        assertNull(market.priceOf(bitcoin, 1_001L + AppConfig.LivePrices.MAX_AGE_MS, 1.0))
    }

    @Test
    fun aNewConnection_doesNotRenewThePricesOfTheOldOne() {
        val market = LiveMarket(tickers, connectedAtMillis = 5_000L)

        assertEquals(1_000L, market.priceOf(bitcoin, 6_000L, 1.0)?.second)
        assertFalse(market.covers(listOf(bitcoin)))
        assertTrue(market.covers(listOf(tether)))
        assertTrue(LiveMarket(tickers, 500L).covers(listOf(bitcoin, tether)))
    }

    @Test
    fun theAddressHasEachSymbolOnce() {
        val symbols = symbolsFor(setOf("ethereum", "bitcoin", "tether"), PriceCurrency.BRL)

        assertEquals(setOf("BTCUSDT", "ETHUSDT", "USDTBRL"), symbols)
        assertEquals(
            "wss://data-stream.binance.vision/stream?streams=btcusdt@miniTicker/ethusdt@miniTicker/usdtbrl@miniTicker",
            streamUrl(symbols)
        )
    }

    @Test
    fun messages() {
        val real = """{"stream":"btcusdt@miniTicker","data":{"e":"24hrMiniTicker","E":1798153447018,"s":"BTCUSDT","c":"49125.08000000","o":"46974.54000000","h":"49964.84","l":"46889.68","v":"29818.7","q":"1448127927.6"}}"""
        assertEquals(StreamMessage.Price("BTCUSDT", Ticker(49125.08, 46974.54, 7L)), parseStreamMessage(real, 7L))
        assertEquals(StreamMessage.Closing, parseStreamMessage("""{"e":"serverShutdown","E":1770123456789}""", 7L))
        assertEquals(StreamMessage.Closing, parseStreamMessage("""{"stream":"x","data":{"e":"serverShutdown"}}""", 7L))
        for (bad in listOf("", "[]", """{"result":null,"id":1}""", """{"data":{"e":"24hrMiniTicker","s":"A","c":"x","o":"1"}}""",
            """{"data":{"e":"24hrMiniTicker","s":"A","c":"0","o":"1"}}""")) assertNull(bad, parseStreamMessage(bad, 7L))
    }

    @Test
    fun reconnecting_waitsLongerUpToALimit() {
        assertEquals(1_000L, reconnectDelayMs(0, 1.0))
        assertEquals(500L, reconnectDelayMs(0, 0.0))
        assertEquals(8_000L, reconnectDelayMs(3, 1.0))
        assertEquals(AppConfig.LivePrices.RECONNECT_MAX_MS, reconnectDelayMs(500, 1.0))
    }
}
