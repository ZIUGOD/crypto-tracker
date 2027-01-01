package com.example.crypto_tracker.ui.effects

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.config.AppConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val burstColors = listOf(
    Color(0xFF9B7BEA), Color(0xFFE8606A), Color(0xFF4CC9A0), Color(0xFF6FA8FF), Color(0xFFF2B84B), Color(0xFFEE7FBF)
)

/** One spark of a burst: its direction, how far it gets (up to 1) and whether it has the second color. */
internal class Spark(val directionX: Float, val directionY: Float, val reach: Float, val isSecond: Boolean)

/** One rocket and its burst. [x] and [top], where it bursts, are shares of the width and height. */
internal class Firework(random: Random) {
    val x = 0.1f + 0.8f * random.nextFloat()
    val top = 0.1f + 0.4f * random.nextFloat()
    val size = 0.75f + 0.5f * random.nextFloat()
    val color = burstColors.random(random)
    val secondColor = if (random.nextInt(3) == 0) burstColors.random(random) else color
    val sparks = List(AppConfig.Effects.FIREWORK_SPARKS) { index ->
        val angle = (index + random.nextFloat()) / AppConfig.Effects.FIREWORK_SPARKS * 2 * PI.toFloat()
        Spark(cos(angle), sin(angle), 0.6f + 0.4f * random.nextFloat(), random.nextBoolean())
    }
}

/** A place that sends up one firework after another, each a little different. */
internal class Launcher(private val index: Int) {
    private var number = -1
    private var current = Firework(Random(index))

    /** The firework in the air at [seconds] and how long ago it left, or null before the first one. */
    fun at(seconds: Float): Pair<Firework, Float>? {
        val period = AppConfig.Effects.FIREWORK_SECONDS
        val since = seconds - index * period / AppConfig.Effects.FIREWORK_LAUNCHERS
        if (since < 0f) return null
        val now = floor(since / period).toInt()
        if (now != number) {
            number = now
            current = Firework(Random(index * 10_007 + now))
        }
        return current to since - now * period
    }
}

/**
 * Rockets that go up and burst into falling sparks, for the New Year. It belongs behind the screens, so it never covers a
 * price or an ad. Without animations there is nothing to see.
 */
@Composable
internal fun Fireworks(modifier: Modifier = Modifier) {
    val clock = rememberEffectClock(AppConfig.Effects.FIREWORK_DELAY_MS)
    val launchers = remember { List(AppConfig.Effects.FIREWORK_LAUNCHERS) { Launcher(it) } }
    // A pale rocket would not be seen on a light background.
    val rocket = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFFB08A3C) else Color(0xFFF5E6BE)

    Spacer(modifier.fillMaxSize().clipToBounds().drawBehind {
        val seconds = clock.floatValue
        if (seconds < 0f) return@drawBehind
        launchers.forEach { launcher ->
            val (firework, age) = launcher.at(seconds) ?: return@forEach
            val burstAge = age - AppConfig.Effects.FIREWORK_RISE_SECONDS
            if (burstAge < 0f) drawRocket(firework, age / AppConfig.Effects.FIREWORK_RISE_SECONDS, rocket)
            else drawBurst(firework, burstAge)
        }
    })
}

/** [progress] goes from 0, at the bottom, to 1, at the burst. It slows down on the way, and its tail gets shorter. */
private fun DrawScope.drawRocket(firework: Firework, progress: Float, color: Color) {
    val left = 1f - progress
    val top = firework.top * size.height
    val head = Offset(firework.x * size.width, top + (size.height - top) * left.pow(1.5f))
    drawLine(color.copy(alpha = 0.6f), head, head + Offset(0f, (4f + 12f * left).dp.toPx()), 1.5.dp.toPx())
    drawCircle(color, 2.dp.toPx(), head)
}

private fun DrawScope.drawBurst(firework: Firework, age: Float) {
    val life = age / (AppConfig.Effects.FIREWORK_SECONDS - AppConfig.Effects.FIREWORK_RISE_SECONDS)
    val center = Offset(firework.x * size.width, firework.top * size.height)
    val radius = AppConfig.Effects.FIREWORK_RADIUS_DP.dp.toPx() * firework.size

    val flash = 1f - age / 0.35f
    if (flash > 0f) {
        val glow = Brush.radialGradient(listOf(firework.color.copy(alpha = 0.5f * flash), Color.Transparent), center, radius)
        drawCircle(glow, radius, center)
    }
    // Fast at first, then the air holds them and they only fall.
    val spread = 1f - exp(-3.5f * age)
    val fall = 14.dp.toPx() * age * age
    val alpha = (1f - life).pow(1.3f) * AppConfig.Effects.FIREWORK_ALPHA
    val width = 3.2.dp.toPx() * (1f - 0.4f * life)
    val tail = 4.dp.toPx()
    firework.sparks.forEach { spark ->
        val distance = radius * spread * spark.reach
        val at = center + Offset(spark.directionX * distance, spark.directionY * distance + fall)
        val color = (if (spark.isSecond) firework.secondColor else firework.color).copy(alpha = alpha)
        // The tail points to where it came from: the center at first, then up.
        val back = Offset(-spark.directionX * (1f - spread), -spark.directionY * (1f - spread) - age * 0.6f) * tail
        drawLine(color, at, at + back, width, StrokeCap.Round)
    }
}
