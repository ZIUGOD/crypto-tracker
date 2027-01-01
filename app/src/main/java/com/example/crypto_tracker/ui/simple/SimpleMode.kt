package com.example.crypto_tracker.ui.simple

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences

/**
 * The simple mode: while it is on, the parts of the app the user picked are hidden and stop working too.
 * Nothing else is left out.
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

    fun choose(parts: Set<HideablePart>) = change {
        prefs.chosen = parts
        chosen = parts
    }

    private fun change(block: () -> Unit) {
        val before = hidden
        block()
        if (hidden != before) onHiddenChanged()
    }
}

/** The parts of the app that are hidden now. */
val LocalHiddenParts = staticCompositionLocalOf { emptySet<HideablePart>() }

/** [onlyBitcoin] while the user hides the other coins, as a text about "your coins" would be out of place; [all] otherwise. */
@Composable
@StringRes
internal fun textFor(@StringRes all: Int, @StringRes onlyBitcoin: Int): Int =
    if (HideablePart.OTHER_COINS in LocalHiddenParts.current) onlyBitcoin else all
