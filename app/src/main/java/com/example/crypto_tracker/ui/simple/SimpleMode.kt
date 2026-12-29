package com.example.crypto_tracker.ui.simple

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.crypto_tracker.data.preferences.SimpleModePreferences

/**
 * The simple mode: Home lists Bitcoin and the coins of the user, and an open coin leaves out the market numbers, the
 * longer charts and the button for a new price alert. Nothing is switched off by it: alerts and notifications go on.
 *
 * The app reads it, Settings and the tour change it, so all of them share one.
 */
class SimpleModeState(private val prefs: SimpleModePreferences) {
    private var state by mutableStateOf(prefs.isOn)

    var isOn: Boolean
        get() = state
        set(value) {
            prefs.isOn = value
            state = value
        }
}

/** True while the app shows less. */
val LocalSimpleMode = staticCompositionLocalOf { false }
