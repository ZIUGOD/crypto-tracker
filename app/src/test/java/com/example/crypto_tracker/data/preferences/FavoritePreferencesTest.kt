package com.example.crypto_tracker.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoritePreferencesTest {

    private val prefs = FakeSharedPreferences()

    @Test
    fun removingEveryFavorite_isNotTheSameAsNeverHavingChosen() {
        assertNull(FavoritePreferences(prefs).load())

        FavoritePreferences(prefs).save(setOf("bitcoin"))
        assertEquals(setOf("bitcoin"), FavoritePreferences(prefs).load())

        FavoritePreferences(prefs).save(emptySet())
        assertEquals(emptySet<String>(), FavoritePreferences(prefs).load())
    }

    @Test
    fun aWidgetOnTheScreen_keepsItsPinnedCoins_onceOnly() {
        FavoritePreferences(prefs).save(setOf("solana"))
        FavoritePreferences(prefs).migrateWidget(setOf("bitcoin")) { true }
        assertEquals(setOf("solana", "bitcoin"), FavoritePreferences(prefs).load())

        FavoritePreferences(prefs).save(setOf("solana"))
        FavoritePreferences(prefs).migrateWidget(setOf("bitcoin")) { true }
        assertEquals("the user took that star away", setOf("solana"), FavoritePreferences(prefs).load())
    }

    @Test
    fun withoutAWidget_onlySomeoneWithNoFavoritesGetsThem() {
        FavoritePreferences(prefs).save(setOf("solana"))
        FavoritePreferences(prefs).migrateWidget(setOf("bitcoin")) { false }
        assertEquals(setOf("solana"), FavoritePreferences(prefs).load())

        val other = FakeSharedPreferences()
        FavoritePreferences(other).save(emptySet())
        FavoritePreferences(other).migrateWidget(setOf("bitcoin")) { false }
        assertEquals(setOf("bitcoin"), FavoritePreferences(other).load())
    }

    @Test
    fun aNewInstallation_isLeftForTheFirstListOfPrices() {
        FavoritePreferences(prefs).migrateWidget(pinned = null) { false }
        assertNull(FavoritePreferences(prefs).load())
    }

    @Test
    fun theHintIsGivenOnce() {
        assertEquals(true, FavoritePreferences(prefs).takeHint())
        assertEquals(false, FavoritePreferences(prefs).takeHint())
    }
}
