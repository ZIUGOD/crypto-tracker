package com.example.crypto_tracker.portfolio

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortfolioTest {

    private fun coin(id: String, price: Double, change: Double = 0.0, at: Long? = null) =
        CryptoCoin(id, 1, id.uppercase(), id, price, change, priceAtMillis = at)

    private fun holding(id: String, amount: Double, paid: Double? = null, currency: PriceCurrency = PriceCurrency.USD) =
        Holding(id, id.uppercase(), id, amount, paid, currency)

    @Test
    fun addsUpTheValueTheProfitAndTheChangeOfTheDay() {
        val summary = summaryOf(
            listOf(holding("sol", 10.0, paid = 200.0), holding("btc", 0.5, paid = 40_000.0)),
            listOf(coin("btc", 50_000.0, change = 25.0), coin("sol", 100.0))
        )

        assertEquals(26_000.0, summary.total!!, 1e-6)
        assertEquals(5_000.0, summary.dayGain!!.money, 1e-6)
        assertEquals(5_000.0 / 21_000 * 100, summary.dayGain!!.percent, 1e-6)
        assertEquals(4_000.0, summary.gain!!.money, 1e-6) // +5,000 and -1,000
        assertEquals(4_000.0 / 22_000 * 100, summary.gain!!.percent, 1e-6)
        assertFalse(summary.isGainPartial)
        assertEquals(listOf("btc", "sol"), summary.items.map { it.holding.coinId })
        assertEquals(-50.0, summary.items[1].gain!!.percent, 1e-6)
    }

    @Test
    fun aCoinWithoutAPriceIsLeftOutAndNamed() {
        val summary = summaryOf(listOf(holding("btc", 1.0, 1.0), holding("gone", 5.0, 1.0)), listOf(coin("btc", 2.0)))

        assertEquals(2.0, summary.total!!, 0.0)
        assertEquals(listOf("gone"), summary.withoutPrice.map { it.coinId })
        assertNull(summary.items.last().value)
        assertTrue(summary.isGainPartial)
    }

    @Test
    fun withoutAnyPriceThereIsNoTotalInsteadOfZero() {
        val summary = summaryOf(listOf(holding("btc", 1.0)), emptyList())
        assertNull(summary.total)
        assertNull(summary.dayGain)
        assertNull(summary.gain)
    }

    @Test
    fun aPurchaseInAnotherCurrencyHasNoProfit() {
        val summary = summaryOf(listOf(holding("btc", 1.0, 300.0, PriceCurrency.BRL)), listOf(coin("btc", 100.0)))
        assertEquals(100.0, summary.total!!, 0.0)
        assertNull(summary.gain)
    }

    @Test
    fun anOldPriceCountsForTheTotalButNotForTheChangeOfTheDay() {
        val summary = summaryOf(
            listOf(holding("btc", 1.0), holding("old", 1.0)),
            listOf(coin("btc", 110.0, change = 10.0), coin("old", 50.0, change = 40.0, at = 1L))
        )
        assertEquals(160.0, summary.total!!, 0.0)
        assertEquals(10.0, summary.dayGain!!.money, 1e-6)
    }

    @Test
    fun aNewAmountTakesThePlaceOfTheOldOneAndEveryChangeIsSaved() {
        val saved = mutableListOf<List<Holding>>()
        val store = PortfolioStore { saved += it }

        store.put(holding("btc", 1.0))
        store.put(holding("btc", 2.0, 10.0))
        assertEquals(listOf(holding("btc", 2.0, 10.0)), store.holdings.value)
        store.remove("btc")

        assertEquals(listOf(1, 1, 0), saved.map { it.size })
    }

    @Test
    fun whatIsSavedIsReadBack() {
        val holdings = listOf(
            holding("btc", 0.00012345, 41_234.56, PriceCurrency.BRL).copy(imageUrl = "https://x/y.png"),
            holding("shib", 1e12)
        )
        assertEquals(holdings, HoldingJson.decode(HoldingJson.encode(holdings)) { throw it })
    }

    @Test
    fun anUnreadableHoldingDoesNotLoseTheOthers() {
        val json = """[{"coinId":"btc","amount":-1},{"amount":1},7,
            {"coinId":"eth","symbol":"ETH","name":"eth","amount":2,"averagePrice":5,"currency":"XXX"}]"""
        assertEquals(listOf(holding("eth", 2.0)), HoldingJson.decode(json) {})
        assertEquals(emptyList<Holding>(), HoldingJson.decode("not json") {})
    }
}
