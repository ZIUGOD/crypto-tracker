package com.example.crypto_tracker

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.config.AppConfig

/** How the icon of a tab moves when it is chosen and, the other way around and softer, when it is left. */
enum class IconMotion { HOP, TILT, SHAKE, TURN }

/**
 * Outlined while at rest; chosen, it fills with color, grows and makes the [IconMotion] of its tab, always coming
 * back upright. With animations switched off in Android it only changes shape.
 */
@Composable
internal fun NavigationIcon(destination: AppDestinations, selected: Boolean, contentDescription: String?) {
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "chosen"
    )
    val kick = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected == shown) return@LaunchedEffect // The first drawing of the bar is not a choice.
        shown = selected
        kick.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMediumLow),
            initialVelocity = if (selected) KICK else -KICK / 2
        )
    }

    Box(
        modifier = Modifier
            .size(AppConfig.Navigation.ICON_SIZE_DP.dp)
            .graphicsLayer {
                val scale = 1f + 0.12f * progress
                scaleX = scale
                scaleY = scale
                when (destination.motion) {
                    IconMotion.HOP -> translationY = -kick.value * 7.dp.toPx()
                    IconMotion.TILT -> rotationZ = kick.value * 22f
                    IconMotion.SHAKE -> translationX = kick.value * 6.dp.toPx()
                    IconMotion.TURN -> rotationZ = progress * 120f // The gear looks the same every 60 degrees.
                }
            }
    ) {
        val filled = progress.coerceIn(0f, 1f)
        Icon(
            imageVector = destination.icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.matchParentSize().graphicsLayer { alpha = 1f - filled }
        )
        Icon(
            imageVector = destination.selectedIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.matchParentSize().graphicsLayer { alpha = filled }
        )
    }
}

/** Speed the motion starts with; the spring then takes it to about 1 and back. */
private const val KICK = 28f
