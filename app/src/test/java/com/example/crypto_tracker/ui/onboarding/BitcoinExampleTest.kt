package com.example.crypto_tracker.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BitcoinExampleTest {

    @Test
    fun roundsToAShortAmount() {
        assertEquals(0.000111, bitcoinFor(50.0, 450_000.0)!!, 1e-12)
    }

    @Test
    fun saysNothingWithoutAPriceOrWithAnAmountTooSmallToShow() {
        assertNull(bitcoinFor(50.0, 0.0))
        assertNull(bitcoinFor(50.0, 1e12))
    }
}
