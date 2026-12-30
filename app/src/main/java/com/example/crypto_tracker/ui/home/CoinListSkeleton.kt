package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.SkeletonBlock
import com.example.crypto_tracker.ui.components.SkeletonLine
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.skeletonPulse
import com.example.crypto_tracker.ui.effects.cardColor
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.ui.theme.FinancialText

/**
 * The first list on its way: the name of the app, the market summary, the search bar and the closed cards, where [CoinList] puts them.
 *
 * @param hasIndex Whether the mood of the market is known or may still come.
 */
@Composable
internal fun ColumnScope.CoinListSkeleton(showSummary: Boolean, hasIndex: Boolean) {
    val description = stringResource(R.string.home_loading)
    val hidden = LocalHiddenParts.current
    val rows = if (HideablePart.RANKING in hidden || HideablePart.OTHER_COINS in hidden) 1 else AppConfig.Design.SKELETON_COIN_ROWS
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState(), enabled = false)
            .clearAndSetSemantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp)
    ) {
        Column {
            AppTitle()
            if (showSummary) MarketSummary(index = null, total = null, isIndexLoading = hasIndex, isTotalLoading = HideablePart.OTHER_COINS !in hidden)
            if (HideablePart.OTHER_COINS in hidden) Spacer(Modifier.height(8.dp)) else Surface(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .fillMaxWidth()
                    .height(AppConfig.Design.SEARCH_BAR_HEIGHT_DP.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {}
        }
        repeat(rows) { index ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = groupedShape(index, rows),
                color = cardColor(MaterialTheme.colorScheme.surfaceContainer)
            ) { SkeletonRow(Modifier.skeletonPulse()) }
        }
    }
}

/** The same measures as the closed [CryptoRankCard]. */
@Composable
private fun SkeletonRow(modifier: Modifier) {
    val stacked = isCoinRowStacked()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .heightIn(min = 48.dp), // The switch, with the room every control has for a finger
        horizontalArrangement = Arrangement.spacedBy(AppConfig.Design.COIN_ROW_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeletonLine(FinancialText.Rank, Modifier.widthIn(min = AppConfig.Design.RANK_MIN_WIDTH_DP.dp))
        SkeletonBlock(CircleShape, Modifier.size(AppConfig.Design.COIN_LOGO_SIZE_DP.dp))
        Column(modifier = Modifier.weight(1f)) {
            SkeletonLine(MaterialTheme.typography.bodyLarge, widthFraction = 0.7f)
            SkeletonLine(MaterialTheme.typography.bodyMedium, widthFraction = 0.35f)
            if (stacked) PriceLines(Alignment.Start)
        }
        if (!stacked) PriceLines(Alignment.End)
        SkeletonBlock(CircleShape, Modifier.size(width = 40.dp, height = 24.dp))
    }
}

@Composable
private fun PriceLines(alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SkeletonLine(FinancialText.Price, Modifier.width(88.dp))
        SkeletonLine(FinancialText.Change, Modifier.padding(vertical = 2.dp).width(56.dp))
    }
}
