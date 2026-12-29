package com.example.crypto_tracker.ui.effects

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.crypto_tracker.config.AppConfig
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.random.Random

/** One thing falling: everything from 0 to 1. */
private class Flake(random: Random) {
    val x = random.nextFloat()
    val start = random.nextFloat()
    val size = random.nextFloat()
    val sway = random.nextFloat() * 6f
}

/**
 * Six arms with a fork each: a plain dot beside a price would pass for a decimal point. Painted once, as moving a picture
 * costs far less than drawing its lines again on every step.
 */
private fun CacheDrawScope.snowflake(color: Color): ImageBitmap {
    val side = 14.dp.toPx()
    val image = ImageBitmap(ceil(side).toInt(), ceil(side).toInt())
    CanvasDrawScope().draw(this, layoutDirection, Canvas(image), Size(side, side)) {
        val radius = side / 2 - 1.dp.toPx()
        repeat(6) { arm ->
            rotate(arm * 60f) {
                fun line(from: Offset, to: Offset) = drawLine(color, center + from, center + to, 1.2.dp.toPx(), StrokeCap.Round)
                line(Offset.Zero, Offset(0f, -radius))
                line(Offset(0f, -radius * 0.55f), Offset(radius * 0.3f, -radius * 0.85f))
                line(Offset(0f, -radius * 0.55f), Offset(-radius * 0.3f, -radius * 0.85f))
            }
        }
    }
    return image
}

/**
 * Snow, or the symbols of [season], falling slowly over the content. Touches go through it. It must never cover an ad, which
 * AdMob forbids, so it is drawn over the content only. Without animations there is nothing to see.
 */
@Composable
internal fun SeasonalEffect(season: Season, modifier: Modifier = Modifier) {
    val clock = rememberEffectClock()
    val isSnow = season.symbols.isEmpty()
    val flakes = remember(season) {
        val random = Random(season.ordinal)
        List(if (isSnow) AppConfig.Effects.SNOWFLAKES else AppConfig.Effects.SEASON_SYMBOLS) { Flake(random) }
    }
    val measurer = rememberTextMeasurer()
    val symbols = remember(season, measurer) { season.symbols.map { measurer.measure(it, TextStyle(fontSize = 18.sp)) } }
    // White snow would not be seen on a light background.
    val snow = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFF8DB9E3) else Color.White

    Spacer(modifier = modifier.fillMaxSize().clipToBounds().drawWithCache {
        val snowflake = if (isSnow) snowflake(snow) else null
        val margin = 24.dp.toPx()
        onDrawBehind {
            val seconds = clock.floatValue
            if (seconds < 0f) return@onDrawBehind
            flakes.forEachIndexed { index, flake ->
                // The small ones are far away: slower.
                val fall = seconds / AppConfig.Effects.FALL_SECONDS * (0.6f + 0.4f * flake.size) + flake.start
                val swing = sin(seconds * 0.6f + flake.sway)
                val at = Offset(flake.x * size.width + swing * 10.dp.toPx(), fall % 1f * (size.height + 2 * margin) - margin)
                if (snowflake != null) {
                    val corner = at - Offset(snowflake.width / 2f, snowflake.height / 2f)
                    withTransform({
                        rotate(seconds * 12f + flake.sway * 60f, at)
                        val scale = 0.45f + 0.55f * flake.size
                        scale(scale, scale, at)
                    }) { drawImage(snowflake, corner, alpha = AppConfig.Effects.SEASON_ALPHA) }
                } else {
                    val symbol = symbols[index % symbols.size]
                    val corner = at - Offset(symbol.size.width / 2f, symbol.size.height / 2f)
                    rotate(swing * 18f, at) { drawText(symbol, topLeft = corner, alpha = AppConfig.Effects.SEASON_ALPHA) }
                }
            }
        }
    })
}
