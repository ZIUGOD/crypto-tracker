package com.example.crypto_tracker.ui.home

import com.example.crypto_tracker.format.chartHeights
import com.example.crypto_tracker.format.chartPointAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceChartTest {

    @Test
    fun aWideSwingUsesTheWholeHeight() {
        assertEquals(listOf(0f, 0.5f, 1f), chartHeights(listOf(100.0, 150.0, 200.0)))
    }

    @Test
    fun aStablecoinStaysNearTheMiddle() {
        val heights = chartHeights(listOf(0.9995, 1.0005))

        assertTrue(heights.all { it in 0.4f..0.6f })
    }

    @Test
    fun theFingerFindsTheNearestPoint_alsoBeyondTheEdges() {
        fun at(x: Float) = chartPointAt(x, width = 120f, inset = 10f, count = 11)

        assertEquals(listOf(0, 0, 1, 5, 10, 10), listOf(-50f, 10f, 19f, 60f, 110f, 500f).map(::at))
        assertEquals(0, chartPointAt(5f, width = 10f, inset = 10f, count = 11))
        assertEquals(0, chartPointAt(5f, width = 120f, inset = 10f, count = 0))
    }

    @Test
    fun aFlatOrEmptySeriesIsSafe() {
        assertEquals(listOf(0.5f, 0.5f), chartHeights(listOf(5.0, 5.0)))
        assertEquals(listOf(0.5f), chartHeights(listOf(0.0)))
        assertTrue(chartHeights(emptyList()).isEmpty())
    }
}

/** Hard criteria: whatever the data, the chart must stay inside its box and never lie about the order. */
class PriceChartPropertyTest {

    private fun randomSeries(seed: Long, size: Int, scale: Double): List<Double> {
        val random = java.util.Random(seed)
        return List(size) { (0.5 + random.nextDouble()) * scale }
    }

    @Test
    fun everyHeightIsFiniteAndInsideTheBox() {
        for (seed in 1L..300L) {
            val scale = Math.pow(10.0, (seed % 17 - 8).toDouble()) // 1e-8 .. 1e8
            val heights = chartHeights(randomSeries(seed, 25, scale))

            assertEquals(25, heights.size)
            assertTrue("seed $seed", heights.all { it.isFinite() && it in 0f..1f })
        }
    }

    @Test
    fun theOrderOfThePricesIsNeverChanged() {
        for (seed in 1L..300L) {
            val prices = randomSeries(seed, 25, 100.0)
            val heights = chartHeights(prices)

            for (i in prices.indices) for (j in prices.indices) {
                if (prices[i] < prices[j]) assertTrue("seed $seed", heights[i] <= heights[j])
            }
        }
    }

    @Test
    fun theShapeDoesNotDependOnThePriceScale() {
        val base = randomSeries(7, 25, 1.0)
        val reference = chartHeights(base)

        for (scale in listOf(1e-9, 1e-4, 1e3, 1e9)) {
            val scaled = chartHeights(base.map { it * scale })
            reference.zip(scaled).forEach { (a, b) -> assertEquals(a, b, 1e-4f) }
        }
    }

    @Test
    fun aMicroPricedCoinStillDraws() {
        val heights = chartHeights(listOf(1.0e-9, 1.1e-9, 0.9e-9, 1.2e-9))

        assertEquals(0f, heights.min(), 0.2f)
        assertTrue(heights.max() - heights.min() > 0.1f)
    }

    @Test
    fun aSmallSwingIsNotStretchedToTheFullHeight() {
        val heights = chartHeights(listOf(100.0, 100.2)) // 0.2% on a 1% minimum range

        assertTrue(heights.max() - heights.min() < 0.3f)
    }

    @Test
    fun aSwingBeyondTheMinimumUsesTheWholeBox() {
        val heights = chartHeights(listOf(100.0, 95.0, 110.0, 103.0))

        assertEquals(0f, heights.min(), 1e-6f)
        assertEquals(1f, heights.max(), 1e-6f)
    }

    @Test
    fun aSinglePointIsCentered() {
        assertEquals(listOf(0.5f), chartHeights(listOf(42.0)))
    }

    @Test
    fun aLatestPriceFarFromTheHistoryIsClampedNotOffTheChart() {
        val heights = chartHeights(List(24) { 100.0 } + 0.0001) // a broken spot price

        assertTrue(heights.all { it in 0f..1f })
    }
}
