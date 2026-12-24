package com.example.crypto_tracker.notification

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.formatShortPrice
import com.example.crypto_tracker.format.roundedChange
import java.util.Locale

/** One coin as written in the price notification. Pure, so it can be unit-tested. */
data class NotificationRow(
    val name: String,
    val symbol: String,
    val price: String,
    /** Signed 24h change, e.g. "+2.50%". */
    val change: String,
    val isRising: Boolean
)

/** Two decimals and the same sign rule as the pill in the app's list, so both always say the same. */
fun notificationRow(coin: CryptoCoin, locale: Locale = Locale.US): NotificationRow {
    return NotificationRow(
        name = coin.name,
        symbol = coin.symbol,
        price = formatShortPrice(coin.currentPrice, coin.currency, locale),
        change = formatChange(coin.priceChangePercentage24h, locale),
        isRising = roundedChange(coin.priceChangePercentage24h) >= 0
    )
}

/** Plain title and text, for places that ignore the custom layout (watches, cars, some lock screens). */
fun plainTitle(rows: List<NotificationRow>): String = rows.first().let { "${it.symbol} ${it.price} ${it.change}" }

fun plainText(rows: List<NotificationRow>): String =
    if (rows.size == 1) rows.first().name else rows.drop(1).joinToString(" · ") { "${it.symbol} ${it.price} ${it.change}" }
