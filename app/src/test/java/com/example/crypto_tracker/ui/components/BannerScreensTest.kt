package com.example.crypto_tracker.ui.components

import com.example.crypto_tracker.AppDestinations
import org.junit.Assert.assertEquals
import org.junit.Test

class BannerScreensTest {

    @Test
    fun everyScreenShowsABanner() {
        assertEquals(AppDestinations.entries, AppDestinations.entries.filter(::hasBanner))
    }
}
