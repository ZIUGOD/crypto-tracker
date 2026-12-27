package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class PriceCurrencyTest {

    private fun detect(vararg tags: String) = PriceCurrency.fromDevice(tags.map { Locale.forLanguageTag(it) })

    @Test
    fun anUnknownCodeIsTheDollar() {
        assertEquals(PriceCurrency.USD, PriceCurrency.fromCode(null))
        assertEquals(PriceCurrency.USD, PriceCurrency.fromCode("XYZ"))
    }

    @Test
    fun automatic_followsTheRegionNotTheLanguage() {
        assertEquals(PriceCurrency.BRL, detect("pt-BR"))
        assertEquals(PriceCurrency.BRL, detect("en-BR"))
        assertEquals(PriceCurrency.EUR, detect("pt-PT"))
        assertEquals(PriceCurrency.EUR, detect("es-ES"))
        assertEquals(PriceCurrency.USD, detect("es-MX"))
        assertEquals(PriceCurrency.USD, detect("en-US", "pt-BR"))
    }

    @Test
    fun automatic_withoutAKnownRegionIsTheDollar() {
        assertEquals(PriceCurrency.USD, detect())
        assertEquals(PriceCurrency.USD, detect("pt"))
        assertEquals(PriceCurrency.USD, detect("es-419"))
    }
}
