package com.example.crypto_tracker.format

import com.example.crypto_tracker.alerts.parsePriceInput
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ThousandsTest {
    private val en = Locale.US
    private val pt = Locale.forLanguageTag("pt-BR")

    @Test
    fun marksTheThousandsOfABareNumberInTheLanguage() {
        assertEquals("1.000", groupThousands("1000", pt).text)
        assertEquals("1.234.567,5", groupThousands("1234567,5", pt).text)
        assertEquals("1,234,567.50", groupThousands("1234567.50", en).text)
        assertEquals("123.456,", groupThousands("123456,", pt).text)
        assertEquals("1.000,5", groupThousands("1000.5", pt).text) // Read as a decimal mark, so shown as one.
    }

    @Test
    fun leavesAloneWhatIsShortOrAlreadyMarkedOrNotANumber() {
        listOf("", "0", "999", "0,005", "0001", "1.000", "1.234,56", "12a4").forEach {
            assertEquals(it, groupThousands(it, pt).text)
        }
    }

    @Test
    fun whatIsShownIsReadAsTheSameNumberAsWhatWasTyped() {
        for (locale in listOf(en, pt)) for (typed in listOf("1000", "95000", "1000.5", "1000,5", "1234567,25", "100000.125")) {
            assertEquals(typed, parsePriceInput(typed, locale)!!, parsePriceInput(groupThousands(typed, locale).text, locale)!!, 0.0)
        }
    }

    @Test
    fun theCursorKeepsItsPlace() {
        val number = groupThousands("1234567,5", pt) // 1.234.567,5
        assertEquals(listOf(0, 1, 3, 4, 5, 7, 8, 9, 10, 11), (0..9).map(number::toShown))
        for (offset in 0..9) assertEquals(offset, number.toTyped(number.toShown(offset)))
        for (shown in 0..11) assertEquals(true, number.toTyped(shown) in 0..9)
        assertEquals((0..11).map(number::toTyped), (0..11).map(number::toTyped).sorted())
    }
}
