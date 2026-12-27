package com.example.crypto_tracker.notification

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class BatteryReminderTest {

    private val saved = FakeSharedPreferences()
    private val installedAt = 1_000_000_000L
    private val firstDayOver = installedAt + TimeUnit.HOURS.toMillis(AppConfig.BatteryReminder.QUIET_HOURS_AFTER_INSTALL)
    private val pause = TimeUnit.DAYS.toMillis(AppConfig.BatteryReminder.DAYS_BETWEEN)
    private var now = firstDayOver

    private fun reminder() = BatteryReminder(saved, installedAt) { now }

    @Test
    fun saysNothingWhileTheNotificationNeverStopped() {
        now = firstDayOver + 100 * pause
        assertFalse(reminder().isDue())
    }

    @Test
    fun saysNothingOnTheFirstDay_evenIfItStopped() {
        now = firstDayOver - 1
        reminder().markStopped()
        assertFalse(reminder().isDue())

        now = firstDayOver
        assertTrue(reminder().isDue())
    }

    @Test
    fun needsAnotherStopAndSomeDaysToComeBack() {
        reminder().markStopped()
        reminder().markShown()
        assertFalse(reminder().isDue())

        now += pause
        assertFalse("it has not stopped again", reminder().isDue())
        reminder().markStopped()
        assertTrue(reminder().isDue())

        reminder().markShown()
        reminder().markStopped()
        now += pause - 1
        assertFalse("too soon", reminder().isDue())
    }

    @Test
    fun refusedAFewTimes_neverComesBack() {
        repeat(AppConfig.BatteryReminder.MAX_REFUSALS) {
            reminder().markStopped()
            assertTrue(reminder().isDue())
            reminder().markShown()
            reminder().markRefused()
            now += pause
        }
        reminder().markStopped()
        assertFalse(reminder().isDue())
    }
}
