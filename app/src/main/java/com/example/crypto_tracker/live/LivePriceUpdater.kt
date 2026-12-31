package com.example.crypto_tracker.live

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.cache.savedPricesOf
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.notification.PriceNotifier
import com.example.crypto_tracker.widget.PriceWidget
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps the fixed notification and the widget at most a minute old while someone can see them. Prices come live from
 * Binance; for a pinned coin it does not trade, or while it cannot be reached, the usual providers are asked instead.
 *
 * @param caches Every saved list, to start from: they know the names, logos and charts of the coins.
 * @param pinnedCache The one of [caches] this writes to.
 * @param onLivePrices Told once per update the pinned coins that have a live price, never a saved one.
 * @param elapsed A clock that also counts while the phone sleeps.
 */
internal class LivePriceUpdater(
    private val feed: BinanceFeed,
    private val repository: ICryptoRepository,
    private val caches: List<CoinCache>,
    private val pinnedCache: CoinCache,
    private val pinnedStore: PinnedCoinsStore,
    private val notifier: PriceNotifier,
    private val widget: PriceWidget,
    private val currency: () -> PriceCurrency,
    private val onLivePrices: suspend (List<CryptoCoin>) -> Unit = {},
    private val elapsed: () -> Long,
    private val now: () -> Long = System::currentTimeMillis
) {
    private var handledOrder: Int? = null
    private var lastPost = 0L

    /** What a dollar is worth, and in which currency. Without it there are no live prices in that currency. */
    private var usdRate: Pair<PriceCurrency, Double>? = null

    /** Coins whose missing chart was asked for; some have none. */
    private val chartsAsked = HashSet<String>()

    /**
     * Runs until cancelled.
     *
     * @param orders A new number asks for an update at once: the pins, the language or the currency changed.
     * @param awake Whether the screen is on. While it is off nothing runs, and turning it on catches up.
     * @param network The network in use, or null without one. Another network means another connection.
     */
    suspend fun run(orders: Flow<Int>, awake: Flow<Boolean>, network: Flow<Any?>) = coroutineScope {
        launch {
            combine(orders, awake, network) { _, isAwake, current ->
                if (isAwake && current != null) current to symbolsFor(pinnedStore.getSelectedCoinIds(), currency()) else null
            }.distinctUntilChanged().collectLatest { if (it != null) feed.follow(it.second) }
        }
        launch {
            combine(orders, awake, ::Pair).distinctUntilChanged().collectLatest { (order, isAwake) ->
                if (isAwake) keepPosting(order)
            }
        }
    }

    private suspend fun keepPosting(order: Int) {
        if (order != handledOrder) {
            val shown = post()
            handledOrder = order
            // Counted from the prices: after a restart they may already be most of a minute old.
            val age = if (shown == null) 0 else (now() - shown.savedAtMillis).coerceIn(0, AppConfig.LivePrices.UPDATE_INTERVAL_MS)
            lastPost = elapsed() - age
            // What is saved may be hours old or lack a coin: do not leave that on screen for a whole minute.
            if (shown == null || isIncomplete(shown)) update()
        }
        while (true) {
            delay(lastPost + AppConfig.LivePrices.UPDATE_INTERVAL_MS - elapsed())
            update()
        }
    }

    private suspend fun update() {
        val wanted = currency()
        usdRate = repository.fetchUsdRate(wanted)?.let { wanted to it }
        val known = prices()?.coins.orEmpty()
        withTimeoutOrNull(AppConfig.LivePrices.FIRST_PRICES_TIMEOUT_MS) {
            feed.market.first { it.covers(known) }
        }
        if (needsProviders(prices())) repository.fetchCoins(pinnedStore.getSelectedCoinIds()) // Saves its answer.
        val shown = post(missingCharts())
        lastPost = elapsed()
        val live = shown?.coins.orEmpty().mapNotNull { livePriceOf(it)?.first }
        if (live.isNotEmpty()) onLivePrices(live)
    }

    private fun prices(): CachedCoins? =
        savedPricesOf(pinnedStore.getSelectedCoinIds(), caches.mapNotNull { it.load() }, live = ::livePriceOf)

    private fun livePriceOf(coin: CryptoCoin): Pair<CryptoCoin, Long>? {
        val rate = if (coin.currency == PriceCurrency.USD) 1.0 else usdRate?.takeIf { it.first == coin.currency }?.second
        return feed.market.value.priceOf(coin, now(), rate ?: return null)
    }

    private fun isIncomplete(prices: CachedCoins) =
        needsProviders(prices) || prices.coins.any { it.priceHistory24h.isEmpty() && it.id !in chartsAsked }

    /** Whether a pinned coin is missing, too old or in another currency; one with a live price is none of these. */
    private fun needsProviders(prices: CachedCoins?): Boolean =
        prices == null || prices.coins.size < pinnedStore.getSelectedCoinIds().size ||
            prices.coins.any { it.currency != currency() } ||
            now() - prices.savedAtMillis !in 0 until AppConfig.LivePrices.PROVIDER_PRICE_AGE_MS

    private suspend fun missingCharts(): Map<String, List<Double>> {
        if (!AppConfig.Notifications.SHOW_CHART) return emptyMap()
        val without = prices()?.coins.orEmpty().filter { it.priceHistory24h.isEmpty() && chartsAsked.add(it.id) }
        return if (without.isEmpty()) emptyMap() else repository.fetchHistories(without)
    }

    /** Shows the best prices known now, and saves them for the widget and for when the phone restarts. */
    private suspend fun post(charts: Map<String, List<Double>> = emptyMap()): CachedCoins? {
        val prices = prices()?.let { it.copy(coins = it.coins.map { coin -> coin.withChart(charts[coin.id]) }) } ?: return null
        pinnedCache.save(prices.coins, prices.savedAtMillis)
        // Read again: a coin may have been unpinned meanwhile.
        if (notifier.canNotify()) notifier.showAndWait(prices.coins, pinnedStore.getSelectedCoinIds(), prices.savedAtMillis)
        widget.updateAndWait()
        return prices
    }

    private fun CryptoCoin.withChart(chart: List<Double>?) =
        if (priceHistory24h.isEmpty() && chart != null) copy(priceHistory24h = chart) else this
}
