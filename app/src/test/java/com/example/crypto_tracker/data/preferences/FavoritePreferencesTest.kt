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
}
