package com.example.crypto_tracker

import android.app.Application
import android.content.Context
import com.example.crypto_tracker.data.preferences.FavoritePreferences
import com.example.crypto_tracker.data.preferences.NotificationPreferences
import com.example.crypto_tracker.data.preferences.migrateToAutomaticDefaults
import com.example.crypto_tracker.widget.AndroidPriceWidget

/** Prepares the saved preferences before any screen or background job of the app reads them. */
class CryptoTrackerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        migrateToAutomaticDefaults { getSharedPreferences(it, Context.MODE_PRIVATE) }
        val pinned = NotificationPreferences(this)
        FavoritePreferences(this).migrateWidget(
            pinned = pinned.getSelectedCoinIds().takeIf { pinned.hasSelection() },
            isWidgetPlaced = { AndroidPriceWidget(this).isPlaced() }
        )
    }
}
