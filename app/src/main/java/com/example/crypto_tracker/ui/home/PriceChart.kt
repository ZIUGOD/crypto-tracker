package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin

/**
 * Trend of the last 24 hours. It shows shape only: exact values are in the stats below it, since
 * hourly samples miss the real high and low. Draws nothing for a coin without history.
 */
@Composable
internal fun PriceChart(coin: CryptoCoin) {
    if (!AppConfig.Market.SHOW_PRICE_CHART || coin.priceHistory24h.isEmpty()) return
    // The history lags the spot price by up to an hour, so the line ends at the current price.
    val heights = remember(coin.priceHistory24h, coin.currentPriceUsd) {
        chartHeights(coin.priceHistory24h + coin.currentPriceUsd)
    }
    // Same sign rule as the 24h change pill, so the two never disagree.
    val color = if (coin.priceChangePercentage24h >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val description = stringResource(R.string.coin_chart_description, coin.name)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.coin_chart_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppConfig.Design.PRICE_CHART_HEIGHT_DP.dp)
                .semantics { contentDescription = description }
        ) { drawTrend(heights, color) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            AxisLabel(stringResource(R.string.coin_chart_start))
            AxisLabel(stringResource(R.string.coin_chart_end))
        }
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

/**
 * Maps prices to heights from 0 (bottom) to 1 (top). The vertical range never shrinks below
 * [AppConfig.Design.PRICE_CHART_MIN_RANGE_PERCENT] of the price, and a calm series stays centered.
 */
internal fun chartHeights(prices: List<Double>): List<Float> {
    if (prices.isEmpty()) return emptyList()
    val min = prices.min()
    val max = prices.max()
    val middle = (min + max) / 2
    val range = maxOf(max - min, middle * AppConfig.Design.PRICE_CHART_MIN_RANGE_PERCENT / 100)
    if (range <= 0.0) return prices.map { 0.5f }
    return prices.map { (0.5 + (it - middle) / range).toFloat().coerceIn(0f, 1f) }
}
