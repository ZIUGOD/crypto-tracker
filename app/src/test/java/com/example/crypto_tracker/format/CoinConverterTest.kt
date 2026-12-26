package com.example.crypto_tracker.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CoinConverterTest {
    private val en = Locale.US
    private val pt = Locale.forLanguageTag("pt-BR")

    @Test
    fun convertsBothWays() {
        assertEquals("25000", coinsToMoney("0.5", 50_000.0, en))
        assertEquals("0.5", moneyToCoins("25000", 50_000.0, en))
        assertEquals("152.41", coinsToMoney("1.2345", 123.456, en))
        assertEquals("0.00035714", moneyToCoins("100", 280_000.0, pt).replace(',', '.').take(10))
    }

    @Test
    fun followsTheMarksOfTheLanguage() {
        assertEquals("140000", coinsToMoney("0,5", 280_000.0, pt))
        assertEquals("0,003571", moneyToCoins("1.000", 280_000.0, pt).take(8))
        assertEquals("1,5", coinsToMoney("1", 1.5, pt))
    }

    @Test
    fun aSmallAmountDoesNotBecomeZero() {
        assertEquals("0.00000393", coinsToMoney("1", 0.00000393, en))
        assertEquals("0.0000202184", moneyToCoins("1", 49_460.0, en))
    }

    @Test
    fun aLargeAmountIsWrittenInFull() {
        assertEquals("254452.926209", moneyToCoins("1", 0.00000393, en))
        assertEquals("49460000000000000", coinsToMoney("1000000000000", 49_460.0, en))
    }

    @Test
    fun trillionsOfACheapCoinCanBeEdited() {
        val coins = moneyToCoins("5000000", 0.000004, en)
        assertEquals("1250000000000", coins)
        assertFalse(isWrongAmount(coins, en))
        assertEquals("5000000", coinsToMoney(coins, 0.000004, en))
    }

    @Test
    fun givesNothingWithoutAnAmountOrAPrice() {
        listOf("", "0", ".", "abc", "-1").forEach {
            assertEquals(it, "", coinsToMoney(it, 10.0, en))
            assertEquals(it, "", moneyToCoins(it, 10.0, en))
        }
        assertEquals("", coinsToMoney("1", 0.0, en))
        assertEquals("", moneyToCoins("1", 0.0, en))
    }

    @Test
    fun theBeginningOfAnAmountIsNotAMistake() {
        listOf("", "0", "0.", "0,0", "1", "0.5").forEach { assertFalse(it, isWrongAmount(it, en)) }
        listOf("abc", "-1", "1.2.3,4,5").forEach { assertTrue(it, isWrongAmount(it, en)) }
    }
}
