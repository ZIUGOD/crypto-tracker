package com.example.crypto_tracker.config

import com.example.crypto_tracker.AppDestinations
import org.junit.Assert.assertEquals
import org.junit.Test

class BannerScreensTest {

    @Test
    fun onlyHomeAndSettingsShowABanner() {
        assertEquals(
            setOf(AppDestinations.HOME, AppDestinations.SETTINGS),
            AppConfig.Ads.BANNER_SCREENS
        )
    }
}
