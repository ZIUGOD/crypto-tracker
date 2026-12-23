package com.example.crypto_tracker.notification

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatPrice
import java.util.Locale

/** Body of a coin's line in the notification, e.g. "$60,000.50 (+2.5%)". Pure, so it can be unit-tested. */
fun notificationPriceText(coin: CryptoCoin, locale: Locale = Locale.US): String {
    val sign = if (coin.priceChangePercentage24h >= 0) "+" else ""
    val price = formatPrice(coin.currentPrice, coin.currency, locale)
    val change = String.format(locale, "%,.1f", coin.priceChangePercentage24h)
    return "$price ($sign$change%)"
}

/**
 * What the single price notification shows. Collapsed it stays short: [title] is the first coin only
 * ("BTC $60,000.50") and [hiddenCount] says how many more are inside. [lines] are the expanded rows,
 * one per coin ("Bitcoin: $60,000.50 (+2.5%)").
 */
data class NotificationSummary(val title: String, val lines: List<String>, val hiddenCount: Int)

fun notificationSummary(coins: List<CryptoCoin>, locale: Locale = Locale.US): NotificationSummary {
    val first = coins.first()
    return NotificationSummary(
        title = "${first.symbol} ${formatPrice(first.currentPrice, first.currency, locale)}",
        lines = coins.map { "${it.name}: ${notificationPriceText(it, locale)}" },
        hiddenCount = coins.size - 1
    )
}
