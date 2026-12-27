package com.example.crypto_tracker.data.model

import com.example.crypto_tracker.config.AppConfig

/** How far back the chart of an open coin goes. [DAY] comes with the prices; the others are cut from a [LongHistory]. */
enum class ChartPeriod(val days: Int) { DAY(1), WEEK(7), MONTH(30) }

/** Prices of one coin over the last weeks, oldest first, in [currency]. [times] has the moment of each, in milliseconds. */
class LongHistory(val times: List<Long>, val prices: List<Double>, val currency: PriceCurrency) {

    /** The prices of [period], few enough to draw, or none when the coin is too young to fill it. */
    fun pricesOf(period: ChartPeriod): List<Double> {
        val end = times.lastOrNull() ?: return emptyList()
        val span = period.days * DAY_MS
        val first = times.indexOfFirst { it >= end - span }
        val covered = end - times[first]
        val inPeriod = prices.subList(first, prices.size)
        if (covered < span * AppConfig.Market.LONG_CHART_MIN_COVERAGE) return emptyList()
        if (inPeriod.size < AppConfig.Market.PRICE_HISTORY_MIN_POINTS) return emptyList()
        return thinned(inPeriod, AppConfig.Market.LONG_CHART_MAX_POINTS)
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}

/** At most [max] of [prices], evenly spread, always with the first and the last. */
internal fun thinned(prices: List<Double>, max: Int): List<Double> =
    if (prices.size <= max) prices else List(max) { prices[(it.toLong() * (prices.size - 1) / (max - 1)).toInt()] }

/** The change from the first to the last of [prices], in percent, or null when there is nothing to compare. */
fun changeOver(prices: List<Double>): Double? {
    val first = prices.firstOrNull()?.takeIf { it > 0.0 } ?: return null
    return (prices.last() - first) / first * 100
}
