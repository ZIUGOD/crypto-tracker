package com.example.crypto_tracker.data.repository

import android.os.SystemClock
import android.util.Log
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.InMemoryUsdRateStore
import com.example.crypto_tracker.data.cache.UsdRate
import com.example.crypto_tracker.data.cache.UsdRateStore
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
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
    suspend fun fetchTopCryptos(): Result<List<CryptoCoin>>
}

internal class FetchedCoins(val coins: List<CryptoCoin>, val at: Long)

/** Process-wide request state, shared by every [CryptoRepository] (screen and background worker). */
class FetchState(val clock: () -> Long) {
    internal val mutex = Mutex()
    internal val primary = ProviderGuard(clock)
    internal val fallback = ProviderGuard(clock)
    internal val usdRates = ProviderGuard(clock)

    /** Last good list of each currency, so switching back and forth does not repeat requests. */
    internal val last = HashMap<PriceCurrency, FetchedCoins>()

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
 * - a provider that fails (HTTP 429/5xx, timeout, bad payload) is skipped for a growing time.
 *
 * @param currency Read on every fetch, so a new choice applies to the next one.
 */
class CryptoRepository(
    private val http: HttpGet = UrlConnectionGet,
    private val state: FetchState = FetchState.shared,
    private val currency: () -> PriceCurrency = { PriceCurrency.Default },
    private val rateStore: UsdRateStore = InMemoryUsdRateStore(),
    private val wallClock: () -> Long = System::currentTimeMillis,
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

    private val providers = listOf(
        Provider("CoinGecko", state.primary, { AppConfig.Network.coinGeckoTopCoinsUrl(it) }, CoinParser::fromCoinGecko),
        Provider("CoinPaprika", state.fallback, { AppConfig.Network.coinPaprikaTopCoinsUrl(it) }, CoinParser::fromCoinPaprika)
    )

    override suspend fun fetchTopCryptos(): Result<List<CryptoCoin>> = withContext(Dispatchers.IO) {
        state.mutex.withLock {
            val currency = currency()
            recentCoins(currency)?.let { return@withLock Result.success(it) }
            fetchFromProviders(currency)
                .map { withHistoryIn(currency, it) }
                .onSuccess { state.last[currency] = FetchedCoins(it, state.clock()) }
        }
    }

    private fun recentCoins(currency: PriceCurrency): List<CryptoCoin>? {
        val last = state.last[currency] ?: return null
        val age = state.clock() - last.at
        return last.coins.takeIf { age >= 0 && age < AppConfig.RateLimit.MIN_FETCH_INTERVAL_MS }
    }

    private fun fetchFromProviders(currency: PriceCurrency): Result<List<CryptoCoin>> {
        var failure: Throwable = IOException("All providers are cooling down after errors")
        for (provider in providers) {
            if (!provider.guard.canRequest()) continue
            try {
                val coins = provider.parse(http.get(provider.url(currency)), currency)
                if (coins.isEmpty()) throw IOException("${provider.name} returned no coins")
                provider.guard.recordSuccess()
                return Result.success(coins)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No network at all says nothing about the provider, so it is not penalised.
                if (e !is UnknownHostException) {
                    provider.guard.recordFailure((e as? HttpStatusException)?.retryAfterMs)
                }
                log("${provider.name} failed", e)
                failure = e
            }
        }
        return Result.failure(failure)
    }

    /** Converts the dollar price history. Without a rate there is no chart, rather than one in the wrong currency. */
    private fun withHistoryIn(currency: PriceCurrency, coins: List<CryptoCoin>): List<CryptoCoin> {
        if (currency == PriceCurrency.USD || coins.all { it.priceHistory24h.isEmpty() }) return coins
        val rate = usdRate(currency)
        return coins.map { coin ->
            val history = if (rate == null) emptyList() else convertedHistory(coin.priceHistory24h, rate, coin.currentPrice)
            coin.copy(priceHistory24h = history)
        }
    }

    /** The saved rate while it is recent, otherwise a new one; the old one still serves if that fails. */
    private fun usdRate(currency: PriceCurrency): Double? {
        val saved = rateStore.load(currency)
        val now = wallClock()
        if (saved != null && now - saved.fetchedAtMillis in 0 until AppConfig.RateLimit.USD_RATE_INTERVAL_MS) return saved.value
        if (state.usdRates.canRequest()) {
            try {
                val rate = CoinParser.usdRate(http.get(AppConfig.Network.coinGeckoUsdRateUrl(currency)), currency)
                rateStore.save(currency, UsdRate(rate, now))
                state.usdRates.recordSuccess()
                return rate
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e !is UnknownHostException) {
                    state.usdRates.recordFailure((e as? HttpStatusException)?.retryAfterMs)
                }
                log("Dollar rate failed", e)
            }
        }
        return saved?.value
    }
}
