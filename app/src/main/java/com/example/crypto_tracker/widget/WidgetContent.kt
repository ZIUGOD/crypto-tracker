package com.example.crypto_tracker.widget

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.model.sortedByRank
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The pinned coins by rank, each from the newest saved list that has it: a coin pinned a moment ago is only in the
 * list of the app, and the others may be newer in the list of the background job. The one time shown is that of the
 * oldest list used, so no price passes for newer than it is. Null when there is nothing to show.
 */
internal fun widgetPrices(pinned: Set<String>, saved: List<CachedCoins>): CachedCoins? {
    val newestFirst = saved.sortedByDescending { it.savedAtMillis }
    val found = pinned.mapNotNull { id ->
        newestFirst.firstNotNullOfOrNull { list -> list.coins.find { it.id == id }?.let { it to list.savedAtMillis } }
    }.toMap()
    // Right after the currency changes, a list may still be in the old one.
    val currency = found.maxByOrNull { it.value }?.key?.currency ?: return null
    val coins = found.keys.filter { it.currency == currency }.sortedByRank().take(AppConfig.Notifications.MAX_NOTIFIED_COINS)
    return CachedCoins(coins, coins.minOf(found::getValue))
}

/**
 * Parts of the time of the prices. The day is always there: nothing redraws the widget at midnight, so without it
 * yesterday's prices would pass for today's while the phone is offline.
 */
internal fun widgetTimeSkeleton(is24Hour: Boolean): String = if (is24Hour) "MMMdHm" else "MMMdhm"

/** @param pattern The parts of [widgetTimeSkeleton] in the order of the language. */
internal fun widgetTime(savedAtMillis: Long, pattern: String, locale: Locale): String =
    SimpleDateFormat(pattern, locale).format(Date(savedAtMillis))

/** What fits in a widget of this size, in dp. Pure, so it can be unit-tested. */
internal class WidgetLayout(private val widthDp: Float, heightDp: Float, fontScale: Float) {
    private val config = AppConfig.Widget

    /** The user's text size, up to where a line still fits. */
    val textScale = fontScale.coerceAtMost(AppConfig.Notifications.LINE_MAX_FONT_SCALE)

    /** Price and change side by side; in a narrow widget the change goes under the price. */
    val isWide = widthDp >= config.WIDE_FROM_DP * textScale

    /** Whole rows only, and always at least one. */
    val rows: Int = run {
        val rowHeight = (if (isWide) config.ROW_HEIGHT_DP else config.STACKED_ROW_HEIGHT_DP) * textScale.coerceAtLeast(1f)
        ((heightDp - config.HEADER_HEIGHT_DP - 2 * config.PADDING_DP) / rowHeight).toInt().coerceAtLeast(1)
    }

    /** A long price gets smaller instead of being cut, which would read as another number. */
    fun priceTextSizeDp(price: String): Float {
        val texts = config.SYMBOL_WIDTH_DP + if (isWide) config.CHANGE_WIDTH_DP else 0
        val room = widthDp - 2 * config.PADDING_DP - config.LOGO_AND_GAPS_WIDTH_DP - texts * textScale
        return (room / (price.length * config.DIGIT_WIDTH_EM)).coerceIn(config.PRICE_MIN_TEXT_DP, config.PRICE_TEXT_DP * textScale)
    }
}
