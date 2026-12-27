package com.example.crypto_tracker.format

import com.example.crypto_tracker.config.AppConfig
import kotlin.math.roundToInt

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

/** Which of [count] evenly spread points is nearest to [x], on a chart of [width] with [inset] free at each side. */
internal fun chartPointAt(x: Float, width: Float, inset: Float, count: Int): Int {
    val room = width - 2 * inset
    if (room <= 0f || count < 2) return 0
    return ((x - inset) / room * (count - 1)).roundToInt().coerceIn(0, count - 1)
}
