package com.example.crypto_tracker.ui.tour

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TourTest {

    @Test
    fun goesThroughEveryStepOnceAndEnds() {
        assertEquals(TourStep.entries.toList(), generateSequence(TourStep.COIN) { it.next }.toList())
    }

    @Test
    fun theCardGoesWhereThereIsMoreRoom() {
        assertTrue(hasMoreRoomBelow(top = 200f, bottom = 300f, height = 1000f))
        assertFalse(hasMoreRoomBelow(top = 900f, bottom = 1000f, height = 1000f))
    }
}
