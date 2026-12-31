package com.example.crypto_tracker.notification

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.cache.savedPricesOf
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.posting.PriceNotifier
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What happens after the user swipes the price notification away. */
@OptIn(ExperimentalCoroutinesApi::class)
class BringBackTest {

    private class Store(var ids: Set<String>) : PinnedCoinsStore {
        override fun hasSelection() = true
        override fun getSelectedCoinIds() = ids
        override fun setSelectedCoinIds(coinIds: Set<String>) { ids = coinIds }
    }

    private class Notifier(private val allowed: Boolean = true) : PriceNotifier {
        val shown = mutableListOf<Pair<Set<String>, Long>>()
        override fun canNotify() = allowed
        override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) {
            shown += selectedCoinIds to fetchedAtMillis
        }
    }

    private class Cache(private val saved: CachedCoins?) : CoinCache {
        override fun load() = saved
        override fun save(coins: List<CryptoCoin>, savedAtMillis: Long) = Unit
    }

    private val cache = Cache(CachedCoins(listOf(CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 100.0, 1.0)), savedAtMillis = 42L))

    @Test
    fun itReturnsAfterTheDelayWithTheTimeOfItsPrices() = runTest {
        val notifier = Notifier()

        bringBack(listOf(cache), Store(setOf("bitcoin")), notifier) { false }

        assertEquals(AppConfig.Notifications.RETURN_DELAY_MS, currentTime)
        assertEquals(listOf(setOf("bitcoin") to 42L), notifier.shown)
    }

    @Test
    fun coinsUnpinnedDuringTheWaitStayAway() = runTest {
        val notifier = Notifier()
        val store = Store(setOf("bitcoin"))

        val job = launch { bringBack(listOf(cache), store, notifier) { false } }
        advanceTimeBy(AppConfig.Notifications.RETURN_DELAY_MS / 2)
        store.ids = emptySet()
        job.join()

        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun newerPricesAlreadyOnScreenAreNotReplaced() = runTest {
        val notifier = Notifier()
        bringBack(listOf(cache), Store(setOf("bitcoin")), notifier) { true }
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun nothingIsPostedWhileBlockedOrWithoutSavedPrices() = runTest {
        val blocked = Notifier(allowed = false)
        bringBack(listOf(cache), Store(setOf("bitcoin")), blocked) { false }
        val empty = Notifier()
        bringBack(listOf(Cache(null)), Store(setOf("bitcoin")), empty) { false }

        assertTrue(blocked.shown.isEmpty() && empty.shown.isEmpty())
    }

    @Test
    fun theDelayFitsWhatAndroidAllowsAReceiver() {
        assertTrue(AppConfig.Notifications.RETURN_DELAY_MS + AppConfig.Notifications.LOGO_TIMEOUT_MS < 10_000)
    }

    private fun saved(at: Long, vararg ids: String) =
        CachedCoins(ids.map { CryptoCoin(it, 1, it, it, 100.0, 1.0) }, savedAtMillis = at)

    @Test
    fun theNewestListThatKnowsThePinnedCoinsIsUsed() {
        val list = saved(10, "bitcoin", "ethereum")
        val background = saved(20, "bitcoin")

        assertEquals(background, newestWith(setOf("bitcoin"), listOf(list, background)))
        assertEquals(list, newestWith(setOf("bitcoin", "ethereum"), listOf(list, background)))
        assertEquals(null, newestWith(setOf("solana"), listOf(list, background)))
    }

    @Test
    fun aPriceOlderThanItsListNeverPassesForNewer() = runTest {
        val old = CachedCoins(listOf(CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 100.0, 1.0, priceAtMillis = 7L)), savedAtMillis = 42L)
        val newer = CachedCoins(listOf(CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 101.0, 1.0)), savedAtMillis = 30L)
        val notifier = Notifier()

        bringBack(listOf(Cache(old)), Store(setOf("bitcoin")), notifier) { false }

        assertEquals(listOf(setOf("bitcoin") to 7L), notifier.shown)
        assertEquals(7L, savedPricesOf(setOf("bitcoin"), listOf(old))!!.savedAtMillis)
        assertEquals(101.0, savedPricesOf(setOf("bitcoin"), listOf(old, newer))!!.coins.single().currentPrice, 0.0)
    }
}
