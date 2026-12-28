package com.example.crypto_tracker.data.model

import com.example.crypto_tracker.config.AppConfig

/**
 * How the coins the user [chose] did over the last 30 days: from -1 (fell a lot) through 0 (stood still) to 1 (rose a
 * lot). Every coin counts the same, whatever its price. Without any chosen coin the first of the ranking speaks for the
 * market. Null while no 30-day change is known.
 */
internal fun marketMoodOf(coins: List<CryptoCoin>, chosen: Set<String>): Double? {
    val known = coins.filter { it.priceChangePercentage30d?.isFinite() == true }
    val counted = known.filter { it.id in chosen }.ifEmpty { known.filter { it.rank > 0 }.sortedBy { it.rank }.take(1) }
    if (counted.isEmpty()) return null
    return (counted.mapNotNull { it.priceChangePercentage30d }.average() / AppConfig.Effects.FULL_MOOD_PERCENT).coerceIn(-1.0, 1.0)
}
