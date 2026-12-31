package com.example.crypto_tracker.data.preferences

import com.example.crypto_tracker.config.AppConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationModeTest {

    private val options = AppConfig.Notifications.PERIODIC_INTERVAL_OPTIONS_MINUTES

    @Test
    fun theFixedNotificationIsTheDefault() {
        assertEquals(NotificationMode.FIXED, InMemoryNotificationSettings().getMode())
        assertEquals(NotificationMode.FIXED, NotificationMode.fromStored(null))
        assertEquals(NotificationMode.FIXED, NotificationMode.fromStored("garbage"))
        assertEquals(NotificationMode.PERIODIC, NotificationMode.fromStored("PERIODIC"))
    }

    @Test
    fun everyOfferedIntervalIsUsableByWorkManager() {
        assertTrue(options.isNotEmpty())
        assertTrue(options.all { it >= AppConfig.Timing.BACKGROUND_SYNC_INTERVAL_MINUTES })
        assertEquals(options.sorted(), options)
        assertEquals(options.size, options.toSet().size)
        assertTrue(AppConfig.Notifications.DEFAULT_PERIODIC_INTERVAL_MINUTES in options)
    }

    @Test
    fun anUnknownStoredIntervalFallsBackToTheDefault() {
        options.forEach { assertEquals(it, validPeriodicInterval(it)) }
        listOf(0L, -5L, 7L, 14L, 61L, Long.MAX_VALUE).forEach {
            assertEquals(AppConfig.Notifications.DEFAULT_PERIODIC_INTERVAL_MINUTES, validPeriodicInterval(it))
        }
    }

    @Test
    fun theFixedNotificationIgnoresTheChosenInterval() {
        val settings = InMemoryNotificationSettings(NotificationMode.FIXED, options.last())

        assertEquals(AppConfig.Timing.BACKGROUND_SYNC_INTERVAL_MINUTES, syncIntervalMinutes(settings))
    }

    @Test
    fun thePeriodicNotificationFollowsTheChosenInterval() {
        options.forEach {
            assertEquals(it, syncIntervalMinutes(InMemoryNotificationSettings(NotificationMode.PERIODIC, it)))
        }
    }

    @Test
    fun aCorruptIntervalNeverBreaksTheSchedule() {
        val settings = InMemoryNotificationSettings(NotificationMode.PERIODIC, 3L)

        assertEquals(AppConfig.Notifications.DEFAULT_PERIODIC_INTERVAL_MINUTES, syncIntervalMinutes(settings))
    }
}
