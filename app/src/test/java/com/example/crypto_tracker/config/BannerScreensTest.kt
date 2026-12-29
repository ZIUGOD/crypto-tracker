package com.example.crypto_tracker.config

import com.example.crypto_tracker.AppDestinations
import org.junit.Assert.assertEquals
import org.junit.Test

class BannerScreensTest {

    @Test
    fun everyScreenShowsABanner() {
        assertEquals(
            AppDestinations.entries.toSet(),
            AppConfig.Ads.BANNER_SCREENS
        )
    }
}
