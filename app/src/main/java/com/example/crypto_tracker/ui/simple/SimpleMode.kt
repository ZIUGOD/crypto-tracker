package com.example.crypto_tracker.ui.simple

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences
import com.example.crypto_tracker.data.preferences.hiddenParts

/**
 * What is hidden now: the other coins while the app is about Bitcoin alone, and the parts the user picked while the
 * simple mode is on. They stop working too. Nothing else is left out.
 *
 * The app reads it, Settings and the tour change it, so all of them share one.
 *
 * @param onHiddenChanged Called after a part was hidden or came back, to stop or restart what runs for it.
 */
class SimpleModeState(private val prefs: SimpleModePreferences, private val onHiddenChanged: () -> Unit = {}) {
    private var state by mutableStateOf(prefs.isOn)
    private var bitcoinState by mutableStateOf(prefs.onlyBitcoin)

    /** What to hide while the simple mode is on. */
    var chosen by mutableStateOf(prefs.chosen)
        private set

    /** What is hidden now. */
    val hidden: Set<HideablePart> get() = hiddenParts(bitcoinState, state, chosen)

    /** Whether the whole app is about Bitcoin alone. */
    var onlyBitcoin: Boolean
        get() = bitcoinState
        set(value) = change {
            prefs.onlyBitcoin = value
            bitcoinState = value
        }

    /** Whether the simple mode is on. */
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

    /**
     * For whoever asks for the other coins: changes the choice itself, so Settings never says otherwise.
     *
     * @return Takes it back.
     */
    fun showAllCoins(): () -> Unit {
        val wasOnlyBitcoin = onlyBitcoin
        val before = coinChoiceOf(chosen)
        setCoins(onlyBitcoin = false, CoinChoice.ALL)
        return { setCoins(wasOnlyBitcoin, before) }
    }

    /** Both in one change, so the app is told once. */
    private fun setCoins(onlyBitcoin: Boolean, choice: CoinChoice) = change {
        prefs.onlyBitcoin = onlyBitcoin
        bitcoinState = onlyBitcoin
        prefs.chosen = chosen.withCoins(choice)
        chosen = prefs.chosen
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
