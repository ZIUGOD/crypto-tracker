package com.example.crypto_tracker.ui.home

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.LongHistory
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.repository.ICryptoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The 7 and 30 day chart of a coin. */
sealed interface LongChart {
    data object Loading : LongChart
    data class Ready(val history: LongHistory) : LongChart
    data object Failed : LongChart
}

/**
 * Decides when the price charts of the Home screen are asked for: the list comes without them.
 *
 * @param shownCoins The list as the user sees it, in order.
 * @param listedCoin A coin of the list, also when the user does not see it now.
 * @param onHistories Told the histories that came, by coin id, and their currency.
 */
internal class CoinCharts(
    private val repository: ICryptoRepository,
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val shownCoins: () -> List<CryptoCoin>,
    private val listedCoin: (String) -> CryptoCoin?,
    private val onHistories: (PriceCurrency, Map<String, List<Double>>) -> Unit
) {
    private val _loadingId = MutableStateFlow<String?>(null)

    /** The open coin whose chart is on its way. */
    val loadingId: StateFlow<String?> = _loadingId.asStateFlow()

    private val _long = MutableStateFlow<Map<String, LongChart>>(emptyMap())

    /** The longer charts asked for in this session, by coin id. */
    val long: StateFlow<Map<String, LongChart>> = _long.asStateFlow()

    private var openJob: Job? = null

    /** Coins on screen and the next ones, once the list rests. */
    private val inView = MutableStateFlow<List<String>>(emptyList())
    private var nextPageAt = 0L

    /** Coins the provider has no history of; asking again would bring nothing. */
    private val withoutChart = HashSet<String>()

    fun isMissing(coinId: String) = AppConfig.Market.SHOW_PRICE_CHART && coinId !in withoutChart &&
        listedCoin(coinId)?.priceHistory24h?.isEmpty() == true

    /** Asks for the chart of the coin that was just opened, together with its neighbours'. Null: the open one was closed. */
    fun onCoinOpened(coinId: String?) {
        openJob?.cancel()
        _loadingId.value = null
        if (coinId != null) openJob = scope.launch { loadOpened(coinId) }
    }

    private suspend fun loadOpened(coinId: String) {
        if (!isMissing(coinId)) return
        _loadingId.value = coinId
        delay(AppConfig.Market.PRICE_HISTORY_DELAY_MS)
        for (wait in AppConfig.Market.PRICE_HISTORY_RETRY_DELAYS_MS + null) {
            // It may have come meanwhile, with the page on screen or a refresh of the list.
            if (!isMissing(coinId) || load(coinId) || wait == null) break
            delay(wait)
        }
        _loadingId.value = null
    }

    /** What the user has in view, first to last. */
    fun onCoinsShown(coinIds: List<String>) {
        inView.value = coinIds
    }

    /** Asks for the charts of the coins in view, a page at a time, until cancelled. */
    suspend fun followShownCoins() = inView.collectLatest { shown ->
        delay(AppConfig.Market.PRICE_HISTORY_REST_MS)
        val first = shown.firstOrNull(::isMissing) ?: return@collectLatest
        delay((nextPageAt - now()).coerceIn(0, AppConfig.Market.PRICE_HISTORY_PAGE_INTERVAL_MS))
        nextPageAt = now() + AppConfig.Market.PRICE_HISTORY_PAGE_INTERVAL_MS
        // On its own: scrolling on must not throw away an answer that is already on its way.
        scope.launch { load(first) }
    }

    /**
     * One request for [coinId] and the coins after it in the list, those without a chart only.
     *
     * @return whether there is an answer about [coinId], even if it is that the coin has no history.
     */
    suspend fun load(coinId: String): Boolean {
        val coins = pageFrom(coinId)
        if (coins.isEmpty()) return false
        val histories = repository.fetchHistories(coins)
        withoutChart += histories.filterValues { it.isEmpty() }.keys
        onHistories(coins.first().currency, histories.filterValues { it.isNotEmpty() })
        return coinId in histories
    }

    private fun pageFrom(coinId: String): List<CryptoCoin> =
        shownCoins().dropWhile { it.id != coinId }
            .ifEmpty { listOfNotNull(listedCoin(coinId)) }
            .filter { isMissing(it.id) }
            .take(AppConfig.Market.PRICE_HISTORY_PAGE_SIZE)

    /** More than a day of [coin]. What is known stays on screen while it is renewed. */
    fun loadLong(coin: CryptoCoin) {
        val shown = _long.value[coin.id]
        if (shown == LongChart.Loading) return
        val known = (shown as? LongChart.Ready)?.takeIf { it.history.currency == coin.currency }
        if (known == null) _long.update { it + (coin.id to LongChart.Loading) }
        scope.launch {
            val history = repository.fetchLongHistory(coin)
            _long.update { it + (coin.id to (history?.let(LongChart::Ready) ?: known ?: LongChart.Failed)) }
        }
    }
}
