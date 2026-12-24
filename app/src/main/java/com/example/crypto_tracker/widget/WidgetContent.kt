package com.example.crypto_tracker.widget

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.model.sortedByRank
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The pinned coins of the newest saved list that has any, by rank. A list is never mixed with another, since the
 * widget shows one time for all its prices. Null when there is nothing to show.
 */
internal fun widgetPrices(pinned: Set<String>, saved: List<CachedCoins>): CachedCoins? =
    saved.map { list -> list.copy(coins = list.coins.filter { it.id in pinned }) }
        .filter { it.coins.isNotEmpty() }
        .maxByOrNull { it.savedAtMillis }
        ?.let { it.copy(coins = it.coins.sortedByRank().take(AppConfig.Notifications.MAX_NOTIFIED_COINS)) }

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
