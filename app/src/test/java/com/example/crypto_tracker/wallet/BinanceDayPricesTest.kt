package com.example.crypto_tracker.wallet

import com.example.crypto_tracker.data.model.PriceCurrency
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class BinanceDayPricesTest {
    private val day = 86_400_000L

    private fun candle(at: Long, close: String) = """[$at,"1","9","1","$close","5",${at + day - 1},"1",1,"1","1","0"]"""

    @Test
    fun eachPurchaseGetsThePriceOfItsDayAndAFailedCurrencyIsLeftOut() = runTest {
        val asked = mutableListOf<String>()
        val prices = BinanceDayPrices({ url ->
            asked += url
            when {
                "BTCBRL" in url -> "[${candle(10 * day, "500")},${candle(11 * day, "600.5")}]"
                "BTCUSDT" in url -> "[${candle(10 * day, "100")},${candle(11 * day, "120")}]"
                else -> throw IOException("offline")
            }
        }, StandardTestDispatcher(testScheduler))
        val sent = WalletEntry("s", 5 * day, -1)
        val steps = mutableListOf<Pair<Int, Int>>()

        val filled = prices.fill(listOf(WalletEntry("a", 11 * day + 5, 1), WalletEntry("b", 10 * day, 1), sent)) { current, total -> steps += current to total }

        assertEquals(mapOf(PriceCurrency.USD to 120.0, PriceCurrency.BRL to 600.5), filled[0].dayPrices)
        assertEquals(mapOf(PriceCurrency.USD to 100.0, PriceCurrency.BRL to 500.0), filled[1].dayPrices)
        assertEquals(sent, filled[2])
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), steps) // The one that failed counts too: it was looked up.
        assertEquals(3, asked.size) // One request per currency, from the first purchase on.
        assertEquals(true, asked.all { "startTime=${10 * day}&" in it })
    }

    @Test
    fun aLongHistoryIsAskedForByPages() = runTest {
        val prices = BinanceDayPrices({ url ->
            val from = Regex("startTime=(\\d+)").find(url)!!.groupValues[1].toLong()
            (0 until 2).joinToString(",", "[", "]") { candle(from + it * day, "${from / day + it}") }
        }, StandardTestDispatcher(testScheduler))
        val filled = prices.fill(listOf(WalletEntry("a", 1 * day, 1), WalletEntry("b", 5 * day, 1))) { _, _ -> }
        assertEquals(listOf(1.0, 5.0), filled.map { it.dayPrices[PriceCurrency.BRL] })
    }

    @Test
    fun nothingIsAskedWhenEveryPriceIsKnown() = runTest {
        val known = WalletEntry("a", day, 1, dayPrices = PriceCurrency.entries.associateWith { 1.0 })
        val prices = BinanceDayPrices({ throw AssertionError(it) }, StandardTestDispatcher(testScheduler))
        assertEquals(listOf(known), prices.fill(listOf(known)) { _, _ -> throw AssertionError("Nothing to look up") })
    }
}
