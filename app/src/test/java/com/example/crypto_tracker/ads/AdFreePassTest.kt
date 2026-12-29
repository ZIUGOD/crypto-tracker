package com.example.crypto_tracker.ads

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class AdFreePassTest {
    private val saved = FakeSharedPreferences()
    private var now = 1_000_000_000L
    private val length = AppConfig.Ads.AD_FREE_MS

    /** A new object each time, like a new start of the app over the same data. */
    private fun pass() = AdFreePass(saved) { now }

    @Test
    fun lastsExactlyItsTimeAndSurvivesARestart() {
        assertEquals(0L, pass().remainingMs())
        pass().start()
        assertEquals(length, pass().remainingMs())
        now += length - 1
        assertEquals(1L, pass().remainingMs())
        now += 1
        assertEquals(0L, pass().remainingMs())
    }

    @Test
    fun aClockSetBackDoesNotMakeItLonger() {
        pass().start()
        now -= length
        assertEquals(0L, pass().remainingMs())
    }

    @Test
    fun anotherVideoStartsTheTimeAgainInsteadOfAddingUp() {
        pass().start()
        now += length / 2
        pass().start()
        assertEquals(length, pass().remainingMs())
    }
}
