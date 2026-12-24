package com.example.crypto_tracker.format

import com.example.crypto_tracker.config.AppConfig

/**
 * Maps prices to heights from 0 (bottom) to 1 (top). The vertical range never shrinks below
 * [AppConfig.Design.PRICE_CHART_MIN_RANGE_PERCENT] of the price, and a calm series stays centered.
 */
internal fun chartHeights(prices: List<Double>): List<Float> {
    if (prices.isEmpty()) return emptyList()
    val min = prices.min()
    val max = prices.max()
    val middle = (min + max) / 2
    val range = maxOf(max - min, middle * AppConfig.Design.PRICE_CHART_MIN_RANGE_PERCENT / 100)
    if (range <= 0.0) return prices.map { 0.5f }
    return prices.map { (0.5 + (it - middle) / range).toFloat().coerceIn(0f, 1f) }
}
