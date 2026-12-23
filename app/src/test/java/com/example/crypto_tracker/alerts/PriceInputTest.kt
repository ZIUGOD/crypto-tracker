package com.example.crypto_tracker.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun refusesWhatIsNotAPrice() {
        listOf("", ".", "abc", "-5", "0", "1e5", "1.2,3,4.5,6", "9999999999999").forEach {
            assertNull(it, parsePriceInput(it, en))
        }
    }
}
