package com.example.crypto_tracker.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoinGeckoUrlTest {

    @Test
    fun withoutAKey_theUrlStaysKeyless() {
        assertFalse(AppConfig.Network.coinGeckoTopCoinsUrl(apiKey = "").contains("x_cg_demo_api_key"))
        assertFalse(AppConfig.Network.coinGeckoTopCoinsUrl(apiKey = "  ").contains("x_cg_demo_api_key"))
    }

    @Test
    fun theSparklineIsRequestedOnlyWhenTheChartIsOn() {
        assertTrue(AppConfig.Network.coinGeckoTopCoinsUrl(apiKey = "").contains("&sparkline=${AppConfig.Market.SHOW_PRICE_CHART}"))
    }

    @Test
    fun withAKey_itIsAppendedAndEncoded() {
        val url = AppConfig.Network.coinGeckoTopCoinsUrl(apiKey = "CG-a b&c")

        assertTrue(url.endsWith("&x_cg_demo_api_key=CG-a+b%26c"))
        assertEquals(1, url.split("x_cg_demo_api_key").size - 1)
    }
}
