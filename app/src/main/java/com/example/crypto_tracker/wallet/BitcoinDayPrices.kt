package com.example.crypto_tracker.wallet

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.repository.HttpGet
import com.example.crypto_tracker.data.repository.RetryingGet
import com.example.crypto_tracker.data.repository.UrlConnectionGet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** Finds what one bitcoin was worth on the day of each purchase. */
fun interface DayPrices {
    /**
     * [entries] with the prices that could be found; without a connection, as they were. [onProgress] is told which
     * currency is being looked up, from 1, and how many there are; not called when nothing is missing.
     */
    suspend fun fill(entries: List<WalletEntry>, onProgress: (current: Int, total: Int) -> Unit): List<WalletEntry>
}

/**
 * Daily prices from Binance's public market data, which needs no key and goes back years (CoinGecko's free history
 * ends after 365 days). Only the first day is sent, never an amount. Tether is taken as a dollar.
 */
class BinanceDayPrices(
    private val http: HttpGet = RetryingGet(UrlConnectionGet),
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : DayPrices {
    override suspend fun fill(
        entries: List<WalletEntry>,
        onProgress: (current: Int, total: Int) -> Unit
    ): List<WalletEntry> = withContext(dispatcher) {
        val missing = entries.filter { it.msat > 0 && it.dayPrices.size < PriceCurrency.entries.size }
        if (missing.isEmpty()) return@withContext entries
        val first = missing.minOf { dayOf(it.atMillis) }
        val last = missing.maxOf { dayOf(it.atMillis) }
        val found = PriceCurrency.entries.associateWith { currency ->
            onProgress(currency.ordinal + 1, PriceCurrency.entries.size)
            try {
                closes(currency, first, last)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyMap() // The other currencies may still work; the next import asks again.
            }
        }
        entries.map { entry ->
            if (entry !in missing) return@map entry
            val day = found.mapNotNull { (currency, prices) -> prices[dayOf(entry.atMillis)]?.let { currency to it } }
            entry.copy(dayPrices = entry.dayPrices + day)
        }
    }

    private suspend fun closes(currency: PriceCurrency, first: Long, last: Long): Map<Long, Double> {
        val prices = mutableMapOf<Long, Double>()
        var from = first
        while (from <= last) {
            currentCoroutineContext().ensureActive()
            val page = JSONArray(http.get(AppConfig.Wallet.dayPricesUrl(currency, from * DAY_MS)))
            if (page.length() == 0) break
            for (i in 0 until page.length()) {
                val candle = page.getJSONArray(i)
                val close = candle.getString(CLOSE).toDouble()
                if (close.isFinite() && close > 0) prices[dayOf(candle.getLong(0))] = close
            }
            from = maxOf(from, dayOf(page.getJSONArray(page.length() - 1).getLong(0))) + 1
        }
        return prices
    }

    private fun dayOf(millis: Long) = Math.floorDiv(millis, DAY_MS)

    private companion object {
        const val DAY_MS = 86_400_000L
        const val CLOSE = 4
    }
}
