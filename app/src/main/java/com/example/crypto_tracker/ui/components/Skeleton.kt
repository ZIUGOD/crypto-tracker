package com.example.crypto_tracker.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.config.AppConfig

// Blocks in the place of what is still loading, with its shape and size, so nothing jumps when it arrives.
// They say nothing to a screen reader: whoever shows them tells what is being loaded.

/** Fades the blocks in and out together. Read in the layer, so it only redraws. */
@Composable
internal fun Modifier.skeletonPulse(): Modifier {
    val pulse: State<Float> = rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 1f,
        targetValue = AppConfig.Design.SKELETON_MIN_ALPHA,
        animationSpec = infiniteRepeatable(tween(AppConfig.Design.SKELETON_PULSE_MS), RepeatMode.Reverse),
        label = "skeletonPulse"
    )
    return graphicsLayer { alpha = pulse.value }
}

/** A block of the size [modifier] gives it. */
@Composable
internal fun SkeletonBlock(shape: Shape, modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, shape))
}

/** An empty text of [style], so the bar takes the exact height of a real line, whatever the font size. */
@Composable
internal fun SkeletonLine(style: TextStyle, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.surfaceContainerHighest
    Text(
        text = "",
        style = style,
        modifier = modifier.drawBehind {
            val inset = 3.dp.toPx()
            drawRoundRect(color, Offset(0f, inset), Size(size.width, size.height - 2 * inset), CornerRadius(4.dp.toPx()))
        }
    )
}

@Composable
internal fun SkeletonLine(style: TextStyle, widthFraction: Float) = SkeletonLine(style, Modifier.fillMaxWidth(widthFraction))

/** A block as big as [content], which is measured but never seen or read aloud. */
@Composable
internal fun SkeletonOf(content: @Composable () -> Unit) {
    Box(
        Modifier
            .skeletonPulse()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.medium)
            .clearAndSetSemantics { }
    ) { Box(Modifier.alpha(0f)) { content() } }
}
