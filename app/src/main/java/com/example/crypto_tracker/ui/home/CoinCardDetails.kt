package com.example.crypto_tracker.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.CompactSuffixes
import com.example.crypto_tracker.format.formatCompactPrice
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.isAppDark
import com.example.crypto_tracker.ui.components.openInApp
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.switchHaptic
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.theme.FinancialText
import com.example.crypto_tracker.ui.tour.pointedAt
import kotlinx.coroutines.launch

/** Expanded content: what can be done with the coin, its chart, summary, four market stats, the converter, its price alerts and the web-details link. */
@Composable
internal fun CardDetails(
    coin: CryptoCoin,
    isFavorite: Boolean,
    isHeld: Boolean,
    isChartLoading: Boolean,
    longChart: LongChart?,
    isPriceRecent: Boolean,
    actions: CoinCardActions,
    onCollapse: () -> Unit,
    isHoldingWanted: Boolean = false,
    alerts: @Composable () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FavoriteChip(isFavorite, actions.onToggleFavorite)
            if (HideablePart.PORTFOLIO !in LocalHiddenParts.current) AssistChip(
                onClick = actions.onEditHolding,
                modifier = if (isHoldingWanted) Modifier.pointedAt(AssistChipDefaults.shape) else Modifier,
                label = { Text(stringResource(R.string.portfolio_chip)) },
                leadingIcon = { ChipIcon(if (isHeld) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet) }
            )
            ShareChip(actions.onShare)
        }
        PriceChart(coin, isChartLoading, longChart, actions.onLoadLongChart)

        // Long-press to select and copy the description and the stats; the buttons stay out of it.
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CoinDescriptions.resFor(coin.id)?.let { CoinDescription(stringResource(it)) }
                if (HideablePart.NUMBERS !in LocalHiddenParts.current) MarketStats(coin)
            }
        }
        // Bitcoin is where most people begin, so the help for beginners is there.
        if (coin.id == CoinDescriptions.BITCOIN_ID) {
            TextButton(onClick = actions.onStartHere) { Text(stringResource(R.string.start_here_from_bitcoin)) }
        }
        CoinConverter(coin, isPriceRecent)
        alerts()
        WebDetailsLink(coin.id)
        CollapseBar(onCollapse)
    }
}

/** What an open coin card can ask for. */
class CoinCardActions(
    val onToggleFavorite: () -> Unit = {},
    val onEditHolding: () -> Unit = {},
    /** Returns when the sheet of the phone opens, or when it could not. */
    val onShare: suspend () -> Unit = {},
    val onStartHere: () -> Unit = {},
    val onLoadLongChart: () -> Unit = {}
)

/** The picture may wait for the logo of the coin, so the button says so and takes no second tap meanwhile. */
@Composable
internal fun ShareChip(onShare: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var isPreparing by remember { mutableStateOf(false) }
    AssistChip(
        onClick = {
            if (!isPreparing) {
                isPreparing = true
                scope.launch {
                    try {
                        onShare()
                    } finally {
                        isPreparing = false
                    }
                }
            }
        },
        enabled = !isPreparing,
        label = { Text(stringResource(if (isPreparing) R.string.share_preparing else R.string.share_coin)) },
        leadingIcon = { ChipIcon(Icons.Outlined.Share) }
    )
}

@Composable
private fun ChipIcon(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
}

@Composable
internal fun FavoriteChip(isFavorite: Boolean, onToggle: () -> Unit) {
    val haptics = rememberHaptics()
    FilterChip(
        selected = isFavorite,
        onClick = {
            haptics.perform(switchHaptic(!isFavorite))
            onToggle()
        },
        label = { Text(stringResource(R.string.coin_favorite)) },
        leadingIcon = {
            Icon(
                imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(FilterChipDefaults.IconSize)
            )
        }
    )
}

/** Full-width bottom edge of the open card: an up arrow that closes the details. */
@Composable
internal fun CollapseBar(onCollapse: () -> Unit) {
    IconButton(
        onClick = onCollapse,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowUp,
            contentDescription = stringResource(R.string.coin_collapse_details),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CoinDescription(text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun MarketStats(coin: CryptoCoin) {
    val locale = appLocale()
    val notAvailable = stringResource(R.string.coin_stat_not_available)
    val suffixes = compactSuffixes()
    // 2x2 grid: wider translated values ("US$ 1,63 tri") must not run into each other.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            MarketStatItem(
                R.string.coin_stat_high_24h,
                R.string.coin_stat_high_24h_explained,
                coin.shownHigh24h?.let { formatSmartPrice(it, coin.currency, locale) } ?: notAvailable,
                Modifier.weight(1f)
            )
            MarketStatItem(
                R.string.coin_stat_low_24h,
                R.string.coin_stat_low_24h_explained,
                coin.shownLow24h?.let { formatSmartPrice(it, coin.currency, locale) } ?: notAvailable,
                Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            MarketStatItem(
                R.string.coin_stat_market_cap,
                R.string.coin_stat_market_cap_explained,
                coin.marketCap?.let { formatCompactPrice(it, coin.currency, locale, suffixes) } ?: notAvailable,
                Modifier.weight(1f)
            )
            MarketStatItem(
                R.string.coin_stat_volume_24h,
                R.string.coin_stat_volume_24h_explained,
                coin.totalVolume?.let { formatCompactPrice(it, coin.currency, locale, suffixes) } ?: notAvailable,
                Modifier.weight(1f)
            )
        }
    }
}

/** One number of the market. A tap on it says, in plain words, what it means. */
@Composable
internal fun MarketStatItem(
    @StringRes label: Int,
    @StringRes explanation: Int,
    value: String,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    var isExplained by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(R.string.stat_explain), role = Role.Button) { isExplained = true }
            .heightIn(min = 48.dp),
        horizontalAlignment = alignment
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = value,
            style = FinancialText.Stat,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
    if (isExplained) StatExplanation(label, explanation, onDismiss = { isExplained = false })
}

/** What the number called [label] means, in plain words. */
@Composable
internal fun StatExplanation(@StringRes label: Int, @StringRes explanation: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(label)) },
        text = { Text(stringResource(explanation), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.stat_explain_close)) } }
    )
}

@Composable
internal fun WebDetailsLink(coinId: String) {
    val context = LocalContext.current
    val dark = isAppDark()

    FilledTonalButton(
        onClick = { openInApp(context, AppConfig.Network.COIN_DETAILS_PAGE_URL + coinId, dark) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = stringResource(R.string.coin_view_details_web))
    }
}

/** The units of large amounts in the language of the app. */
@Composable
internal fun compactSuffixes() = CompactSuffixes(
    trillion = stringResource(R.string.compact_suffix_trillion),
    billion = stringResource(R.string.compact_suffix_billion),
    million = stringResource(R.string.compact_suffix_million)
)
