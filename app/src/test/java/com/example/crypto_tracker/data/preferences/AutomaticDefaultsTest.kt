package com.example.crypto_tracker.data.preferences

import com.example.crypto_tracker.config.AppConfig.Storage
import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** Automatic until the user chooses, and an update never changes what an existing user sees. The device is Brazilian. */
class AutomaticDefaultsTest {

    private val files = mutableMapOf<String, FakeSharedPreferences>()
    private fun open(name: String) = files.getOrPut(name) { FakeSharedPreferences() }

    private var device = listOf(Locale.forLanguageTag("pt-BR"))
    private val language = LanguagePreferences(open(Storage.PREF_NAME_LANGUAGE)) { device }
    private val currency = CurrencyPreferences(open(Storage.PREF_NAME_CURRENCY)) { device }

    private fun startApp() = migrateToAutomaticDefaults(::open)

    private fun assertShows(expectedLanguage: AppLanguage, expectedCurrency: PriceCurrency, automatic: Boolean) {
        assertEquals(expectedLanguage, language.getLanguage())
        assertEquals(expectedCurrency, currency.getCurrency())
        assertEquals(automatic, language.isAutomatic())
        assertEquals(automatic, currency.isAutomatic())
    }

    @Test
    fun aNewInstallationFollowsTheDevice() {
        startApp()

        assertShows(AppLanguage.PORTUGUESE_BRAZIL, PriceCurrency.BRL, automatic = true)

        device = listOf(Locale.US)
        assertShows(AppLanguage.ENGLISH, PriceCurrency.USD, automatic = true)
    }

    @Test
    fun aDeviceTheAppDoesNotSupportGetsEnglishAndDollars() {
        device = listOf(Locale.JAPAN)
        startApp()

        assertShows(AppLanguage.ENGLISH, PriceCurrency.USD, automatic = true)
    }

    @Test
    fun aChoiceIsKeptWhateverTheDevice() {
        startApp()
        language.setLanguage(AppLanguage.ENGLISH)
        currency.setCurrency(PriceCurrency.USD)

        startApp()

        assertShows(AppLanguage.ENGLISH, PriceCurrency.USD, automatic = false)
    }

    @Test
    fun anOldInstallationWithoutAChoiceStaysInEnglishAndDollars() {
        Storage.PREF_NAMES_BEFORE_MIGRATION.forEach { file ->
            files.values.forEach { it.clear() }
            // Any saved value of the old version counts, whichever the file
            if (file != Storage.PREF_NAME_LANGUAGE && file != Storage.PREF_NAME_CURRENCY) {
                open(file).edit().putString("anything", "saved").apply()
                startApp()
                assertShows(AppLanguage.ENGLISH, PriceCurrency.USD, automatic = false)
            }
        }
    }

    @Test
    fun anOldInstallationKeepsEachChoiceAndOnlyFillsTheMissingOne() {
        language.setLanguage(AppLanguage.PORTUGUESE_BRAZIL)
        startApp()

        assertShows(AppLanguage.PORTUGUESE_BRAZIL, PriceCurrency.USD, automatic = false)
    }

    @Test
    fun anOldInstallationAlreadyOnAutomaticStaysAutomatic() {
        language.setAutomatic()
        currency.setAutomatic()
        startApp()

        assertShows(AppLanguage.PORTUGUESE_BRAZIL, PriceCurrency.BRL, automatic = true)
    }

    @Test
    fun aNewInstallationIsNotTakenForAnOldOneOnTheNextStart() {
        startApp()
        open(Storage.PREF_NAME_COIN_CACHE).edit().putString("coins", "[]").apply()

        startApp()

        assertShows(AppLanguage.PORTUGUESE_BRAZIL, PriceCurrency.BRL, automatic = true)
        assertFalse(language.hasChoice())
        assertTrue(open(Storage.PREF_NAME_APP_STATE).getBoolean(Storage.KEY_AUTOMATIC_DEFAULTS_MIGRATED, false))
    }
}
