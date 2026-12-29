package com.example.crypto_tracker.data.model

import com.example.crypto_tracker.config.AppConfig

/**
 * What the biggest coins are worth together and how much that changed in 24 hours, in percent.
 *
 * @property trend That value hour by hour until now, or empty while too few of the coins have their prices of the day.
 */
data class MarketTotal(
    val value: Double,
    val change24h: Double,
    val currency: PriceCurrency,
    val trend: List<Double> = emptyList()
)

/** Added up from the list the app already has, so it costs no request. Null while no market value is known. */
internal fun marketTotalOf(coins: List<CryptoCoin>): MarketTotal? {
    val biggest = coins.filter { (it.marketCap ?: 0.0) > 0 }
        .sortedByDescending { it.marketCap }
        .take(AppConfig.Market.LISTED_COINS_COUNT)
    if (biggest.isEmpty()) return null
    val now = biggest.sumOf { it.marketCap ?: 0.0 }
    // A coin that lost everything has no yesterday to work out.
    val before = biggest.sumOf(::marketCapBefore)
    return MarketTotal(now, (now / before - 1) * 100, biggest.first().currency, trendOf(biggest, now))
}

private fun marketCapBefore(coin: CryptoCoin): Double =
    (coin.marketCap ?: 0.0) / (1 + coin.priceChangePercentage24h.coerceAtLeast(-99.0) / 100)

/**
 * The coins on screen have their prices of the day, and those are nearly all of the value. The small ones left go
 * straight from yesterday's value to today's, so the line rises or falls by the same change that is written.
 */
private fun trendOf(biggest: List<CryptoCoin>, now: Double): List<Double> {
    val hours = biggest.maxOf { it.priceHistory24h.size }
    val (known, others) = biggest.partition { it.priceHistory24h.size == hours && it.currentPrice > 0 }
    if (hours == 0 || known.sumOf { it.marketCap ?: 0.0 } < now * AppConfig.Market.TOTAL_TREND_MIN_SHARE) return emptyList()
    val othersBefore = others.sumOf(::marketCapBefore)
    val othersNow = others.sumOf { it.marketCap ?: 0.0 }
    return List(hours) { hour ->
        known.sumOf { (it.marketCap ?: 0.0) * it.priceHistory24h[hour] / it.currentPrice } +
            othersBefore + (othersNow - othersBefore) * hour / hours
    } + now
}
