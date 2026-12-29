package com.example.crypto_tracker.data.preferences

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleModePreferencesTest {

    private val prefs = FakeSharedPreferences()

    @Test
    fun isOffUntilTheUserSwitchesItOn_andStaysThatWay() {
        assertFalse(SimpleModePreferences(prefs).isOn)

        SimpleModePreferences(prefs).isOn = true
        assertTrue(SimpleModePreferences(prefs).isOn)
    }
}
