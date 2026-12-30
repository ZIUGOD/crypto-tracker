package com.example.crypto_tracker.notification

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryAccessTest {
    @Test
    fun onlySamsungSinceAndroid15GoesThroughThePageOfTheApp() {
        assertTrue(opensAppInfoForBattery("samsung", 35))
        assertTrue(opensAppInfoForBattery("Samsung", 37))
        assertFalse(opensAppInfoForBattery("samsung", 34))
        assertFalse(opensAppInfoForBattery("Google", 35))
    }
}
