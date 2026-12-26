package com.example.crypto_tracker.data.preferences

import com.example.crypto_tracker.config.AppConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class RatingReminderTest {

    private val saved = FakeSharedPreferences()
    private val installedAt = 1_000_000L
    private val due = installedAt + TimeUnit.DAYS.toMillis(AppConfig.Rating.REMINDER_AFTER_DAYS)

    /** A new object each time, like a new start of the app over the same data. */
    private fun reminder() = RatingReminder(saved, installedAt)

    @Test
    fun waitsForSomeDaysOfUse() {
        assertFalse(reminder().shouldShow(installedAt))
        assertFalse(reminder().shouldShow(due - 1))
        assertTrue(reminder().shouldShow(due))
    }

    @Test
    fun aClockSetBackDoesNotShowIt() {
        assertFalse(reminder().shouldShow(installedAt - TimeUnit.DAYS.toMillis(400)))
    }

    @Test
    fun onceAnsweredItNeverComesBack() {
        reminder().markAnswered()
        assertFalse(reminder().shouldShow(due))
        assertFalse(reminder().shouldShow(due + TimeUnit.DAYS.toMillis(1_000)))
    }
}
