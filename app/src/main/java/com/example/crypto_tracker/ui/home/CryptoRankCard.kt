package com.example.crypto_tracker.ui.home

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.format.formatTimeOfDay
import com.example.crypto_tracker.format.roundedChange
import com.example.crypto_tracker.ui.components.AppSwitch
import com.example.crypto_tracker.ui.components.CoinBadge
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.effects.cardColor
import com.example.crypto_tracker.ui.theme.FinancialText
import com.example.crypto_tracker.ui.tour.TourStep
import com.example.crypto_tracker.ui.tour.tourTarget
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

// Smooth, unhurried curves; durations come from AppConfig.Design. The fade trails the size on the way
// in (text appears once there is room) and leads it on the way out (text is gone before the card closes).
internal val ExpandSizeSpec = tween<IntSize>(AppConfig.Design.CARD_EXPAND_DURATION_MS, easing = FastOutSlowInEasing)
internal val ExpandFadeSpec = tween<Float>(
    AppConfig.Design.CARD_EXPAND_DURATION_MS,
    delayMillis = AppConfig.Design.CARD_EXPAND_DURATION_MS / 5,
    easing = LinearOutSlowInEasing
)
internal val CollapseSizeSpec = tween<IntSize>(AppConfig.Design.CARD_COLLAPSE_DURATION_MS, easing = FastOutSlowInEasing)
internal val CollapseFadeSpec = tween<Float>(AppConfig.Design.CARD_COLLAPSE_DURATION_MS * 2 / 3, easing = FastOutLinearInEasing)

/** What opening or closing a card feels like. */
internal fun expandHaptic(expanding: Boolean): Haptic = if (expanding) Haptic.EXPAND else Haptic.COLLAPSE

/**
 * One row of the market ranking. Collapsed: rank, logo, name, price, 24h change and the pin switch.
 * Expanded: summary, market stats and a link to the coin's web page.
 *
 * @param isChartLoading Whether the price chart is on its way, so its place is kept.
 * @param isPriceRecent False when the price is a saved one, which the converter then tells.
 * @param isNotified Whether the coin is pinned to the notification bar.
 * @param isFavorite Whether the coin has a star, shown beside its symbol and set among the details.
 * @param isHeld Whether the coin is in the user's portfolio.
 * @param longChart Its 7 and 30 day history, or null while it was not asked for.
 * @param actions What can be done from the details.
 * @param onToggleExpand Called when the header (everything the closed card shows) is tapped, to open or close
 * the card, and by the collapse arrow at the bottom. Taps on the details do nothing, so text can be selected.
 * @param onToggleNotification Called when the pin switch is toggled.
 * @param shape Corners of the card, given by its position in the list.
 * @param isTourExample Whether the tour of the app points at this card.
 * @param isHoldingWanted Whether the portfolio guide points at the portfolio button among the details.
 * @param alerts The coin's price alerts, shown among the details.
 */
@Composable
fun CryptoRankCard(
    coin: CryptoCoin,
    isNotified: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleNotification: () -> Unit,
    shape: Shape,
    isFavorite: Boolean = false,
    isHeld: Boolean = false,
    actions: CoinCardActions = CoinCardActions(),
    isChartLoading: Boolean = false,
    longChart: LongChart? = null,
    isPriceRecent: Boolean = true,
    isTourExample: Boolean = false,
    isHoldingWanted: Boolean = false,
    modifier: Modifier = Modifier,
    alerts: @Composable () -> Unit = {}
) {
    val haptics = rememberHaptics()
    val toggleExpand = {
        haptics.perform(expandHaptic(expanding = !isExpanded))
        onToggleExpand()
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = cardColor(if (isExpanded) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column {
            CardSummary(coin, isNotified, isFavorite, isExpanded, isTourExample, toggleExpand, onToggleNotification)
            // The card grows/shrinks with the details (no separate animateContentSize, which would fight it).
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = ExpandSizeSpec) + fadeIn(animationSpec = ExpandFadeSpec),
                exit = shrinkVertically(animationSpec = CollapseSizeSpec) + fadeOut(animationSpec = CollapseFadeSpec)
            ) {
                CardDetails(
                    coin, isFavorite, isHeld, isChartLoading, longChart, isPriceRecent, actions,
                    onCollapse = toggleExpand,
                    isHoldingWanted = isHoldingWanted,
                    alerts = alerts
                )
            }
        }
    }
}

/** With large fonts or narrow windows the price moves under the name, so neither gets squeezed. */
@Composable
internal fun isCoinRowStacked(): Boolean {
    val density = LocalDensity.current
    val windowWidth = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    return density.fontScale >= AppConfig.Design.COIN_ROW_STACK_FONT_SCALE ||
        windowWidth < AppConfig.Design.COIN_ROW_STACK_BELOW_WIDTH_DP.dp
}

@Composable
private fun CardSummary(
    coin: CryptoCoin,
    isNotified: Boolean,
    isFavorite: Boolean,
    isExpanded: Boolean,
    isTourExample: Boolean,
    onToggleExpand: () -> Unit,
    onToggleNotification: () -> Unit
) {
    val stacked = isCoinRowStacked()

    Row(
        modifier = (if (isTourExample) Modifier.tourTarget(TourStep.COIN) else Modifier)
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(if (isExpanded) R.string.coin_collapse_details else R.string.coin_expand_details),
                onClick = onToggleExpand
            )
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(AppConfig.Design.COIN_ROW_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RankNumber(coin.rank)
        CoinLogo(coin)
        // The name side yields to the price: long names/prices (e.g. "US$ 81.239,00") never overlap.
        Column(modifier = Modifier.weight(1f)) {
            CoinTitle(coin, isFavorite, isExpanded)
            if (stacked) PriceColumn(coin, Alignment.Start)
        }
        if (!stacked) PriceColumn(coin, Alignment.End)
        PinSwitch(
            coin.name, isNotified, onToggleNotification,
            modifier = if (isTourExample) Modifier.tourTarget(TourStep.BELL) else Modifier
        )
    }
}

/** Position in the ranking, plain: the colors of the row belong to the coin and its change. */
@Composable
private fun RankNumber(rank: Int) {
    Text(
        text = if (rank > 0) "$rank" else "–",
        style = FinancialText.Rank,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.widthIn(min = AppConfig.Design.RANK_MIN_WIDTH_DP.dp) // Room for three digits, so every row starts at the same place.
    )
}

/** Remote logo, or the first letter of the symbol when none is available. */
@Composable
private fun CoinLogo(coin: CryptoCoin) {
    CoinBadge(coin.imageUrl, coin.symbol.take(1), AppConfig.Design.COIN_LOGO_SIZE_DP.dp)
}

@Composable
private fun CoinTitle(coin: CryptoCoin, isFavorite: Boolean, isExpanded: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = coin.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(4.dp))
        // One arrow that turns over, in step with the card, instead of swapping two icons.
        val arrowRotation by animateFloatAsState(
            targetValue = if (isExpanded) 180f else 0f,
            animationSpec = tween(
                if (isExpanded) AppConfig.Design.CARD_EXPAND_DURATION_MS else AppConfig.Design.CARD_COLLAPSE_DURATION_MS,
                easing = FastOutSlowInEasing
            ),
            label = "arrowRotation"
        )
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = null, // Only shows the state; the header it sits in announces the action.
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(18.dp)
                .rotate(arrowRotation)
        )
    }
    // The star goes here, where there is room, so it never cuts the name short.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = coin.symbol,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isFavorite) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = stringResource(R.string.coin_favorite),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun PriceColumn(coin: CryptoCoin, alignment: Alignment.Horizontal) {
    val locale = appLocale()
    val label = remember(coin.currentPrice, coin.currency, locale) { formatSmartPrice(coin.currentPrice, coin.currency, locale) }
    Column(horizontalAlignment = alignment) {
        AnimatedContent(
            targetState = label,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "priceAnimation"
        ) { price -> PriceText(price, isOld = coin.priceAtMillis != null) }
        Spacer(modifier = Modifier.height(2.dp))
        if (coin.priceAtMillis == null) ChangePill(coin.priceChangePercentage24h, locale) else PriceTime(coin.priceAtMillis, locale)
    }
}

@Composable
private fun PriceText(price: String, isOld: Boolean) {
    Text(
        text = price,
        style = FinancialText.Price,
        color = with(MaterialTheme.colorScheme) { if (isOld) onSurfaceVariant else onSurface },
        maxLines = 1,
        // Shrinks instead of breaking a long price in two with the largest text sizes.
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = FinancialText.Price.fontSize)
    )
}

/** In place of the change, for a price older than the others. It is less than a day old, so the hour is enough. */
@Composable
internal fun PriceTime(atMillis: Long, locale: Locale) {
    val time = Instant.ofEpochMilli(atMillis).atZone(ZoneId.systemDefault())
    val label = formatTimeOfDay(time.hour * 60 + time.minute, DateFormat.is24HourFormat(LocalContext.current), locale)
    Text(
        text = stringResource(R.string.coin_price_saved, label),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** 24h change. Direction is conveyed by arrow + sign, never by color alone. */
@Composable
internal fun ChangePill(percent: Double, locale: Locale) {
    val isPositive = roundedChange(percent) >= 0
    val arrow = if (isPositive) "▲" else "▼"
    // Formatting allocates; redo it only when the value or language changes, not on every recomposition.
    val label = remember(percent, locale) { "$arrow ${formatChange(percent, locale)}" }

    Surface(
        shape = CircleShape,
        color = if (isPositive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
    ) {
        Text(
            text = label,
            style = FinancialText.Change,
            color = if (isPositive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

/** Pins the coin to the notification bar; the thumb shows a bell when pinned and a crossed-out bell when not. */
@Composable
internal fun PinSwitch(coinName: String, isNotified: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.coin_pin_notification, coinName)
    AppSwitch(
        checked = isNotified,
        onCheckedChange = { onToggle() },
        modifier = modifier.shrunk(AppConfig.Design.COIN_SWITCH_SCALE).semantics { contentDescription = description },
        checkedIcon = Icons.Default.Notifications,
        uncheckedIcon = Icons.Outlined.NotificationsOff,
        hapticOnTap = false // Over the limit the pin is refused; HomeScreen plays the outcome.
    )
}

/** Drawn smaller and also taking less room in width; the height stays, so it is as easy to hit. */
private fun Modifier.shrunk(scale: Float) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val width = (placeable.width * scale).roundToInt()
    layout(width, placeable.height) {
        placeable.placeWithLayer((width - placeable.width) / 2, 0) {
            scaleX = scale
            scaleY = scale
        }
    }
}
