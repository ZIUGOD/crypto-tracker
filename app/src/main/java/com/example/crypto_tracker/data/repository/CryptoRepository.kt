package com.example.crypto_tracker.data.repository

import android.os.SystemClock
import android.util.Log
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.InMemoryUsdRateStore
import com.example.crypto_tracker.data.cache.UsdRate
import com.example.crypto_tracker.data.cache.UsdRateStore
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.LongHistory
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.model.sortedByRank
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.UnknownHostException

/**
 * Contract for the market data source. Depend on this interface (not [CryptoRepository]) so the
 * data layer can be faked in tests or swapped for another provider.
 */
interface ICryptoRepository {
    /**
     * The market ranking. The coins of [focus] (pinned, or open on screen) also bring their price history, and are in
     * the answer even when they are not in the ranking, as long as their provider answers.
     */
    suspend fun fetchTopCryptos(focus: Set<String> = emptySet()): Result<List<CryptoCoin>>

    /** Only these coins, with their price history: a far smaller request, for the background. */
    suspend fun fetchCoins(coinIds: Set<String>): Result<List<CryptoCoin>> =
        fetchTopCryptos(coinIds).map { coins -> coins.filter { it.id in coinIds } }

    /**
     * Price histories of [coins] by id, each in its coin's currency, all from one request at most. Empty for a coin the
     * provider has no history of; a coin that is missing could not be asked for now.
     */
    suspend fun fetchHistories(coins: List<CryptoCoin>): Map<String, List<Double>> = emptyMap()

    /** Prices of the last weeks of [coin], in its currency, or null when they could not be had now. */
    suspend fun fetchLongHistory(coin: CryptoCoin): LongHistory? = null

    /**
     * What a dollar is worth in [currency] for the provider of the prices, or null when no recent rate is known. A
     * price converted with it can be compared with the others.
     */
    suspend fun fetchUsdRate(currency: PriceCurrency): Double? = null
}

internal class FetchedCoins(val coins: List<CryptoCoin>, val at: Long)

/** A price history as the provider sends it, in dollars. */
internal class FetchedHistory(val usdPrices: List<Double>, val at: Long)

/** Process-wide request state, shared by every [CryptoRepository] (screen and background worker). */
class FetchState(val clock: () -> Long) {
    internal val mutex = Mutex()
    internal val primary = ProviderGuard(clock)
    internal val fallback = ProviderGuard(clock)
    internal val usdRates = ProviderGuard(clock)

    /** Apart from [primary]: a refused chart must not send the whole list to the fallback provider. */
    internal val histories = ProviderGuard(clock)

    /** Last good list of each currency, so switching back and forth does not repeat requests. */
    internal val last = HashMap<PriceCurrency, FetchedCoins>()

    /** Last answer about coins outside that list. */
    internal val lastOutside = HashMap<PriceCurrency, FetchedCoins>()

    /** Histories by coin id, in dollars whatever the currency of the prices. */
    internal val historyOf = HashMap<String, FetchedHistory>()

    /** Long histories by coin id and currency, with the moment they came. */
    internal val longHistoryOf = HashMap<Pair<String, PriceCurrency>, Pair<LongHistory, Long>>()

    companion object {
        /** This clock also counts while the phone sleeps; one that stops would take hours-old prices for new ones. */
        val shared = FetchState(SystemClock::elapsedRealtime)
    }
}

/**
 * Fetches market data from CoinGecko and falls back to CoinPaprika when the primary provider is
 * rate-limited, unavailable or unreachable.
 *
 * Excessive-request protection (limits in [AppConfig.RateLimit]):
 * - one request at a time; callers that arrive while another is running wait and share its result;
 * - a fetch made less than `MIN_FETCH_INTERVAL_MS` after the last good one returns that result;
 * - a provider that fails (HTTP 429/5xx, timeout, bad payload) is skipped for a growing time;
 * - a price history is reused for `PRICE_HISTORY_INTERVAL_MS`.
 *
 * @param currency Read on every fetch, so a new choice applies to the next one.
 * @param saved The last list saved, which completes the one of the fallback provider.
 */
class CryptoRepository(
    private val http: HttpGet = RetryingGet(UrlConnectionGet),
    private val state: FetchState = FetchState.shared,
    private val currency: () -> PriceCurrency = { PriceCurrency.Default },
    private val rateStore: UsdRateStore = InMemoryUsdRateStore(),
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val saved: () -> CachedCoins? = { null },
    private val log: (String, Throwable) -> Unit = { message, error -> Log.w(TAG, message, error) }
) : ICryptoRepository {

    private companion object {
        const val TAG = "CryptoRepository"
    }

    private class Provider(
        val name: String,
        val guard: ProviderGuard,
        val url: (PriceCurrency) -> String,
        val parse: (String, PriceCurrency) -> List<CryptoCoin>
    )

    private val primaryProvider =
        Provider("CoinGecko", state.primary, { AppConfig.Network.coinGeckoTopCoinsUrl(it) }, CoinParser::fromCoinGecko)
    private val fallbackProvider =
        Provider("CoinPaprika", state.fallback, { AppConfig.Network.coinPaprikaTopCoinsUrl(it) }, CoinParser::fromCoinPaprika)

    override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> = withContext(Dispatchers.IO) {
        state.mutex.withLock {
            val currency = currency()
            val ranking = recent(state.last[currency])?.let { Result.success(it) }
                ?: fetchFromProviders(currency, focus).onSuccess { state.last[currency] = FetchedCoins(it, state.clock()) }
            ranking.map { coins ->
                // One with an old price is asked for again, like those that are not in the ranking.
                val outside = outsideCoins(currency, focus, coins.filter { it.priceAtMillis == null })
                val renewed = outside.mapTo(HashSet()) { it.id }
                withHistory(currency, coins.filterNot { it.id in renewed } + outside)
            }
        }
    }

    override suspend fun fetchCoins(coinIds: Set<String>): Result<List<CryptoCoin>> = withContext(Dispatchers.IO) {
        state.mutex.withLock {
            val currency = currency()
            var coins = Result.failure<List<CryptoCoin>>(IOException("CoinGecko is cooling down after errors"))
            if (state.primary.canRequest()) coins = guarded(state.primary, "CoinGecko") { requestCoins(coinIds, currency) }
            // The fallback cannot be asked for single coins.
            if (coins.isFailure) {
                val listed = fetchFrom(fallbackProvider, currency)?.getOrNull()?.filter { it.id in coinIds }
                if (!listed.isNullOrEmpty()) coins = Result.success(listed)
            }
            coins.map { withHistory(currency, it) }
        }
    }

    override suspend fun fetchHistories(coins: List<CryptoCoin>): Map<String, List<Double>> = withContext(Dispatchers.IO) {
        state.mutex.withLock {
            val wanted = coins.filterNot { hasRecentHistory(it.id) }
            if (wanted.isNotEmpty() && state.histories.canRequest()) {
                guarded(state.histories, "Price histories") {
                    requestCoins(wanted.mapTo(LinkedHashSet()) { it.id }, wanted.first().currency)
                }
            }
            coins.filter { isHistoryYoungerThan(AppConfig.Market.PRICE_HISTORY_MAX_AGE_MS, it.id) }
                .groupBy { it.currency }
                .flatMap { (currency, known) -> withHistory(currency, known) }
                // Known in dollars but not convertible now: missing, not without a history.
                .filter { it.priceHistory24h.isNotEmpty() || state.historyOf.getValue(it.id).usdPrices.isEmpty() }
                .associate { it.id to it.priceHistory24h }
        }
    }

    override suspend fun fetchLongHistory(coin: CryptoCoin): LongHistory? = withContext(Dispatchers.IO) {
        state.mutex.withLock {
            val key = coin.id to coin.currency
            fun known(ageMs: Long) = state.longHistoryOf[key]?.takeIf { state.clock() - it.second in 0 until ageMs }?.first
            known(AppConfig.Market.PRICE_HISTORY_INTERVAL_MS)?.let { return@withLock it }
            if (state.histories.canRequest()) {
                guarded(state.histories, "Long history") {
                    CoinParser.longHistory(http.get(AppConfig.Network.coinGeckoLongHistoryUrl(coin.id, coin.currency)), coin.currency)
                }.onSuccess { state.longHistoryOf[key] = it to state.clock() }
            }
            known(AppConfig.Market.PRICE_HISTORY_MAX_AGE_MS)
        }
    }

    override suspend fun fetchUsdRate(currency: PriceCurrency): Double? {
        if (currency == PriceCurrency.USD) return 1.0
        return withContext(Dispatchers.IO) {
            state.mutex.withLock {
                usdRate(currency) // Saves a new one when it is time.
                rateStore.load(currency)
                    ?.takeIf { wallClock() - it.fetchedAtMillis in 0 until AppConfig.RateLimit.USD_RATE_MAX_AGE_MS }
                    ?.value
            }
        }
    }

    /**
     * Coins of [focus] that are not in [ranking]. The same request also renews the histories of the others, so a
     * refresh is at most two requests. Without an answer there is no price: an old one would pass for the current.
     */
    private fun outsideCoins(currency: PriceCurrency, focus: Set<String>, ranking: List<CryptoCoin>): List<CryptoCoin> {
        val outside = focus - ranking.mapTo(HashSet()) { it.id }
        val known = recent(state.lastOutside[currency]).orEmpty().filter { it.id in outside }
        val unknown = outside - known.mapTo(HashSet()) { it.id }
        val wanted = unknown + focus.filterNot(::hasRecentHistory)
        if (wanted.isEmpty() || !state.histories.canRequest()) return known
        val answer = guarded(state.histories, "Coins in focus") { requestCoins(wanted, currency) }.getOrNull() ?: return known
        val found = known + answer.filter { it.id in unknown }
        if (unknown.isNotEmpty()) state.lastOutside[currency] = FetchedCoins(found, state.clock())
        return found
    }

    /** Asks CoinGecko for these coins and keeps their histories, also the empty ones, so they are not asked again. */
    private fun requestCoins(coinIds: Set<String>, currency: PriceCurrency): List<CryptoCoin> {
        val coins = CoinParser.fromCoinGecko(http.get(AppConfig.Network.coinGeckoCoinsUrl(coinIds, currency)), currency)
        val histories = coins.associate { it.id to it.priceHistory24h }
        coinIds.forEach { state.historyOf[it] = FetchedHistory(histories[it].orEmpty(), state.clock()) }
        return coins.map { it.copy(priceHistory24h = emptyList()) } // In dollars; withHistory gives them back converted.
    }

    private fun hasRecentHistory(coinId: String): Boolean =
        !AppConfig.Market.SHOW_PRICE_CHART || isHistoryYoungerThan(AppConfig.Market.PRICE_HISTORY_INTERVAL_MS, coinId)

    private fun isHistoryYoungerThan(ageMs: Long, coinId: String): Boolean {
        val at = state.historyOf[coinId]?.at ?: return false
        return state.clock() - at in 0 until ageMs
    }

    private fun recent(fetched: FetchedCoins?): List<CryptoCoin>? =
        fetched?.coins?.takeIf { state.clock() - fetched.at in 0 until AppConfig.RateLimit.MIN_FETCH_INTERVAL_MS }

    private fun fetchFromProviders(currency: PriceCurrency, focus: Set<String>): Result<List<CryptoCoin>> {
        val first = fetchFrom(primaryProvider, currency)
        if (first?.isSuccess == true) return first
        return fetchFrom(fallbackProvider, currency)?.map { completed(it, currency, focus) } ?: first
            ?: Result.failure(IOException("All providers are cooling down after errors"))
    }

    /**
     * The list the user had, with the prices of the fallback provider. The coins it does not know keep their last price,
     * with its time, instead of vanishing. Without a recent list in this currency [fetched] stays as it is.
     */
    private fun completed(fetched: List<CryptoCoin>, currency: PriceCurrency, focus: Set<String>): List<CryptoCoin> {
        val list = saved() ?: return fetched
        val now = wallClock()
        fun isUsable(at: Long) = now - at in 0 until AppConfig.RateLimit.MISSING_PRICE_MAX_AGE_MS
        val known = list.coins.filter { it.currency == currency }
        if (known.isEmpty() || !isUsable(list.savedAtMillis)) return fetched
        val fresh = fetched.associateBy { it.id }
        val knownIds = known.mapTo(HashSet()) { it.id }
        return known.mapNotNull { coin ->
            val at = coin.priceAtMillis ?: list.savedAtMillis
            // The ranks of the two providers differ, and mixed they would repeat.
            fresh[coin.id]?.copy(rank = coin.rank, name = coin.name, symbol = coin.symbol, imageUrl = coin.imageUrl)
                ?: coin.takeIf { isUsable(at) }?.copy(priceAtMillis = at)
        } + fetched.filter { it.id in focus && it.id !in knownIds }
    }

    /** Null while the provider is left alone after a failure. */
    private fun fetchFrom(provider: Provider, currency: PriceCurrency): Result<List<CryptoCoin>>? {
        if (!provider.guard.canRequest()) return null
        return guarded(provider.guard, provider.name) {
            provider.parse(http.get(provider.url(currency)), currency)
                .ifEmpty { throw IOException("${provider.name} returned no coins") }
        }
    }

    /** Runs [request] and tells [guard] how it went. */
    private fun <T> guarded(guard: ProviderGuard, name: String, request: () -> T): Result<T> =
        try {
            Result.success(request()).also { guard.recordSuccess() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No network at all says nothing about the provider, so it is not penalised.
            if (e !is UnknownHostException) guard.recordFailure((e as? HttpStatusException)?.retryAfterMs)
            log("$name failed", e)
            Result.failure(e)
        }

    /** Adds the histories known so far, converted. Without a rate there is no chart, rather than one in the wrong currency. */
    private fun withHistory(currency: PriceCurrency, coins: List<CryptoCoin>): List<CryptoCoin> {
        val histories = coins.map { it.id }
            .filter { isHistoryYoungerThan(AppConfig.Market.PRICE_HISTORY_MAX_AGE_MS, it) }
            .associateWith { state.historyOf.getValue(it).usdPrices }
            .filterValues { it.isNotEmpty() }
        val rate = if (currency == PriceCurrency.USD || histories.isEmpty()) 1.0 else usdRate(currency)
        return coins.map { coin ->
            val usdPrices = histories[coin.id].orEmpty()
            coin.copy(priceHistory24h = if (rate == null) emptyList() else convertedHistory(usdPrices, rate, coin.currentPrice))
        }.sortedByRank()
    }

    /** The saved rate while it is recent, otherwise a new one; the old one still serves if that fails. */
    private fun usdRate(currency: PriceCurrency): Double? {
        val saved = rateStore.load(currency)
        val now = wallClock()
        if (saved != null && now - saved.fetchedAtMillis in 0 until AppConfig.RateLimit.USD_RATE_INTERVAL_MS) return saved.value
        if (!state.usdRates.canRequest()) return saved?.value
        return guarded(state.usdRates, "Dollar rate") {
            CoinParser.usdRate(http.get(AppConfig.Network.coinGeckoUsdRateUrl(currency)), currency)
        }.onSuccess { rateStore.save(currency, UsdRate(it, now)) }.getOrNull() ?: saved?.value
    }
}
