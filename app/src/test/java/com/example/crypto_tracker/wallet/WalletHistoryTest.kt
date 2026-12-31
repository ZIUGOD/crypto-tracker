package com.example.crypto_tracker.wallet

import com.example.crypto_tracker.data.model.PriceCurrency.BRL
import com.example.crypto_tracker.data.model.PriceCurrency.EUR
import com.example.crypto_tracker.data.model.PriceCurrency.USD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletHistoryTest {
    private val coin = MSAT_PER_COIN.toLong()

    private fun entry(at: Long, coins: Double, price: Double? = null, fee: Double = 0.0, transfer: Boolean = false) = WalletEntry(
        "id$at", at, (coins * coin).toLong(), (fee * coin).toLong(), price?.let { Money(it, BRL) }, isTransfer = transfer
    )

    @Test
    fun theAverageIsWeightedByTheAmountInAnyOrder() {
        val position = positionOf(listOf(entry(2, 3.0, 200.0), entry(1, 1.0, 100.0)), BRL)
        assertEquals(4.0, position.coins, 0.0)
        assertEquals(175.0, position.averagePrice!!, 1e-9)
    }

    @Test
    fun sendingDoesNotChangeTheAverageButALaterPurchaseWeighsMore() {
        val sent = listOf(entry(1, 1.0, 100.0), entry(2, 1.0, 200.0), entry(3, -1.0))
        assertEquals(150.0, positionOf(sent, BRL).averagePrice!!, 1e-9)
        assertEquals(1.0, positionOf(sent, BRL).coins, 0.0)
        assertEquals(225.0, positionOf(sent + entry(4, 1.0, 300.0), BRL).averagePrice!!, 1e-9)
    }

    @Test
    fun startingAgainFromZeroForgetsTheOldPrices() {
        val position = positionOf(listOf(entry(1, 1.0, 100.0), entry(2, -1.0), entry(3, 1.0, 500.0)), BRL)
        assertEquals(500.0, position.averagePrice!!, 1e-9)
        assertFalse(position.isIncomplete)
    }

    @Test
    fun theFeeOfAPurchaseIsPartOfWhatItCost() {
        assertEquals(110.0, positionOf(listOf(entry(1, 1.0, 100.0, fee = 0.1)), BRL).averagePrice!!, 1e-6)
    }

    @Test
    fun coinsMovedToAnotherWalletStillCountAndAreNotCountedTwice() {
        val out = listOf(entry(1, 2.0, 100.0), entry(2, -1.0, transfer = true))
        assertEquals(2.0, positionOf(out, BRL).coins, 0.0)
        assertEquals(1.0, positionOf(out, BRL).inWallet, 0.0)
        val back = positionOf(out + entry(3, 1.0, 999.0, transfer = true), BRL)
        assertEquals(2.0, back.coins, 0.0)
        assertEquals(2.0, back.inWallet, 0.0)
        assertEquals(100.0, back.averagePrice!!, 1e-9)
    }

    @Test
    fun movingCoinsOnlyLosesTheFees() {
        val entries = listOf(entry(1, 2.0, 100.0), entry(2, -1.0, fee = 0.25, transfer = true), entry(3, 0.5, fee = 0.25, transfer = true))
        val position = positionOf(entries, BRL)
        assertEquals(1.5, position.coins, 1e-9)
        assertEquals(100.0, position.averagePrice!!, 1e-9)
    }

    @Test
    fun coinsFromAnUnknownWalletCountWithoutTouchingTheAverage() {
        val position = positionOf(listOf(entry(1, 1.0, 100.0), entry(2, 1.0, transfer = true)), BRL)
        assertEquals(2.0, position.coins, 0.0)
        assertEquals(100.0, position.averagePrice!!, 1e-9)
    }

    @Test
    fun aPurchaseWithoutAPriceIsToldInsteadOfCountedAsFree() {
        val position = positionOf(listOf(entry(1, 1.0, 100.0), entry(2, 1.0)), BRL)
        assertEquals(100.0, position.averagePrice!!, 1e-9)
        assertEquals(1, position.withoutPrice)
        assertNull(positionOf(listOf(entry(1, 1.0)), BRL).averagePrice)
    }

    @Test
    fun aHistoryWithoutItsBeginningIsToldAndNeverGoesBelowZero() {
        val position = positionOf(listOf(entry(1, 1.0, 100.0), entry(2, -3.0)), BRL)
        assertEquals(0.0, position.coins, 0.0)
        assertTrue(position.isIncomplete)
    }

    @Test
    fun anotherCurrencyIsConvertedWithTheRateOfThatDay() {
        val inDollars = entry(1, 1.0).copy(walletPrice = Money(90.0, USD), dayPrices = mapOf(USD to 100.0, BRL to 500.0))
        assertEquals(450.0, inDollars.costIn(BRL)!!, 1e-9)
        assertNull(inDollars.costIn(EUR))
        assertEquals(500.0, inDollars.copy(walletPrice = null).costIn(BRL)!!, 1e-9)
    }

    @Test
    fun whatTheUserPaidWinsAndAlreadyIncludesTheFees() {
        assertEquals(130.0, entry(1, 1.0, 100.0, fee = 0.1).copy(paid = Money(130.0, BRL)).costIn(BRL)!!, 0.0)
    }

    @Test
    fun importingAgainKeepsWhatTheUserSaidAndOldPayments() {
        val edited = entry(1, 1.0, 100.0).copy(paid = Money(130.0, BRL), dayPrices = mapOf(BRL to 1.0))
        val old = entry(2, 1.0, 100.0).copy(isTransfer = true)
        val merged = mergeEntries(listOf(old, edited), listOf(entry(1, 1.0, 100.0), entry(3, 1.0)))
        assertEquals(listOf(entry(3, 1.0), old, edited), merged)
    }

    @Test
    fun whatIsSavedIsReadBack() {
        val entries = listOf(
            entry(1, 0.00012345, 612_345.67, fee = 0.00000001)
                .copy(paid = Money(80.5, BRL), dayPrices = mapOf(USD to 100_000.5, BRL to 600_000.0)),
            entry(2, -0.5, transfer = true)
        )
        assertEquals(entries, WalletJson.decode(WalletJson.encode(entries)) { throw it })
        assertEquals(emptyList<WalletEntry>(), WalletJson.decode("[{}]") {})
    }
}
