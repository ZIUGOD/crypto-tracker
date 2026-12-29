package com.example.crypto_tracker.ui.news

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.SkeletonBlock
import com.example.crypto_tracker.ui.components.SkeletonLine
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.skeletonPulse
import com.example.crypto_tracker.ui.effects.cardColor

/** Closed cards with bars in place of the texts, so nothing jumps when the headlines arrive. Silent to TalkBack. */
@Composable
internal fun ColumnScope.NewsSkeleton() {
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
                SkeletonCard(Modifier.skeletonPulse())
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
        SkeletonBlock(CircleShape, Modifier.size(AppConfig.News.TOPIC_LOGO_SIZE_DP.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SkeletonLine(MaterialTheme.typography.labelMedium, widthFraction = 0.4f)
            Column {
                SkeletonLine(MaterialTheme.typography.bodyLarge, widthFraction = 0.95f)
                SkeletonLine(MaterialTheme.typography.bodyLarge, widthFraction = 0.7f)
            }
        }
    }
}
