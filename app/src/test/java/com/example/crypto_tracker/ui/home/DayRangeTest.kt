package com.example.crypto_tracker.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayRangeTest {

    @Test
    fun thePriceIsPlacedBetweenTheLowAndTheHigh() {
        assertEquals(0f, positionBetween(100.0, 200.0, 100.0))
        assertEquals(0.25f, positionBetween(100.0, 200.0, 125.0))
        assertEquals(1f, positionBetween(100.0, 200.0, 200.0))
    }

    @Test
    fun aPriceBeyondTheRangeStaysAtItsEnd() {
        assertEquals(0f, positionBetween(100.0, 200.0, 90.0))
        assertEquals(1f, positionBetween(100.0, 200.0, 250.0))
    }

    @Test
    fun withoutARangeThereIsNoPlace() {
        assertNull(positionBetween(null, 200.0, 150.0))
        assertNull(positionBetween(100.0, null, 150.0))
        assertNull(positionBetween(100.0, 100.0, 100.0))
        assertNull(positionBetween(200.0, 100.0, 150.0))
    }
}
