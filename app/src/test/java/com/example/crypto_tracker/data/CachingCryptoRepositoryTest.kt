package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.repository.CachingCryptoRepository
import com.example.crypto_tracker.data.repository.ICryptoRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CachingCryptoRepositoryTest {

    private class RecordingCache : CoinCache {
        var saved: List<CryptoCoin>? = null
        override fun load(): CachedCoins? = null
        override fun save(coins: List<CryptoCoin>, savedAtMillis: Long) {
            saved = coins
        }
    }

    private class FakeRepository(val result: Result<List<CryptoCoin>>) : ICryptoRepository {
        override suspend fun fetchTopCryptos(focus: Set<String>) = result
    }

    private val coins = listOf(CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 100.0, 1.0))

    @Test
    fun savesAndReturnsCoinsOnSuccess() = runTest {
        val cache = RecordingCache()

        val result = CachingCryptoRepository(FakeRepository(Result.success(coins)), cache).fetchTopCryptos()

        assertEquals(coins, result.getOrNull())
        assertEquals(coins, cache.saved)
    }

    @Test
    fun savesOnlyTheChartsInFocus() = runTest {
        val cache = RecordingCache()
        val withCharts = listOf("bitcoin", "pepe").map { CryptoCoin(it, 1, it, it, 1.0, 0.0, priceHistory24h = listOf(1.0, 2.0)) }

        val result = CachingCryptoRepository(FakeRepository(Result.success(withCharts)), cache).fetchTopCryptos(setOf("bitcoin"))

        assertEquals(withCharts, result.getOrNull())
        assertEquals(listOf(2, 0), cache.saved!!.map { it.priceHistory24h.size })
    }

    @Test
    fun savesNothingAndPropagatesTheErrorOnFailure() = runTest {
        val cache = RecordingCache()

        val result = CachingCryptoRepository(FakeRepository(Result.failure(Exception("offline"))), cache).fetchTopCryptos()

        assertTrue(result.isFailure)
        assertNull(cache.saved)
    }

    @Test
    fun anAnswerWithSomeCoinsNeverReplacesTheWholeList() = runTest {
        val list = RecordingCache()
        val few = RecordingCache()

        CachingCryptoRepository(FakeRepository(Result.success(coins)), list, few).fetchCoins(setOf("bitcoin"))

        assertNull(list.saved)
        assertEquals(coins, few.saved)
    }

    @Test
    fun theDollarRateComesFromTheRepositoryItWraps() = runTest {
        val wrapped = object : ICryptoRepository {
            override suspend fun fetchTopCryptos(focus: Set<String>) = Result.success(coins)
            override suspend fun fetchUsdRate(currency: PriceCurrency) = 5.5
        }

        assertEquals(5.5, CachingCryptoRepository(wrapped, RecordingCache()).fetchUsdRate(PriceCurrency.BRL)!!, 0.0)
    }
}
