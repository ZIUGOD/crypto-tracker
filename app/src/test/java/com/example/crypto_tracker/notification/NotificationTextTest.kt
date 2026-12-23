package com.example.crypto_tracker.notification

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTextTest {

    private fun coin(price: Double, change: Double) =
        CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", price, change)

    @Test
    fun priceText_positiveChangeHasPlusSign() {
        assertEquals("$60,000.50 (+2.5%)", notificationPriceText(coin(60000.5, 2.5)))
    }

    @Test
    fun priceText_negativeChangeKeepsItsSign() {
        assertEquals("$1,234.00 (-1.3%)", notificationPriceText(coin(1234.0, -1.26)))
    }

    @Test
    fun summary_collapsedTitleNamesOnlyTheFirstCoinAndRowsListAll() {
        val eth = CryptoCoin("ethereum", 2, "ETH", "Ethereum", 3000.0, -1.0)

        val summary = notificationSummary(listOf(coin(60000.5, 2.5), eth))

        assertEquals("BTC $60,000.50", summary.title)
        assertEquals(1, summary.hiddenCount)
        assertEquals(listOf("Bitcoin: $60,000.50 (+2.5%)", "Ethereum: $3,000.00 (-1.0%)"), summary.lines)
    }

    @Test
    fun summary_ofASingleCoinHidesNothing() {
        val summary = notificationSummary(listOf(coin(10.0, 0.0)))

        assertEquals("BTC $10.00", summary.title)
        assertEquals(0, summary.hiddenCount)
    }

    @Test
    fun aPriceIsWrittenInTheCurrencyOfItsCoin() {
        val inReais = coin(262823.0, 2.0).copy(currency = PriceCurrency.BRL)

        assertEquals("BTC R$262,823.00", notificationSummary(listOf(inReais)).title)
    }
}
