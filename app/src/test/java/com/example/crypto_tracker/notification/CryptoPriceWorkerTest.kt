package com.example.crypto_tracker.notification

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.posting.PriceNotifier
import com.example.crypto_tracker.widget.PriceWidget
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoPriceWorkerTest {

    private class FakeRepository(private val result: Result<List<CryptoCoin>>) : ICryptoRepository {
        var calls = 0
        override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> {
            calls++
            return result
        }
    }

    private class FakeStore(private val ids: Set<String>) : PinnedCoinsStore {
        override fun hasSelection() = true
        override fun getSelectedCoinIds() = ids
        override fun setSelectedCoinIds(coinIds: Set<String>) = Unit
    }

    private class FakeNotifier : PriceNotifier {
        val shown = mutableListOf<Set<String>>()
        override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) {
            shown += selectedCoinIds
        }
    }

    private val coins = listOf(CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 100.0, 1.0))

    @Test
    fun nothingPinned_makesNoNetworkCall() = runTest {
        val repo = FakeRepository(Result.success(coins))
        val notifier = FakeNotifier()

        val ok = syncPinnedPrices(repo, notifier, FakeStore(emptySet()))

        assertTrue(ok)
        assertEquals(0, repo.calls)
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun pinned_fetchesAndShowsThePinnedCoins() = runTest {
        val repo = FakeRepository(Result.success(coins))
        val notifier = FakeNotifier()

        val ok = syncPinnedPrices(repo, notifier, FakeStore(setOf("bitcoin")))

        assertTrue(ok)
        assertEquals(1, repo.calls)
        assertEquals(listOf(setOf("bitcoin")), notifier.shown)
    }

    @Test
    fun whileTheLiveServiceRuns_onlyItPosts() = runTest {
        val repo = FakeRepository(Result.success(coins))
        val live = object : PriceNotifier {
            override fun isLive() = true
            override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) =
                error("must not post")
        }

        assertTrue(syncPinnedPrices(repo, live, FakeStore(setOf("bitcoin"))))
        assertEquals("the charts are still renewed", 1, repo.calls)
    }

    @Test
    fun failedFetch_asksForARetryAndKeepsTheNotification() = runTest {
        val notifier = FakeNotifier()

        val ok = syncPinnedPrices(FakeRepository(Result.failure(Exception("offline"))), notifier, FakeStore(setOf("bitcoin")))

        assertFalse(ok)
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun blockedNotifications_makeNoNetworkCall() = runTest {
        val repo = FakeRepository(Result.success(coins))
        val blocked = object : PriceNotifier {
            override fun canNotify() = false
            override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) =
                error("must not post")
        }

        assertTrue(syncPinnedPrices(repo, blocked, FakeStore(setOf("bitcoin"))))
        assertEquals(0, repo.calls)
    }

    @Test
    fun blockedNotificationsWithAWidget_leaveTheWidgetToItsOwnJob() = runTest {
        val repo = FakeRepository(Result.success(coins))
        val blocked = object : PriceNotifier {
            override fun canNotify() = false
            override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) =
                error("must not post")
        }
        var drawn = 0
        val widget = object : PriceWidget {
            override fun isPlaced() = true
            override fun update() { drawn++ }
        }

        assertTrue(syncPinnedPrices(repo, blocked, FakeStore(setOf("bitcoin")), widget))
        assertEquals(0, repo.calls)
        assertEquals(0, drawn)
    }

    @Test
    fun aCoinUnpinnedDuringTheFetch_isNotPosted() = runTest {
        var pinned = setOf("bitcoin", "ethereum")
        val store = object : PinnedCoinsStore {
            override fun hasSelection() = true
            override fun getSelectedCoinIds() = pinned
            override fun setSelectedCoinIds(coinIds: Set<String>) = Unit
        }
        val repo = object : ICryptoRepository {
            override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> {
                pinned = setOf("ethereum") // The user acts while the request is on its way.
                return Result.success(coins)
            }
        }
        val notifier = FakeNotifier()

        syncPinnedPrices(repo, notifier, store)

        assertEquals(listOf(setOf("ethereum")), notifier.shown)
    }
}
