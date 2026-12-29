package com.example.crypto_tracker.data.preferences

import com.example.crypto_tracker.data.preferences.HideablePart.NEWS
import com.example.crypto_tracker.data.preferences.HideablePart.OTHER_COINS
import com.example.crypto_tracker.notification.NewsNotificationPreferences
import com.example.crypto_tracker.notification.activeTopics
import com.example.crypto_tracker.ui.simple.SimpleModeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleModeTest {
    private val prefs = SimpleModePreferences(FakeSharedPreferences())

    @Test
    fun nothingIsHiddenUntilTheUserPicks_norWhileTheModeIsOff() {
        assertTrue(HideablePart.entries.none(prefs::hides))
        prefs.isOn = true
        assertTrue(HideablePart.entries.none(prefs::hides))
        prefs.chosen = setOf(NEWS)
        assertEquals(listOf(NEWS), HideablePart.entries.filter(prefs::hides))
        prefs.isOn = false
        assertFalse(prefs.hides(NEWS))
        assertEquals("kept for the next time", setOf(NEWS), prefs.chosen)
    }

    @Test
    fun onlyAChangeOfWhatIsHiddenIsTold_afterItWasSaved() {
        val told = mutableListOf<Boolean>()
        val state = SimpleModeState(prefs) { told += prefs.hides(NEWS) }

        state.isOn = true
        assertTrue("nothing chosen yet", told.isEmpty())
        state.setHidden(NEWS, true)
        state.setHidden(NEWS, true)
        state.isOn = false
        state.setHidden(NEWS, false)

        assertEquals(listOf(true, false), told)
        assertTrue(state.hidden.isEmpty())
    }

    @Test
    fun favoritesOfHiddenCoinsAreNotUsedButStaySaved() {
        var onlyBitcoin = false
        val favorites = FavoritePreferences(FakeSharedPreferences()) { onlyBitcoin }
        favorites.save(setOf("bitcoin", "solana"))

        onlyBitcoin = true
        assertEquals(setOf("bitcoin"), favorites.load())
        favorites.save(emptySet())
        assertEquals(emptySet<String>(), favorites.load())

        onlyBitcoin = false
        assertEquals(setOf("solana"), favorites.load())
    }

    @Test
    fun changesMadeWhileCoinsAreHiddenKeepTheHiddenOnes() {
        val stored = setOf("solana", "ripple")
        assertEquals(emptySet<String>(), stored.withoutHidden(onlyBitcoin = true))
        assertEquals(setOf("bitcoin", "solana", "ripple"), setOf("bitcoin").withHiddenOf(stored, onlyBitcoin = true))
        assertEquals(setOf("bitcoin"), setOf("bitcoin").withHiddenOf(stored, onlyBitcoin = false))
    }

    @Test
    fun hiddenNewsHaveNothingToCheckAndKeepTheChoice() {
        prefs.isOn = true
        val store = NewsNotificationPreferences(FakeSharedPreferences()) { prefs.hides(NEWS) }
        store.setEnabled(true)
        assertEquals(1, store.activeTopics().size)

        prefs.chosen = setOf(NEWS, OTHER_COINS)

        assertTrue(store.activeTopics().isEmpty())
        assertTrue(store.isEnabled())
    }
}
