package com.example.crypto_tracker.ui.simple

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences

/**
 * The simple mode: Home lists Bitcoin and the coins of the user, without the summary of the market, and an open coin
 * leaves out the market numbers, the longer charts and the button for a new price alert. The user can also hide whole
 * parts of the app, which then stop working too.
 *
 * The app reads it, Settings and the tour change it, so all of them share one.
 *
 * @param onHiddenChanged Called after a part was hidden or came back, to stop or restart what runs for it.
 */
class SimpleModeState(private val prefs: SimpleModePreferences, private val onHiddenChanged: () -> Unit = {}) {
    private var state by mutableStateOf(prefs.isOn)

    /** What to hide while the mode is on. */
    var chosen by mutableStateOf(prefs.chosen)
        private set

    /** What is hidden now. */
    val hidden: Set<HideablePart> get() = if (state) chosen else emptySet()

    var isOn: Boolean
        get() = state
        set(value) = change {
            prefs.isOn = value
            state = value
        }

    fun setHidden(part: HideablePart, isHidden: Boolean) = change {
        chosen = if (isHidden) chosen + part else chosen - part
        prefs.chosen = chosen
    }

    private fun change(block: () -> Unit) {
        val before = hidden
        block()
        if (hidden != before) onHiddenChanged()
    }
}

/** True while the app shows less. */
val LocalSimpleMode = staticCompositionLocalOf { false }

/** The parts of the app that are hidden now. */
val LocalHiddenParts = staticCompositionLocalOf { emptySet<HideablePart>() }
