package com.example.crypto_tracker.ui.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.EffectsPreferences
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay

/** Which decorations are on. The app draws them and Settings changes them, so both share one. */
class EffectsState(private val prefs: EffectsPreferences) {
    private var marketColorsState by mutableStateOf(prefs.marketColors)
    private var seasonalState by mutableStateOf(prefs.seasonal)

    var marketColors: Boolean
        get() = marketColorsState
        set(value) {
            prefs.marketColors = value
            marketColorsState = value
        }

    var seasonal: Boolean
        get() = seasonalState
        set(value) {
            prefs.seasonal = value
            seasonalState = value
        }
}

/** True while the market's colors move behind the screens, so that cards let a little of them through. */
val LocalSeeThroughCards = staticCompositionLocalOf { false }

@Composable
fun cardColor(color: Color): Color =
    if (LocalSeeThroughCards.current) color.copy(alpha = AppConfig.Effects.CARD_ALPHA) else color

/**
 * Seconds since the decoration appeared, to be read only while drawing. It advances a few times a second instead of on
 * every frame, stops with the app in the background, and stays at -1 when animations are switched off in Android.
 */
@Composable
internal fun rememberEffectClock(pauseMs: Long = AppConfig.Effects.FRAME_DELAY_MS): FloatState {
    val clock = remember { mutableFloatStateOf(-1f) }
    LaunchedEffect(pauseMs) {
        if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { clock.floatValue = (it - start) / 1_000_000_000f }
            delay(pauseMs)
        }
    }
    return clock
}
