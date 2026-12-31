package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.cache.CoinCacheJson
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoinCachePreferencesTest {

    private val prefs = FakeSharedPreferences()
    private var decoded = 0
    private fun cache(file: String) = CoinCachePreferences(prefs, file) { decoded++; CoinCacheJson.decode(it) }
    private fun coins(price: Double) = listOf(CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", price, 0.0))

    @Test
    fun aListIsDecodedOnceForEveryReaderUntilItChanges() {
        val screen = cache("once")
        val widget = cache("once")
        screen.save(coins(1.0), 10L)
        repeat(4) { assertEquals(coins(1.0), screen.load()?.coins) }
        assertEquals(coins(1.0), widget.load()?.coins)
        assertEquals(1, decoded)

        widget.save(coins(2.0), 20L)
        assertEquals(coins(2.0), screen.load()?.coins)
        assertEquals(20L, screen.load()?.savedAtMillis)
        assertEquals(2, decoded)
    }

    @Test
    fun theSamePricesSavedLaterHaveTheNewTime() {
        val cache = cache("time")
        cache.save(coins(1.0), 10L)
        cache.load()
        cache.save(coins(1.0), 20L)
        assertEquals(20L, cache.load()?.savedAtMillis)
    }

    @Test
    fun anEmptyListIsNotKeptAndNothingSavedIsNull() {
        val cache = cache("empty")
        assertNull(cache.load())
        cache.save(emptyList(), 10L)
        assertNull(cache.load())
    }
}
