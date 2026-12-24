package com.example.crypto_tracker.notification

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class NotificationTextTest {

    private fun coin(price: Double, change: Double) =
        CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", price, change)

    @Test
    fun aRisingCoinHasAPlusSign() {
        val row = notificationRow(coin(60000.4, 2.5))

        assertEquals("$60,000", row.price)
        assertEquals("+2.50%", row.change)
        assertTrue(row.isRising)
    }

    @Test
    fun aFallingCoinKeepsItsSign() {
        val row = notificationRow(coin(1234.0, -1.256))

        assertEquals("-1.26%", row.change)
        assertFalse(row.isRising)
    }

    @Test
    fun aCheapCoinIsNotShownAsZero() {
        assertEquals("$0.00001234", notificationRow(coin(0.00001234, 1.0)).price)
    }

    @Test
    fun centsAreDroppedOnlyFromTenThousandUp() {
        assertEquals("$9,999.99", notificationRow(coin(9999.99, 1.0)).price)
        assertEquals("$10,000", notificationRow(coin(10000.0, 1.0)).price)
    }

    @Test
    fun numbersFollowTheLanguageAndTheCurrencyOfTheCoin() {
        val row = notificationRow(coin(262823.0, 2.0).copy(currency = PriceCurrency.BRL), Locale.forLanguageTag("pt-BR"))

        assertEquals("R$262.823", row.price)
        assertEquals("+2,00%", row.change)
    }

    @Test
    fun plainTextOfASingleCoinIsItsName() {
        val rows = listOf(notificationRow(coin(10.0, 0.0)))

        assertEquals("BTC $10.00 +0.00%", plainTitle(rows))
        assertEquals("Bitcoin", plainText(rows))
    }

    @Test
    fun plainTextListsTheOtherCoins() {
        val eth = CryptoCoin("ethereum", 2, "ETH", "Ethereum", 3000.0, -1.0)
        val sol = CryptoCoin("solana", 3, "SOL", "Solana", 60.5, 3.2)
        val rows = listOf(coin(60000.4, 2.5), eth, sol).map { notificationRow(it) }

        assertEquals("BTC $60,000 +2.50%", plainTitle(rows))
        assertEquals("ETH $3,000.00 -1.00% · SOL $60.50 +3.20%", plainText(rows))
    }
}
