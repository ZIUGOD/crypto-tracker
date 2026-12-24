package com.example.crypto_tracker

import android.app.Application
import android.content.Context
import com.example.crypto_tracker.data.preferences.migrateToAutomaticDefaults

/** Prepares the saved preferences before any screen or background job of the app reads them. */
class CryptoTrackerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        migrateToAutomaticDefaults { getSharedPreferences(it, Context.MODE_PRIVATE) }
    }
}
