package com.example.crypto_tracker.ui.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class NewsAgeTest {

    private val now = 1_800_000_000_000L
    private fun ago(minutes: Long) = newsAge(now - TimeUnit.MINUTES.toMillis(minutes), now)

    @Test
    fun picksTheUnitAReaderThinksIn() {
        assertEquals(NewsAge.JustNow, ago(0))
        assertEquals(NewsAge.Minutes(1), ago(1))
        assertEquals(NewsAge.Minutes(59), ago(59))
        assertEquals(NewsAge.Hours(1), ago(60))
        assertEquals(NewsAge.Hours(23), ago(23 * 60 + 59))
        assertEquals(NewsAge.Days(1), ago(24 * 60))
        assertEquals(NewsAge.Days(40), ago(40 * 24 * 60))
    }

    @Test
    fun noDateMeansNoAge_andAFutureDateMeansJustNow() {
        assertNull(newsAge(null, now))
        assertEquals(NewsAge.JustNow, newsAge(now + TimeUnit.HOURS.toMillis(5), now))
    }
}
