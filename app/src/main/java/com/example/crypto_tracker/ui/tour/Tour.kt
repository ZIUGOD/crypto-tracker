package com.example.crypto_tracker.ui.tour

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.example.crypto_tracker.R

/** What the tour points at, in order. Every step is on the Home tab or in the navigation bar, which is always in sight. */
enum class TourStep(
    @param:StringRes val title: Int,
    @param:StringRes val text: Int,
    /** The same while Bitcoin is the only coin. */
    @param:StringRes val bitcoinText: Int,
    @param:StringRes val bitcoinTitle: Int = title
) {
    COIN(R.string.tour_coin_title, R.string.tour_coin_text, R.string.tour_coin_text_bitcoin, R.string.tour_coin_title_bitcoin),
    BELL(R.string.tour_bell_title, R.string.tour_bell_text, R.string.tour_bell_text_bitcoin),
    PORTFOLIO(R.string.tour_portfolio_title, R.string.tour_portfolio_text, R.string.tour_portfolio_text_bitcoin),
    START_HERE(R.string.tour_start_here_title, R.string.tour_start_here_text, R.string.tour_start_here_text_bitcoin);

    /** The step after this one, or null at the end of the tour. */
    val next: TourStep? get() = entries.getOrNull(ordinal + 1)
}

/** Where the things the tour points at are in the window. Those not on screen (no prices yet) are missing. */
class TourTargets {
    internal val bounds = mutableStateMapOf<TourStep, Rect>()
}

/** Null while no tour is running, and then nothing is measured. */
val LocalTourTargets = staticCompositionLocalOf<TourTargets?> { null }

/** Marks what [step] points at. */
@Composable
fun Modifier.tourTarget(step: TourStep): Modifier {
    val targets = LocalTourTargets.current ?: return this
    DisposableEffect(targets, step) {
        onDispose { targets.bounds.remove(step) }
    }
    return onGloballyPositioned { targets.bounds[step] = it.boundsInWindow() }
}
