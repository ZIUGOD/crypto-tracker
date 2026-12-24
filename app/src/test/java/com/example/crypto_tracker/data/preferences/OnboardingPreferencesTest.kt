package com.example.crypto_tracker.data.preferences

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingPreferencesTest {

    private val saved = FakeSharedPreferences()

    /** A new store each time, like a new start of the app over the same data. */
    private fun openApp() = OnboardingPreferences(saved)

    @Test
    fun theFirstStartShowsTheWelcome() {
        assertTrue(openApp().shouldShowWelcome())
    }

    @Test
    fun leavingWithoutFinishingShowsItAgain() {
        openApp()
        assertTrue(openApp().shouldShowWelcome())
    }

    @Test
    fun onceReadItStaysAwayUntilTheDataIsCleared() {
        openApp().markWelcomeSeen()
        assertFalse(openApp().shouldShowWelcome())

        saved.clear()
        assertTrue(openApp().shouldShowWelcome())
    }
}
