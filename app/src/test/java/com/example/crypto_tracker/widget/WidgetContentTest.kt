package com.example.crypto_tracker.widget

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.savedPricesOf
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class WidgetContentTest {

    private fun coin(id: String, rank: Int) = CryptoCoin(id, rank, id.uppercase(), id, 100.0, 1.0)

    private fun ids(prices: CachedCoins?) = prices?.coins?.map { it.id }

    @Test
    fun nothingPinnedOrNothingSaved_hasNoPrices() {
        val saved = listOf(CachedCoins(listOf(coin("a", 1)), 10L))

        assertNull(savedPricesOf(emptySet(), saved))
        assertNull(savedPricesOf(setOf("a"), emptyList()))
        assertNull(savedPricesOf(setOf("b"), saved))
    }

    @Test
    fun onlyPinnedCoins_byRank() {
        val saved = CachedCoins(listOf(coin("c", 3), coin("x", 2), coin("a", 1), coin("unranked", 0)), 10L)

        assertEquals(listOf("a", "c", "unranked"), ids(savedPricesOf(setOf("unranked", "a", "c"), listOf(saved))))
    }

    @Test
    fun eachCoinComesFromTheNewestListThatHasIt_withTheOldestTimeUsed() {
        val full = CachedCoins(listOf(coin("a", 1), coin("b", 2)), 10L)
        val newer = CachedCoins(listOf(coin("a", 1).copy(currentPrice = 200.0)), 20L)
        val newestWithoutPins = CachedCoins(listOf(coin("x", 1)), 30L)
        val saved = listOf(full, newer, newestWithoutPins)

        val both = savedPricesOf(setOf("a", "b"), saved)
        assertEquals(listOf(200.0, 100.0), both?.coins?.map { it.currentPrice })
        assertEquals(10L, both?.savedAtMillis)

        assertEquals(20L, savedPricesOf(setOf("a"), saved)?.savedAtMillis)
    }

    @Test
    fun twoCurrenciesAreNeverMixed() {
        val old = CachedCoins(listOf(coin("a", 1), coin("b", 2)), 10L)
        val other = PriceCurrency.entries.first { it != coin("a", 1).currency }
        val new = CachedCoins(listOf(coin("a", 1).copy(currency = other)), 20L)

        assertEquals(listOf("a"), ids(savedPricesOf(setOf("a", "b"), listOf(old, new))))
    }

    @Test
    fun neverMoreCoinsThanTheLimit() {
        val coins = (1..9).map { coin("c$it", it) }

        val prices = savedPricesOf(coins.map { it.id }.toSet(), listOf(CachedCoins(coins, 1L)))

        assertEquals(AppConfig.Notifications.MAX_NOTIFIED_COINS, prices?.coins?.size)
    }

    @Test
    fun theTimeAlwaysSaysTheDay() {
        val time = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 9, 14, 5) }
        val label = widgetTime(time.timeInMillis, "MMM d, HH:mm", Locale.US)
        time.add(Calendar.DAY_OF_MONTH, 1)

        assertEquals("Jan 9, 14:05", label)
        assertNotEquals(label, widgetTime(time.timeInMillis, "MMM d, HH:mm", Locale.US))
        listOf(true, false).forEach { assertTrue(widgetTimeSkeleton(it).startsWith("MMMd")) }
    }

    @Test
    fun aTallerWidgetHasMoreRows_neverLessThanOne() {
        fun rows(height: Float) = WidgetLayout(300f, height, 1f).rows

        assertEquals(1, rows(0f))
        assertEquals(1, rows(60f + 59f))
        assertEquals(2, rows(60f + 60f))
        assertEquals(5, rows(60f + 150f))
    }

    @Test
    fun largeTextTakesHigherRows_upToTheLimit() {
        val normal = WidgetLayout(400f, 210f, 1f)
        val large = WidgetLayout(400f, 210f, 1.25f)
        val largest = WidgetLayout(400f, 210f, 2f)

        assertEquals(5, normal.rows)
        assertEquals(4, large.rows)
        assertEquals(large.rows, largest.rows)
        assertEquals(large.textScale, largest.textScale)
    }

    @Test
    fun aNarrowWidgetStacksPriceAndChange() {
        assertTrue(WidgetLayout(260f, 200f, 1f).isWide)
        assertFalse(WidgetLayout(259f, 200f, 1f).isWide)
        assertFalse(WidgetLayout(260f, 200f, 1.25f).isWide) // Large text needs more width.
        assertEquals(3, WidgetLayout(200f, 200f, 1f).rows)
    }

    @Test
    fun theOnlyPriceIsLarger_asFarAsItFits() {
        val price = "US$49.109"
        val normal = WidgetLayout(330f, 110f, 1f)
        assertTrue(normal.priceTextSizeDp(price, isAlone = true) > normal.priceTextSizeDp(price))
        assertTrue("half of the free height", normal.priceTextSizeDp(price, isAlone = true) <= 25f)

        assertEquals(AppConfig.Widget.ALONE_PRICE_TEXT_DP, WidgetLayout(600f, 400f, 1f).priceTextSizeDp(price, isAlone = true))
        val tiny = WidgetLayout(180f, 40f, 1f)
        assertEquals("never smaller than beside other coins", tiny.priceTextSizeDp(price), tiny.priceTextSizeDp(price, isAlone = true))
    }

    @Test
    fun aLongPriceGetsSmallerInsteadOfCut() {
        val narrow = WidgetLayout(180f, 200f, 1f)

        assertEquals(AppConfig.Widget.PRICE_TEXT_DP, narrow.priceTextSizeDp("$1.00"))
        val size = narrow.priceTextSizeDp("US$0,00001234")
        assertTrue(size < AppConfig.Widget.PRICE_TEXT_DP)
        assertTrue(size >= AppConfig.Widget.PRICE_MIN_TEXT_DP)
    }
}
