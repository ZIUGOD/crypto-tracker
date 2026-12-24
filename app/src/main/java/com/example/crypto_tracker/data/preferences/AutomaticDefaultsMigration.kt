package com.example.crypto_tracker.data.preferences

import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency

/**
 * Up to version 1.6 the app started in English and US dollars and saved nothing about it; now it follows the
 * device. Runs once: an installation that already has data gets the old defaults written down as its choice, so
 * an update never changes what is on screen. A new installation is left without a choice, which means automatic.
 *
 * Must run before anything else in the app saves data, or a new installation would look like an old one.
 *
 * @param open Opens a preferences file by name.
 */
internal fun migrateToAutomaticDefaults(open: (String) -> SharedPreferences) {
    val state = open(AppConfig.Storage.PREF_NAME_APP_STATE)
    if (state.getBoolean(AppConfig.Storage.KEY_AUTOMATIC_DEFAULTS_MIGRATED, false)) return

    if (AppConfig.Storage.PREF_NAMES_BEFORE_MIGRATION.any { open(it).all.isNotEmpty() }) {
        val language = LanguagePreferences(open(AppConfig.Storage.PREF_NAME_LANGUAGE))
        val currency = CurrencyPreferences(open(AppConfig.Storage.PREF_NAME_CURRENCY))
        if (!language.hasChoice()) language.setLanguage(AppLanguage.Default)
        if (!currency.hasChoice()) currency.setCurrency(PriceCurrency.Default)
    }
    state.edit().putBoolean(AppConfig.Storage.KEY_AUTOMATIC_DEFAULTS_MIGRATED, true).apply()
}
