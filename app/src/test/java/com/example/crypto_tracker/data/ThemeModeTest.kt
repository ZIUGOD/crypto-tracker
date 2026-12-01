package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.preferences.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {
    @Test
    fun modesAreOfferedInSettingsOrder() {
        assertEquals(
            listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.OLED),
            ThemeMode.entries
        )
    }

    @Test
    fun autoFollowsTheSystem() {
        assertEquals(true, ThemeMode.SYSTEM.isDark(systemDark = true))
        assertEquals(false, ThemeMode.SYSTEM.isDark(systemDark = false))
    }

    @Test
    fun explicitModesIgnoreTheSystem() {
        listOf(true, false).forEach { systemDark ->
            assertEquals(false, ThemeMode.LIGHT.isDark(systemDark))
            assertEquals(true, ThemeMode.DARK.isDark(systemDark))
            assertEquals(true, ThemeMode.OLED.isDark(systemDark))
        }
    }

    @Test
    fun storedChoiceIsKeptAndUnknownValuesFollowTheSystem() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromStored(it.name)) }
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("REMOVED_MODE"))
    }
}
