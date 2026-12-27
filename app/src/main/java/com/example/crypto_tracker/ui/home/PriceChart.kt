package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.ChartPeriod
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.changeOver
import com.example.crypto_tracker.format.chartHeights
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.roundedChange
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.theme.FinancialText

/**
 * Trend of the last 24 hours, 7 or 30 days, as the user picks. It shows shape only: exact values are in the stats below
 * it, since hourly samples miss the real high and low. Its room is the same with and without prices, so the card does
 * not jump when they arrive.
 *
 * @param isDayLoading Whether the prices of the last 24 hours are on their way.
 * @param longChart The longer history of [coin], or null while it was not asked for.
 * @param onLoadLongChart Called when it is needed.
 */
@Composable
internal fun PriceChart(coin: CryptoCoin, isDayLoading: Boolean, longChart: LongChart?, onLoadLongChart: () -> Unit) {
    if (!AppConfig.Market.SHOW_PRICE_CHART) return
    var period by rememberSaveable(coin.id) { mutableStateOf(ChartPeriod.DAY) }
    val isDay = period == ChartPeriod.DAY
    LaunchedEffect(isDay, coin.id, coin.currency) { if (!isDay) onLoadLongChart() }

    // In another currency it is still the one from before a change in Settings.
    val history = (longChart as? LongChart.Ready)?.history?.takeIf { it.currency == coin.currency }
    // The histories lag the spot price by up to an hour, so the line ends at the current price.
    val prices = remember(coin.priceHistory24h, coin.currentPrice, history, period) {
        (if (isDay) coin.priceHistory24h else history?.pricesOf(period).orEmpty()).let { if (it.isEmpty()) it else it + coin.currentPrice }
    }
    val heights = remember(prices) { chartHeights(prices) }
    val change = if (isDay) coin.priceChangePercentage24h else changeOver(prices) ?: 0.0
    // Same sign rule as the 24h change pill, so the two never disagree.
    val color = if (roundedChange(change) >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val title = stringResource(period.titleRes)
    val description = stringResource(R.string.coin_chart_description, coin.name, title)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            // That of the day is in the card's header.
            if (!isDay && prices.isNotEmpty()) {
                Text(text = formatChange(change, appLocale()), style = FinancialText.Change, color = color)
            }
        }
        val area = Modifier
            .fillMaxWidth()
            .heightIn(min = AppConfig.Design.PRICE_CHART_HEIGHT_DP.dp)
        when {
            prices.isNotEmpty() -> Canvas(
                modifier = area
                    .height(AppConfig.Design.PRICE_CHART_HEIGHT_DP.dp)
                    .semantics { contentDescription = description }
            ) { drawTrend(heights, color) }
            if (isDay) isDayLoading else longChart != LongChart.Failed && history == null ->
                Box(modifier = area, contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            else -> NoChart(
                message = stringResource(if (!isDay && history != null) R.string.coin_chart_too_new else R.string.coin_chart_unavailable),
                onRetry = onLoadLongChart.takeIf { !isDay && history == null },
                modifier = area
            )
        }
        if (prices.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AxisLabel(stringResource(period.startRes))
                AxisLabel(stringResource(R.string.coin_chart_end))
            }
        }
        PeriodPicker(period, onPick = { period = it })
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

@Composable
private fun AxisLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Line, soft fill under it and a dot on the latest price. Needs at least two [heights]. */
private fun DrawScope.drawTrend(heights: List<Float>, color: Color) {
    val lineWidth = AppConfig.Design.PRICE_CHART_LINE_DP.dp.toPx()
    val dotRadius = lineWidth * 2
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
    drawCircle(color, radius = dotRadius, center = points.last())
}
