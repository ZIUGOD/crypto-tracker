package com.example.crypto_tracker.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupedListTest {
    @Test
    fun aCardAloneIsRoundedOnBothEnds() {
        assertEquals(GroupEnds(roundTop = true, roundBottom = true), groupEnds(index = 0, count = 1))
    }

    @Test
    fun onlyTheOuterCornersOfAGroupAreRounded() {
        assertEquals(GroupEnds(roundTop = true, roundBottom = false), groupEnds(index = 0, count = 3))
        assertEquals(GroupEnds(roundTop = false, roundBottom = false), groupEnds(index = 1, count = 3))
        assertEquals(GroupEnds(roundTop = false, roundBottom = true), groupEnds(index = 2, count = 3))
    }
}
