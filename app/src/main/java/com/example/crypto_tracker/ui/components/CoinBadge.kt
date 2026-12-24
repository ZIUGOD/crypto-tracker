package com.example.crypto_tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage

/**
 * Round coin logo from [imageUrl], or [fallbackLetter] on a tinted circle when there is none. Decorative.
 * Many logos are black on a transparent background, so dark themes put a light circle behind them.
 */
@Composable
fun CoinBadge(imageUrl: String?, fallbackLetter: String, size: Dp, modifier: Modifier = Modifier) {
    if (!imageUrl.isNullOrBlank()) {
        val backing = if (isAppDark()) MaterialTheme.colorScheme.inverseSurface else Color.Transparent
        AsyncImage(
            model = imageUrl,
            contentDescription = null, // The coin's name next to it says the same
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(backing)
        )
        return
    }
    Box(
        modifier = modifier
            .size(size)
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = fallbackLetter,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}
