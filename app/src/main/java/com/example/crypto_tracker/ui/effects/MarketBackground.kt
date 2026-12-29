package com.example.crypto_tracker.ui.effects

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.theme.FearColor
import com.example.crypto_tracker.ui.theme.GreedColor
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.sin

/** A soft light: where its center rests, how big it is (all as a share of the width or height) and its own rhythm. */
private class Glow(val x: Float, val y: Float, val radius: Float, val seconds: Float, val phase: Float)

private val glows = listOf(
    Glow(0.15f, 0.12f, 0.75f, 23f, 0f),
    Glow(0.95f, 0.45f, 0.85f, 31f, 2f),
    Glow(0.25f, 0.90f, 0.80f, 27f, 4f)
)

/**
 * Soft lights drifting behind the screens, green after a month of rises and red after one of falls ([mood], see
 * `marketMoodOf`); near zero, or while it is not known, they take the accent color of the theme. Each light is painted once and
 * then only moved, which costs next to nothing.
 */
@Composable
internal fun MarketBackground(mood: Double?, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val strength = (mood ?: 0.0).toFloat()
    val target = lerp(accent, if (strength >= 0) GreedColor else FearColor, strength.absoluteValue)
    val color by animateColorAsState(target, tween(AppConfig.Effects.MOOD_CHANGE_MS), label = "mood")
    val clock = rememberEffectClock(AppConfig.Effects.LIGHTS_DELAY_MS)

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        glows.forEach { glow ->
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val angle = clock.floatValue.coerceAtLeast(0f) / glow.seconds * 2 * PI.toFloat() + glow.phase
                        translationX = sin(angle) * size.width * AppConfig.Effects.DRIFT
                        translationY = sin(angle * 0.7f) * size.height * AppConfig.Effects.DRIFT / 2
                    }
                    .drawBehind {
                        val center = Offset(size.width * glow.x, size.height * glow.y)
                        val radius = size.width * glow.radius
                        val brush = Brush.radialGradient(
                            listOf(color.copy(alpha = AppConfig.Effects.MARKET_COLOR_ALPHA), Color.Transparent), center, radius
                        )
                        drawCircle(brush, radius, center)
                    }
            )
        }
    }
}
