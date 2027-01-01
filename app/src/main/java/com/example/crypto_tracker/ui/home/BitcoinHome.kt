package com.example.crypto_tracker.ui.home

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.crypto_tracker.LocalBarRoom
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.repository.FearGreed
import com.example.crypto_tracker.format.formatAmount
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.formatCompactPrice
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.CoinBadge
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.LinkCard
import com.example.crypto_tracker.ui.components.SkeletonBlock
import com.example.crypto_tracker.ui.components.SkeletonLine
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.skeletonPulse
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.ui.theme.FinancialText
import com.example.crypto_tracker.ui.tour.TourStep
import com.example.crypto_tracker.ui.tour.pointedAt
import com.example.crypto_tracker.ui.tour.tourTarget

/**
 * Home while Bitcoin is the only coin of the app: everything about it in sight, with nothing to open first.
 *
 * @param isPriceRecent False when the price is a saved one.
 * @param holding How much of it the user has, or null.
 * @param isChoosing Whether the portfolio guide points at the portfolio here.
 * @param onChartWanted Called while the chart of the day is missing.
 */
@Composable
internal fun BitcoinHome(
    state: HomeUiState.Success,
    coin: CryptoCoin,
    isNotified: Boolean,
    isFavorite: Boolean,
    holding: Holding?,
    isChartLoading: Boolean,
    longChart: LongChart?,
    isPriceRecent: Boolean,
    onToggleNotification: () -> Unit,
    onChartWanted: () -> Unit,
    actions: CoinCardActions,
    topRequests: Int,
    showSummary: Boolean,
    fearGreed: FearGreed?,
    isFearGreedLoading: Boolean,
    isChoosing: Boolean,
    alerts: @Composable () -> Unit
) {
    val hidden = LocalHiddenParts.current
    val scroll = rememberScrollState()

    // Each new price is another chance for a chart that did not come.
    val isChartMissing = coin.priceHistory24h.isEmpty()
    LaunchedEffect(state.fetchedAtMillis, coin.currency, isChartMissing) { if (isChartMissing) onChartWanted() }

    // Those made before this screen was shown are not for it.
    var handledTopRequests by remember { mutableIntStateOf(topRequests) }
    LaunchedEffect(topRequests) {
        if (topRequests == handledTopRequests) return@LaunchedEffect
        handledTopRequests = topRequests
        scroll.animateScrollTo(0)
    }

    Box(modifier = Modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(AppConfig.Design.BITCOIN_SECTION_GAP_DP.dp)
        ) {
            AppTitle()
            PriceCard(coin, isNotified, isFavorite, isChartLoading, longChart, onToggleNotification, actions)
            if (HideablePart.NUMBERS !in hidden) MarketNumbers(coin)
            if (HideablePart.PORTFOLIO !in hidden) HoldingCard(coin, holding, isChoosing, actions.onEditHolding)
            GroupCard { Padded { CoinConverter(coin, isPriceRecent) } }
            if (HideablePart.ALERTS !in hidden) GroupCard { Padded { alerts() } }
            if (showSummary && (fearGreed != null || isFearGreedLoading)) GroupCard {
                MarketSummary(
                    index = fearGreed,
                    total = null, // Bitcoin alone is not the market.
                    isIndexLoading = isFearGreedLoading,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)
                )
            }
            GroupCard {
                Padded {
                    CoinDescriptions.resFor(coin.id)?.let {
                        SelectionContainer {
                            Text(
                                text = stringResource(it),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = actions.onStartHere) { Text(stringResource(R.string.start_here_from_bitcoin)) }
                    WebDetailsLink(coin.id)
                }
            }
            // Room at the end for the bar and the pill, so they never hide the last card.
            Box(Modifier.height(LocalBarRoom.current + if (state.isStale) 56.dp else AppConfig.Design.SCREEN_MARGIN_DP.dp))
        }
        AnimatedVisibility(
            visible = state.isStale,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBarRoom.current + 12.dp),
            enter = fadeIn(),
            exit = fadeOut()
        ) { SavedDataPill(state.lastUpdated) }
    }
}

@Composable
private fun Padded(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** The price as the largest thing of the screen, its chart and where it is between the low and the high of the day. */
@Composable
private fun PriceCard(
    coin: CryptoCoin,
    isNotified: Boolean,
    isFavorite: Boolean,
    isChartLoading: Boolean,
    longChart: LongChart?,
    onToggleNotification: () -> Unit,
    actions: CoinCardActions
) {
    val locale = appLocale()
    GroupCard(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Padded {
            Column(modifier = Modifier.tourTarget(TourStep.COIN)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoinBadge(coin.imageUrl, coin.symbol.take(1), AppConfig.Design.BITCOIN_LOGO_SIZE_DP.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(coin.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(coin.symbol, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PinSwitch(coin.name, isNotified, onToggleNotification, Modifier.tourTarget(TourStep.BELL))
                }
                val style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum")
                AnimatedContent(
                    targetState = formatSmartPrice(coin.currentPrice, coin.currency, locale),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "bitcoinPrice"
                ) { price ->
                    Text(
                        text = price,
                        style = style,
                        color = with(MaterialTheme.colorScheme) { if (coin.priceAtMillis != null) onSurfaceVariant else onSurface },
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(),
                        // Smaller instead of cut, which would read as another number.
                        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = style.fontSize)
                    )
                }
                if (coin.priceAtMillis != null) PriceTime(coin.priceAtMillis, locale)
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChangePill(coin.priceChangePercentage24h, locale)
                    Text(
                        text = stringResource(R.string.coin_chart_24h),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            PriceChart(coin, isChartLoading, longChart, actions.onLoadLongChart, AppConfig.Design.BITCOIN_CHART_HEIGHT_DP.dp)
            if (HideablePart.NUMBERS !in LocalHiddenParts.current) DayRange(coin)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FavoriteChip(isFavorite, actions.onToggleFavorite)
                ShareChip(actions.onShare)
            }
        }
    }
}

private class MarketNumber(@param:StringRes val label: Int, @param:StringRes val explanation: Int, val value: String)

/** One number in each line. Those the provider did not send are left out. */
@Composable
private fun MarketNumbers(coin: CryptoCoin) {
    val locale = appLocale()
    val suffixes = compactSuffixes()
    val numbers = listOfNotNull(
        coin.priceChangePercentage30d?.let {
            MarketNumber(R.string.coin_chart_title_30d, R.string.coin_stat_change_30d_explained, formatChange(it, locale))
        },
        coin.marketCap?.let {
            MarketNumber(R.string.coin_stat_market_cap, R.string.coin_stat_market_cap_explained, formatCompactPrice(it, coin.currency, locale, suffixes))
        },
        coin.totalVolume?.let {
            MarketNumber(R.string.coin_stat_volume_24h, R.string.coin_stat_volume_24h_explained, formatCompactPrice(it, coin.currency, locale, suffixes))
        }
    )
    if (numbers.isEmpty()) return
    CardGroup {
        numbers.forEachIndexed { index, number -> NumberRow(number, index, numbers.size) }
    }
}

@Composable
private fun NumberRow(number: MarketNumber, index: Int, count: Int) {
    var isExplained by rememberSaveable(number.label) { mutableStateOf(false) }
    GroupCard(shape = groupedShape(index, count)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.stat_explain), role = Role.Button) { isExplained = true }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(number.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(text = number.value, style = FinancialText.Price, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End)
        }
    }
    if (isExplained) StatExplanation(number.label, number.explanation, onDismiss = { isExplained = false })
}

/** What the user has and what it is worth now, or how to note it down. */
@Composable
private fun HoldingCard(coin: CryptoCoin, holding: Holding?, isPointedAt: Boolean, onEdit: () -> Unit) {
    val locale = appLocale()
    val shape = groupedShape(0, 1)
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(isPointedAt) { if (isPointedAt) place.bringIntoView() }
    Box(modifier = Modifier.bringIntoViewRequester(place).then(if (isPointedAt) Modifier.pointedAt(shape) else Modifier)) {
        LinkCard(
            icon = Icons.Outlined.AccountBalanceWallet,
            title = stringResource(R.string.portfolio_title),
            description = if (holding == null) stringResource(R.string.bitcoin_holding_empty)
            else "${formatAmount(holding.amount, locale)} ${coin.symbol} · ${formatSmartPrice(holding.amount * coin.currentPrice, coin.currency, locale)}",
            trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            shape = shape,
            onClick = onEdit
        )
    }
}

/** The first price on its way: the card of the price, where [BitcoinHome] puts it. */
@Composable
internal fun ColumnScope.BitcoinHomeSkeleton() {
    val description = stringResource(R.string.home_loading)
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState(), enabled = false)
            .clearAndSetSemantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(AppConfig.Design.BITCOIN_SECTION_GAP_DP.dp)
    ) {
        AppTitle()
        GroupCard(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(modifier = Modifier.padding(16.dp).skeletonPulse(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkeletonBlock(CircleShape, Modifier.size(AppConfig.Design.BITCOIN_LOGO_SIZE_DP.dp))
                    SkeletonLine(MaterialTheme.typography.titleMedium, widthFraction = 0.4f)
                }
                SkeletonLine(MaterialTheme.typography.displaySmall, widthFraction = 0.7f)
                SkeletonLine(FinancialText.Change, widthFraction = 0.25f)
                SkeletonBlock(MaterialTheme.shapes.medium, Modifier.fillMaxWidth().height(AppConfig.Design.BITCOIN_CHART_HEIGHT_DP.dp))
                SkeletonBlock(CircleShape, Modifier.fillMaxWidth().height(40.dp))
            }
        }
    }
}
