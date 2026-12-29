package com.example.crypto_tracker.ui.news

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.effects.cardColor

/** Closed cards with bars in place of the texts, so nothing jumps when the headlines arrive. Silent to TalkBack. */
@Composable
internal fun ColumnScope.NewsSkeleton() {
    val pulse by rememberInfiniteTransition(label = "newsSkeleton").animateFloat(
        initialValue = 1f,
        targetValue = AppConfig.Design.SKELETON_MIN_ALPHA,
        animationSpec = infiniteRepeatable(tween(AppConfig.Design.SKELETON_PULSE_MS), RepeatMode.Reverse),
        label = "newsSkeletonPulse"
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState(), enabled = false)
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp)
    ) {
        repeat(AppConfig.News.ARTICLES_PER_TOPIC) { index ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = groupedShape(index, AppConfig.News.ARTICLES_PER_TOPIC),
                color = cardColor(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                // Read in the layer, so the pulse only redraws.
                SkeletonCard(Modifier.graphicsLayer { alpha = pulse })
            }
        }
    }
}

@Composable
private fun SkeletonCard(modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(AppConfig.News.TOPIC_LOGO_SIZE_DP.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SkeletonLine(MaterialTheme.typography.labelMedium, widthFraction = 0.4f)
            Column {
                SkeletonLine(MaterialTheme.typography.bodyLarge, widthFraction = 0.95f)
                SkeletonLine(MaterialTheme.typography.bodyLarge, widthFraction = 0.7f)
            }
        }
    }
}

/** An empty text of [style], so the bar takes the exact height of a real line, whatever the font size. */
@Composable
private fun SkeletonLine(style: TextStyle, widthFraction: Float) {
    val color = MaterialTheme.colorScheme.surfaceContainerHighest
    Text(
        text = "",
        style = style,
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .drawBehind {
                val inset = 3.dp.toPx()
                drawRoundRect(color, Offset(0f, inset), Size(size.width, size.height - 2 * inset), CornerRadius(4.dp.toPx()))
            }
    )
}
