package com.example.crypto_tracker.live

import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.notification.PriceNotifier
import com.example.crypto_tracker.widget.PriceWidget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LivePriceUpdaterTest {

    private class FakeSocket(val url: String, val listener: WebSocketListener, private val request: Request) : WebSocket {
        var cancelled = false
        fun open() = listener.onOpen(
            this, Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(101).message("ok").build()
        )
        fun price(symbol: String, price: Double) = listener.onMessage(
            this, """{"stream":"s","data":{"e":"24hrMiniTicker","s":"$symbol","c":"$price","o":"100"}}"""
        )
        override fun cancel() { cancelled = true }
        override fun request() = request
        override fun queueSize() = 0L
        override fun send(text: String) = true
        override fun send(bytes: ByteString) = true
        override fun close(code: Int, reason: String?) = true
    }

    private class MemoryCache(private var saved: CachedCoins? = null) : CoinCache {
        override fun load() = saved
        override fun save(coins: List<CryptoCoin>, savedAtMillis: Long) { saved = CachedCoins(coins, savedAtMillis) }
    }

    private inner class Rig(
        private val scope: TestScope,
        var pinned: Set<String> = setOf("bitcoin"),
        private val currency: PriceCurrency = PriceCurrency.USD
    ) {
        /** What a dollar is worth for the provider of the list. */
        var usdRate: Double? = 1.0
        val start = 10_000_000L
        val sockets = mutableListOf<FakeSocket>()
        /** Each post: the prices, their time and when it was made, both since the start. */
        val posts = mutableListOf<Triple<List<Double>, Long, Long>>()
        val cache = MemoryCache()
        /** What the alerts are checked with. */
        val livePrices = mutableListOf<Map<String, Double>>()
        var fetches = 0
        var chartRequests = 0
        val orders = MutableStateFlow(1)
        val awake = MutableStateFlow(true)
        val network = MutableStateFlow<Any?>("wifi")

        private val now = { start + scope.currentTime }
        private val updater = LivePriceUpdater(
            feed = BinanceFeed({ request, listener ->
                FakeSocket(request.url.toString(), listener, request).also { sockets += it }
            }, now, { 1.0 }),
            repository = object : ICryptoRepository {
                override suspend fun fetchTopCryptos(focus: Set<String>) = error("too much for the background")
                override suspend fun fetchCoins(coinIds: Set<String>): Result<List<CryptoCoin>> {
                    fetches++
                    return Result.success(coinIds.map { coin(it, 77.0) }.also { cache.save(it, now()) })
                }
                override suspend fun fetchUsdRate(currency: PriceCurrency) = usdRate
                override suspend fun fetchHistories(coins: List<CryptoCoin>): Map<String, List<Double>> {
                    chartRequests++
                    return emptyMap()
                }
            },
            caches = listOf(cache),
            pinnedCache = cache,
            pinnedStore = object : PinnedCoinsStore {
                override fun hasSelection() = true
                override fun getSelectedCoinIds() = pinned
                override fun setSelectedCoinIds(coinIds: Set<String>) = Unit
            },
            notifier = object : PriceNotifier {
                override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) {
                    posts += Triple(coins.map { it.currentPrice }, fetchedAtMillis - start, scope.currentTime)
                }
            },
            widget = PriceWidget.None,
            currency = { currency },
            onLivePrices = { coins -> livePrices += coins.associate { it.id to it.currentPrice } },
            elapsed = { scope.currentTime },
            now = now
        )

        fun coin(id: String, price: Double) =
            CryptoCoin(id, 1, id, id, price, 0.0, currency = currency, priceHistory24h = listOf(1.0, 2.0))

        fun begin() {
            scope.backgroundScope.launch { updater.run(orders, awake, network) }
            scope.runCurrent()
        }
    }

    private fun TestScope.rig(pinned: Set<String> = setOf("bitcoin"), savedAgo: Long = 0L) = Rig(this, pinned).apply {
        cache.save(pinned.map { coin(it, 50.0) }, start - savedAgo)
    }

    @Test
    fun postsOnceAMinute_howeverManyPricesArrive() = runTest {
        val rig = rig().apply { begin() }
        rig.sockets.single().open()
        repeat(150) { second ->
            rig.sockets.single().price("BTCUSDT", 100.0 + second)
            advanceTimeBy(1_000)
        }
        runCurrent()

        assertEquals(listOf(0L, 60_000L, 120_000L), rig.posts.map { it.third })
        assertEquals("the newest price", listOf(50.0, 160.0, 220.0), rig.posts.map { it.first.single() })
        assertEquals("nothing else is asked", 0, rig.fetches)
    }

    @Test
    fun oldSavedPrices_areReplacedAsSoonAsThereAreNewOnes() = runTest {
        val rig = rig(savedAgo = 3_600_000L).apply { begin() }
        assertEquals(-3_600_000L, rig.posts.single().second)

        advanceTimeBy(2_000)
        rig.sockets.single().open()
        rig.sockets.single().price("BTCUSDT", 120.0)
        runCurrent()

        assertEquals(Triple(listOf(120.0), 2_000L, 2_000L), rig.posts.last())
        assertEquals(0, rig.fetches)
    }

    @Test
    fun afterARestart_theMinuteCountsFromTheSavedPrices() = runTest {
        val rig = rig(savedAgo = 40_000L).apply { begin() }
        rig.sockets.single().open()
        rig.sockets.single().price("BTCUSDT", 120.0)
        advanceTimeBy(20_001)

        assertEquals(listOf(0L, 20_000L), rig.posts.map { it.third })
    }

    @Test
    fun aLostConnection_isOpenedAgain_waitingLongerEachTime() = runTest {
        val rig = rig().apply { begin() }
        rig.sockets[0].open()
        rig.sockets[0].price("BTCUSDT", 100.0)
        rig.sockets[0].listener.onClosing(rig.sockets[0], 1000, "24 hours")
        advanceTimeBy(1_001)
        assertEquals("at once after a good one", 2, rig.sockets.size)

        rig.sockets[1].listener.onFailure(rig.sockets[1], IOException(), null)
        advanceTimeBy(1_500)
        assertEquals(2, rig.sockets.size)
        advanceTimeBy(501)
        assertEquals(3, rig.sockets.size)
        assertTrue(rig.sockets.take(2).all { it.cancelled })
    }

    @Test
    fun aServerAboutToStop_isLeftBeforeItCloses() = runTest {
        val rig = rig().apply { begin() }
        rig.sockets[0].open()
        rig.sockets[0].listener.onMessage(rig.sockets[0], """{"e":"serverShutdown","E":1}""")
        advanceTimeBy(2_001)

        assertTrue(rig.sockets[0].cancelled)
        assertEquals(2, rig.sockets.size)
    }

    @Test
    fun anotherNetwork_meansAnotherConnection_andNoneWithoutOne() = runTest {
        val rig = rig().apply { begin() }
        rig.network.value = null
        advanceTimeBy(5_000)
        assertTrue(rig.sockets.single().cancelled)

        rig.network.value = "mobile"
        runCurrent()
        assertEquals(2, rig.sockets.size)
    }

    @Test
    fun withTheScreenOff_nothingRuns_andTurningItOnCatchesUp() = runTest {
        val rig = rig().apply { begin() }
        rig.sockets[0].open()
        rig.awake.value = false
        advanceTimeBy(600_000)
        assertTrue(rig.sockets.single().cancelled)
        assertEquals(1, rig.posts.size)
        assertEquals(0, rig.fetches)

        rig.awake.value = true
        runCurrent()
        rig.sockets[1].open()
        rig.sockets[1].price("BTCUSDT", 130.0)
        runCurrent()
        assertEquals(Triple(listOf(130.0), 600_000L, 600_000L), rig.posts.last())

        rig.awake.value = false
        runCurrent()
        rig.awake.value = true
        advanceTimeBy(30_000)
        assertEquals("not again within the minute", 2, rig.posts.size)
    }

    @Test
    fun binanceOutOfReach_theProvidersAreAskedEveryMinute() = runTest {
        val rig = rig().apply { begin() }
        advanceTimeBy(150_000)

        assertEquals(2, rig.fetches)
        assertEquals(listOf(50.0, 77.0, 77.0), rig.posts.map { it.first.single() })
        assertTrue(rig.livePrices.isEmpty())
    }

    @Test
    fun inReais_thePriceUsesTheRateOfTheList_soAlertsDoNotFireForNothing() = runTest {
        val rig = Rig(this, currency = PriceCurrency.BRL).apply { cache.save(listOf(coin("bitcoin", 550.0)), start) }
        rig.usdRate = 5.5
        rig.begin()
        rig.sockets.single().open()
        rig.sockets.single().price("BTCUSDT", 100.0)
        rig.sockets.single().price("USDTBRL", 5.6) // Tether costs more than the dollar, as on weekends.
        advanceTimeBy(60_001)

        assertEquals(listOf(mapOf("bitcoin" to 550.0)), rig.livePrices)
        assertEquals(listOf(550.0), rig.posts.last().first)
    }

    @Test
    fun withoutARate_theProvidersAreAsked() = runTest {
        val rig = Rig(this, currency = PriceCurrency.BRL).apply { cache.save(listOf(coin("bitcoin", 550.0)), start) }
        rig.usdRate = null
        rig.begin()
        rig.sockets.single().open()
        rig.sockets.single().price("BTCUSDT", 100.0)
        rig.sockets.single().price("USDTBRL", 5.6)
        advanceTimeBy(60_001)

        assertEquals(1, rig.fetches)
        assertEquals(listOf(77.0), rig.posts.last().first)
        assertTrue(rig.livePrices.isEmpty())
    }

    @Test
    fun aCoinBinanceDoesNotTrade_comesFromTheProviders_theOthersStayLive() = runTest {
        val rig = rig(setOf("bitcoin", "tether")).apply { begin() }
        rig.sockets.single().open()
        rig.sockets.single().price("BTCUSDT", 140.0)
        advanceTimeBy(60_001)

        assertTrue(rig.sockets.single().url.endsWith("?streams=btcusdt@miniTicker"))
        assertEquals(1, rig.fetches)
        assertEquals(listOf(140.0, 77.0), rig.posts.last().first)
        assertEquals("alerts only get live prices", listOf(mapOf("bitcoin" to 140.0)), rig.livePrices)
    }

    @Test
    fun pinningACoin_updatesAtOnce_andFollowsItToo() = runTest {
        val rig = rig().apply { begin() }
        advanceTimeBy(20_000)
        val before = rig.posts.size
        rig.cache.save(listOf(rig.coin("bitcoin", 50.0), rig.coin("ethereum", 5.0)), rig.start + 20_000)
        rig.pinned = setOf("bitcoin", "ethereum")
        rig.orders.value = 2
        runCurrent()

        assertEquals(before + 1, rig.posts.size)
        assertEquals(2, rig.posts.last().first.size)
        assertTrue(rig.sockets.last().url.endsWith("btcusdt@miniTicker/ethusdt@miniTicker"))
    }
}
