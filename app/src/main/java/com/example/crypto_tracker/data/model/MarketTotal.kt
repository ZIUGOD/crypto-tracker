package com.example.crypto_tracker.data.model

import com.example.crypto_tracker.config.AppConfig

/** What the biggest coins are worth together and how much that changed in 24 hours, in percent. */
data class MarketTotal(val value: Double, val change24h: Double, val currency: PriceCurrency)

/** Added up from the list the app already has, so it costs no request. Null while no market value is known. */
internal fun marketTotalOf(coins: List<CryptoCoin>): MarketTotal? {
    val biggest = coins.filter { (it.marketCap ?: 0.0) > 0 }
        .sortedByDescending { it.marketCap }
        .take(AppConfig.Market.TOP_COINS_COUNT)
    if (biggest.isEmpty()) return null
    val now = biggest.sumOf { it.marketCap ?: 0.0 }
    // A coin that lost everything has no yesterday to work out.
    val before = biggest.sumOf { (it.marketCap ?: 0.0) / (1 + it.priceChangePercentage24h.coerceAtLeast(-99.0) / 100) }
    return MarketTotal(now, (now / before - 1) * 100, biggest.first().currency)
}
