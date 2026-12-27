package com.example.crypto_tracker.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class FearGreedGaugeTest {

    @Test
    fun fearIsOnTheLeft_neutralAtTheTop_andGreedOnTheRight() {
        assertEquals(listOf(180f, 270f, 360f), listOf(0, 50, 100).map(::gaugeAngle))
        assertEquals("never beyond the ends", listOf(180f, 360f), listOf(-5, 140).map(::gaugeAngle))
    }
}
