package com.example.crypto_tracker.alerts

import com.example.crypto_tracker.config.AppConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PriceInputTest {
    private val en = Locale.US
    private val pt = Locale.forLanguageTag("pt-BR")

    @Test
    fun readsPlainAndGroupedNumbers() {
        for (locale in listOf(en, pt)) {
            assertEquals(100000.0, parsePriceInput("100000", locale)!!, 0.0)
            assertEquals(1234.56, parsePriceInput("1,234.56", locale)!!, 0.0)
            assertEquals(1234.56, parsePriceInput("1.234,56", locale)!!, 0.0)
            assertEquals(1000000.0, parsePriceInput("1.000.000", locale)!!, 0.0)
            assertEquals(0.00000512, parsePriceInput("0,00000512", locale)!!, 0.0)
            assertEquals(0.125, parsePriceInput("0.125", locale)!!, 0.0)
            assertEquals(0.5, parsePriceInput(" .5 ", locale)!!, 0.0)
        }
    }

    @Test
    fun theLanguageDecidesTheAmbiguousMark() {
        assertEquals(100000.0, parsePriceInput("100.000", pt)!!, 0.0)
        assertEquals(100.0, parsePriceInput("100.000", en)!!, 0.0)
        assertEquals(100000.0, parsePriceInput("100,000", en)!!, 0.0)
        assertEquals(1.5, parsePriceInput("1.5", pt)!!, 0.0)
    }

    @Test
    fun aShortcut_fillsInAPriceThatIsReadBackTheSame() {
        assertEquals("94999", priceInputFor(99_999.0, -5, en))
        assertEquals("1.1", priceInputFor(1.0, 10, en))
        assertEquals("0,0000037335", priceInputFor(0.00000393, -5, pt))
        for (locale in listOf(en, pt)) for (percent in AppConfig.Alerts.PERCENT_SHORTCUTS) {
            for (price in listOf(0.00000393, 0.9998, 1.17, 123.45, 1_234.5, 97_123.45, 1_000_000.0)) {
                val target = parsePriceInput(priceInputFor(price, percent, locale), locale)!!
                assertEquals("$price $percent% $locale", price * (100 + percent) / 100, target, price * 0.0001)
            }
        }
    }

    @Test
    fun aCurrencyPastedWithTheNumberIsLeftOut() {
        assertEquals(1234.56, parsePriceInput("R$ 1.234,56", pt)!!, 0.0)
        assertEquals(1234.56, parsePriceInput("US$1,234.56", en)!!, 0.0)
        assertEquals(1234.56, parsePriceInput("1.234,56 €", pt)!!, 0.0)
        assertEquals(50.0, parsePriceInput("50 usd", en)!!, 0.0)
        listOf("50 kg", "x50", "$5$0", "-$5").forEach { assertNull(it, parsePriceInput(it, en)) }
    }

    @Test
    fun theBeginningOfANumberIsNotAMistake() {
        listOf("", " ", "0", "0,", "0.0", ",", "R$", "5", "0,5").forEach { assertFalse(it, isWrongPriceInput(it, pt)) }
        listOf("abc", "-5", "1.2,3,4", "9999999999999").forEach { assertTrue(it, isWrongPriceInput(it, pt)) }
    }

    @Test
    fun refusesWhatIsNotAPrice() {
        listOf("", ".", "abc", "-5", "0", "1e5", "1.2,3,4.5,6", "9999999999999").forEach {
            assertNull(it, parsePriceInput(it, en))
        }
    }
}
