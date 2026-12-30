package com.example.crypto_tracker.data.preferences

import com.example.crypto_tracker.data.preferences.HideablePart.NEWS
import com.example.crypto_tracker.data.preferences.HideablePart.OTHER_COINS
import com.example.crypto_tracker.notification.NewsNotificationPreferences
import com.example.crypto_tracker.notification.activeTopics
import com.example.crypto_tracker.ui.simple.CoinChoice
import com.example.crypto_tracker.ui.simple.SimpleModeState
import com.example.crypto_tracker.ui.simple.coinChoiceOf
import com.example.crypto_tracker.ui.simple.withCoins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleModeTest {
    private val prefs = SimpleModePreferences(FakeSharedPreferences())

    @Test
    fun onlyWhatTheUserPickedIsHidden_andOnlyWhileTheModeIsOn() {
        prefs.chosen = setOf(NEWS)
        assertTrue(HideablePart.entries.none(prefs::hides))
        prefs.isOn = true
        assertEquals(listOf(NEWS), HideablePart.entries.filter(prefs::hides))
        prefs.isOn = false
        assertEquals("kept for the next time", setOf(NEWS), prefs.chosen)
        prefs.isOn = true
        prefs.chosen = emptySet()
        assertTrue("with nothing marked, no coin may be missing", HideablePart.entries.none(prefs::hides))
    }

    /** Also what who switched it on before there was a choice goes on seeing. */
    @Test
    fun startsHidingMostOfTheRankingAndTheNumbers() {
        prefs.isOn = true
        assertEquals(listOf(HideablePart.RANKING, HideablePart.NUMBERS), HideablePart.entries.filter(prefs::hides))
    }

    @Test
    fun coinsAreOneChoiceOfThree() {
        CoinChoice.entries.forEach { before ->
            CoinChoice.entries.forEach { after ->
                val hidden = setOf(NEWS).withCoins(before).withCoins(after)
                assertEquals(after, coinChoiceOf(hidden))
                assertEquals(setOfNotNull(NEWS, after.part), hidden)
            }
        }
    }

    @Test
    fun onlyAChangeIsTold_afterItWasSaved() {
        val told = mutableListOf<Boolean>()
        val state = SimpleModeState(prefs) { told += prefs.hides(NEWS) }

        state.choose(setOf(NEWS))
        assertTrue("the mode is off", told.isEmpty())
        state.isOn = true
        state.choose(setOf(NEWS))
        state.choose(emptySet())
        state.isOn = false

        assertEquals(listOf(true, false), told)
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
    fun whoHadTakenEveryTopicOutGetsNoNewsUntilAskingAgain() {
        val store = NewsNotificationPreferences(FakeSharedPreferences())
        store.setEnabled(true)
        store.setTopicIds(emptySet())
        assertTrue(!store.isEnabled() && store.activeTopics().isEmpty())
        store.setEnabled(true)
        assertEquals(1, store.activeTopics().size)
    }

    @Test
    fun hiddenNewsHaveNothingToCheckAndKeepTheChoice() {
        val store = NewsNotificationPreferences(FakeSharedPreferences()) { prefs.hides(NEWS) }
        store.setEnabled(true)
        assertEquals(1, store.activeTopics().size)

        prefs.isOn = true
        prefs.chosen = setOf(NEWS, OTHER_COINS)

        assertTrue(store.activeTopics().isEmpty())
        assertTrue(store.isEnabled())
    }
}
