package com.example.crypto_tracker.data.repository

import com.example.crypto_tracker.config.AppConfig
import org.json.JSONArray

/**
 * Reads an hourly price series (provider payload or local cache). The history is only decoration, so
 * bad data never throws: invalid entries are skipped and a series too short to be honest is dropped.
 */
internal fun priceHistoryOf(array: JSONArray?): List<Double> {
    if (array == null) return emptyList()
    val first = (array.length() - AppConfig.Market.PRICE_HISTORY_HOURS).coerceAtLeast(0)
    val prices = (first until array.length())
        .map { array.optDouble(it) } // NaN for anything that is not a number
        .filter { it.isFinite() && it > 0.0 }
    return if (prices.size >= AppConfig.Market.PRICE_HISTORY_MIN_POINTS) prices else emptyList()
}

/**
 * A US dollar history converted with [usdRate], or nothing when its end is nowhere near [currentPrice]: that means
 * the provider no longer sends dollars, and a chart in the wrong currency would show a crash that never happened.
 */
internal fun convertedHistory(usdHistory: List<Double>, usdRate: Double, currentPrice: Double): List<Double> {
    val converted = usdHistory.map { it * usdRate }
    val end = converted.lastOrNull() ?: return emptyList()
    return if (end in currentPrice / 2..currentPrice * 2) converted else emptyList()
}
