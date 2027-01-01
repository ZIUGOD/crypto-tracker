package com.example.crypto_tracker.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.ChartPeriod
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.changeOver
import com.example.crypto_tracker.format.chartHeights
import com.example.crypto_tracker.format.chartPointAt
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.format.roundedChange
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.SkeletonBlock
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.skeletonPulse
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.ui.theme.CreditText
import com.example.crypto_tracker.ui.theme.FinancialText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Trend of the last 24 hours, 7 or 30 days, as the user picks (24 hours only while the numbers are hidden). Holding a finger on it shows the price of that moment in
 * place of the title. The high and low are in the stats below it, since hourly samples miss the real ones. Its room is the same with and without prices, so the card does
 * not jump when they arrive.
 *
 * @param isDayLoading Whether the prices of the last 24 hours are on their way.
 * @param longChart The longer history of [coin], or null while it was not asked for.
 * @param onLoadLongChart Called when it is needed.
 */
@Composable
internal fun PriceChart(
    coin: CryptoCoin,
    isDayLoading: Boolean,
    longChart: LongChart?,
    onLoadLongChart: () -> Unit,
    chartHeight: Dp = AppConfig.Design.PRICE_CHART_HEIGHT_DP.dp
) {
    if (!AppConfig.Market.SHOW_PRICE_CHART) return
    var picked by rememberSaveable(coin.id) { mutableStateOf(ChartPeriod.DAY) }
    val onlyDay = HideablePart.NUMBERS in LocalHiddenParts.current
    val period = if (onlyDay) ChartPeriod.DAY else picked
    val isDay = period == ChartPeriod.DAY
    LaunchedEffect(isDay, coin.id, coin.currency) { if (!isDay) onLoadLongChart() }

    // In another currency it is still the one from before a change in Settings.
    val history = (longChart as? LongChart.Ready)?.history?.takeIf { it.currency == coin.currency }
    // The histories lag the spot price by up to an hour, so the line ends at the current price.
    val points = remember(history, period) { if (isDay) emptyList() else history?.pointsOf(period).orEmpty() }
    val prices = remember(coin.priceHistory24h, coin.currentPrice, points, period) {
        (if (isDay) coin.priceHistory24h else points.map { it.price }).let { if (it.isEmpty()) it else it + coin.currentPrice }
    }
    val heights = remember(prices) { chartHeights(prices) }
    val change = if (isDay) coin.priceChangePercentage24h else changeOver(prices) ?: 0.0
    // Same sign rule as the 24h change pill, so the two never disagree.
    val color = if (roundedChange(change) >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val title = stringResource(period.titleRes)
    val description = stringResource(R.string.coin_chart_description, coin.name, title)
    val locale = appLocale()
    val haptics = rememberHaptics()

    /** The point under the finger, while it is held on the chart. */
    var held by remember(coin.id, period) { mutableStateOf<Int?>(null) }
    val shown = held?.coerceAtMost(prices.lastIndex)?.takeIf { it >= 0 }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = when {
                    shown == null -> title
                    shown == prices.lastIndex -> stringResource(R.string.coin_chart_end)
                    // These come without their times, only one per hour.
                    isDay -> stringResource(R.string.coin_chart_hours_earlier, prices.lastIndex - shown)
                    else -> momentLabel(points[shown].atMillis, locale)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            // The change of the day is in the card's header. An empty text keeps the height of the line.
            Text(
                text = when {
                    shown != null -> formatSmartPrice(prices[shown], coin.currency, locale)
                    isDay || prices.isEmpty() -> ""
                    else -> formatChange(change, locale)
                },
                style = FinancialText.Change,
                color = if (shown != null) MaterialTheme.colorScheme.onSurface else color
            )
        }
        val markColor = MaterialTheme.colorScheme.onSurfaceVariant
        val area = Modifier
            .fillMaxWidth()
            .heightIn(min = chartHeight)
        when {
            prices.isNotEmpty() -> Canvas(
                modifier = area
                    .height(chartHeight)
                    .semantics { contentDescription = description }
                    // Only after a long press, so the list still scrolls under a finger that starts on the chart.
                    .pointerInput(coin.id, period, prices.size) {
                        fun hold(x: Float) {
                            held = chartPointAt(x, size.width.toFloat(), dotRadius(), prices.size)
                        }
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptics.perform(Haptic.SELECT)
                                hold(it.x)
                            },
                            onDragEnd = { held = null },
                            onDragCancel = { held = null },
                            onDrag = { change, _ ->
                                change.consume()
                                hold(change.position.x)
                            }
                        )
                    }
            ) { drawTrend(heights, color, shown, markColor) }
            if (isDay) isDayLoading else longChart != LongChart.Failed && history == null ->
                // Only a block: a line would look like a price.
                Box(modifier = area, contentAlignment = Alignment.Center) {
                    SkeletonBlock(MaterialTheme.shapes.medium, Modifier.matchParentSize().skeletonPulse())
                    Text(
                        text = stringResource(R.string.coin_chart_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            else -> NoChart(
                message = stringResource(if (!isDay && history != null) R.string.coin_chart_too_new else R.string.coin_chart_unavailable),
                onRetry = onLoadLongChart.takeIf { !isDay && history == null },
                modifier = area
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (prices.isNotEmpty()) AxisLabel(stringResource(period.startRes))
            ProviderCredit(Modifier.weight(1f))
            if (prices.isNotEmpty()) AxisLabel(stringResource(R.string.coin_chart_end))
        }
        if (!onlyDay) PeriodPicker(period, onPick = { picked = it })
    }
}

private val ChartPeriod.titleRes: Int
    get() = when (this) {
        ChartPeriod.DAY -> R.string.coin_chart_title
        ChartPeriod.WEEK -> R.string.coin_chart_title_7d
        ChartPeriod.MONTH -> R.string.coin_chart_title_30d
    }

private val ChartPeriod.startRes: Int
    get() = when (this) {
        ChartPeriod.DAY -> R.string.coin_chart_start
        ChartPeriod.WEEK -> R.string.coin_chart_start_7d
        ChartPeriod.MONTH -> R.string.coin_chart_start_30d
    }

private val ChartPeriod.labelRes: Int
    get() = when (this) {
        ChartPeriod.DAY -> R.string.coin_chart_24h
        ChartPeriod.WEEK -> R.string.coin_chart_7d
        ChartPeriod.MONTH -> R.string.coin_chart_30d
    }

@Composable
private fun PeriodPicker(selected: ChartPeriod, onPick: (ChartPeriod) -> Unit) {
    val haptics = rememberHaptics()
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        ChartPeriod.entries.forEachIndexed { index, period ->
            SegmentedButton(
                selected = period == selected,
                onClick = {
                    if (period != selected) haptics.perform(Haptic.SELECT)
                    onPick(period)
                },
                shape = SegmentedButtonDefaults.itemShape(index, ChartPeriod.entries.size),
                icon = {},
                label = { Text(stringResource(period.labelRes), maxLines = 1) }
            )
        }
    }
}

@Composable
private fun NoChart(message: String, onRetry: (() -> Unit)?, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) TextButton(onClick = onRetry) { Text(stringResource(R.string.home_try_again)) }
    }
}

/**
 * CoinGecko's API terms (4.3) ask for these words near its data, in a readable size of 10 or more. Between the two ends of
 * the axis they take no room of their own. Only the words: the link to its page is in Settings, so nobody leaves the coin
 * by accident.
 */
@Composable
private fun ProviderCredit(modifier: Modifier) {
    Text(
        text = stringResource(R.string.data_by_coingecko),
        modifier = modifier.padding(horizontal = 4.dp),
        style = CreditText,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun AxisLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** "Dec 21, 3:00 PM", in the order of the language and the clock of the phone. */
@Composable
private fun momentLabel(atMillis: Long, locale: Locale): String {
    val skeleton = if (DateFormat.is24HourFormat(LocalContext.current)) "MMMdHm" else "MMMdhm"
    val format = remember(skeleton, locale) { SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale) }
    return format.format(Date(atMillis))
}

private fun Density.dotRadius(): Float = AppConfig.Design.PRICE_CHART_LINE_DP.dp.toPx() * 2

/**
 * Line, soft fill under it and a dot on the latest price, or on the point [held] with a line of [markColor] through it.
 * Needs at least two [heights].
 */
internal fun DrawScope.drawTrend(heights: List<Float>, color: Color, held: Int? = null, markColor: Color = color) {
    val lineWidth = AppConfig.Design.PRICE_CHART_LINE_DP.dp.toPx()
    val dotRadius = dotRadius()
    // Inset by the dot radius so neither the dot nor the line is clipped at the edges.
    val width = size.width - dotRadius * 2
    val height = size.height - dotRadius * 2
    val points = heights.mapIndexed { index, value ->
        Offset(dotRadius + width * index / (heights.size - 1), dotRadius + height * (1f - value))
    }
    val line = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    val fill = Path().apply {
        addPath(line)
        lineTo(points.last().x, size.height)
        lineTo(points.first().x, size.height)
        close()
    }
    drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = AppConfig.Design.PRICE_CHART_FILL_ALPHA), Color.Transparent)))
    drawPath(line, color, style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val marked = if (held == null) points.last() else points[held.coerceAtMost(points.lastIndex)]
    if (held != null) drawLine(markColor, Offset(marked.x, 0f), Offset(marked.x, size.height), strokeWidth = lineWidth / 2)
    drawCircle(color, radius = dotRadius, center = marked)
}
