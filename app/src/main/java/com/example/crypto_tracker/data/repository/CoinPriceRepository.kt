package com.example.crypto_tracker.data.repository

import android.util.Log
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.UnknownHostException

/** Current price per coin id and currency. */
typealias CoinPrices = Map<String, Map<PriceCurrency, Double>>

/** Prices of chosen coins, whether or not they are in the ranking on screen. */
fun interface CoinPriceSource {
    /** Coins without a known price are missing from the answer. */
    suspend fun pricesOf(coinIds: Set<String>, currencies: Set<PriceCurrency>): Result<CoinPrices>
}

/**
 * One request for all coins and currencies, sharing the limits of [CryptoRepository] through [state].
 * The fallback provider cannot be asked by CoinGecko id, so it only knows the coins of its own ranking.
 */
class CoinPriceRepository(
    private val http: HttpGet = RetryingGet(UrlConnectionGet),
    private val state: FetchState = FetchState.shared,
    private val log: (String, Throwable) -> Unit = { message, error -> Log.w("CoinPriceRepository", message, error) }
) : CoinPriceSource {

    override suspend fun pricesOf(coinIds: Set<String>, currencies: Set<PriceCurrency>): Result<CoinPrices> =
        withContext(Dispatchers.IO) {
            state.mutex.withLock {
                val first = ask(state.primary) {
                    CoinParser.pricesById(http.get(AppConfig.Network.coinGeckoPricesUrl(coinIds, currencies)), currencies)
                }
                if (first.isSuccess) first else ask(state.fallback) { fallbackPrices(currencies).filterKeys { it in coinIds } }
            }
        }

    private fun fallbackPrices(currencies: Set<PriceCurrency>): CoinPrices {
        val json = http.get(AppConfig.Network.coinPaprikaTopCoinsUrl(*currencies.toTypedArray()))
        val prices = HashMap<String, MutableMap<PriceCurrency, Double>>()
        for (currency in currencies) {
            for (coin in CoinParser.fromCoinPaprika(json, currency)) {
                prices.getOrPut(coin.id) { HashMap() }[currency] = coin.currentPrice
            }
        }
        return prices
    }

    private fun ask(guard: ProviderGuard, fetch: () -> CoinPrices): Result<CoinPrices> {
        if (!guard.canRequest()) return Result.failure(IOException("Provider is cooling down after errors"))
        return try {
            Result.success(fetch()).also { guard.recordSuccess() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No network at all says nothing about the provider, so it is not penalised.
            if (e !is UnknownHostException) guard.recordFailure((e as? HttpStatusException)?.retryAfterMs)
            log("Price request failed", e)
            Result.failure(e)
        }
    }
}
