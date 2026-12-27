package com.example.crypto_tracker.notification

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.sortedByRank

/**
 * The [wanted] coins by rank, for the notification or the widget, each from the newest saved list that has it: a coin pinned a moment ago is only in the
 * list of the app, and the others may be newer in the list of the background job. The one time shown is that of the
 * oldest price used, so no price passes for newer than it is. Null when there is nothing to show.
 *
 * @param max The best ranked are kept.
 * @param live A newer price of a coin and its time, if there is one.
 */
internal fun savedPricesOf(
    wanted: Set<String>,
    saved: List<CachedCoins>,
    max: Int = AppConfig.Notifications.MAX_NOTIFIED_COINS,
    live: (CryptoCoin) -> Pair<CryptoCoin, Long>? = { null }
): CachedCoins? {
    val newestFirst = saved.sortedByDescending { it.savedAtMillis }
    val found = wanted.mapNotNull { id ->
        val known = newestFirst.mapNotNull { list -> list.coins.find { it.id == id }?.let { it to (it.priceAtMillis ?: list.savedAtMillis) } }
            .sortedByDescending { it.second }
        val (coin, at) = known.firstOrNull() ?: return@mapNotNull null
        // The newest list may come without the chart that an older one has.
        val chart = known.firstOrNull { (other, _) -> other.currency == coin.currency && other.priceHistory24h.isNotEmpty() }
        coin.copy(priceHistory24h = chart?.first?.priceHistory24h.orEmpty(), priceAtMillis = null) to at
    }
    // Right after the currency changes, a list may still be in the old one.
    val currency = found.maxByOrNull { it.second }?.first?.currency ?: return null
    val shown = found.filter { it.first.currency == currency }.map { live(it.first) ?: it }
    return CachedCoins(
        coins = shown.map { it.first }.sortedByRank().take(max),
        savedAtMillis = shown.minOf { it.second }
    )
}
