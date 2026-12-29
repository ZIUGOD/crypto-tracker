package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.MarketTotal
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.MarketSummaryPreferences
import com.example.crypto_tracker.data.repository.FearGreed
import com.example.crypto_tracker.data.repository.FearGreedRepository
import com.example.crypto_tracker.data.repository.Mood
import com.example.crypto_tracker.format.chartHeights
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.formatCompactPrice
import com.example.crypto_tracker.format.roundedChange
import com.example.crypto_tracker.ui.components.SkeletonOf
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.theme.FearColor
import com.example.crypto_tracker.ui.theme.GreedColor
import com.example.crypto_tracker.ui.theme.NeutralMoodColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/** Apart from the prices: without the index only the market value is left. */
class MarketSummaryViewModel(
    private val repository: FearGreedRepository,
    private val preferences: MarketSummaryPreferences
) : ViewModel() {
    private val _isShown = MutableStateFlow(preferences.isShown)
    val isShown = _isShown.asStateFlow()

    private val _index = MutableStateFlow(repository.saved())
    val index = _index.asStateFlow()

    /** Whether the first index is on its way, so its place is kept. */
    private val _isLoading = MutableStateFlow(preferences.isShown && _index.value == null)
    val isLoading = _isLoading.asStateFlow()

    /** Call when the screen is shown. Switched off in Settings, nothing is asked for. */
    fun refresh() {
        _isShown.value = preferences.isShown
        if (!preferences.isShown) return
        _isLoading.value = _index.value == null
        viewModelScope.launch {
            _index.value = repository.current()
            _isLoading.value = false
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                MarketSummaryViewModel(FearGreedRepository(app), MarketSummaryPreferences(app))
            }
        }
    }
}

/**
 * The mood of the market beside its value. Nothing here can be tapped, as an ad is right above it. The value goes to
 * a line of its own where the two do not fit. What is still loading has its place kept.
 */
@Composable
internal fun MarketSummary(
    index: FearGreed?,
    total: MarketTotal?,
    modifier: Modifier = Modifier,
    isIndexLoading: Boolean = false,
    isTotalLoading: Boolean = false
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        if (index != null) FearGreedGauge(index)
        else if (isIndexLoading) SkeletonOf { FearGreedGauge(MeasuredIndex) }
        if (total != null) MarketValue(total)
        else if (isTotalLoading) SkeletonOf { MarketValue(MeasuredTotal) }
    }
}

// Never seen: they only give the empty blocks their size.
private val MeasuredIndex = FearGreed(50, Mood.NEUTRAL, atMillis = 0, nextAtMillis = 0)
private val MeasuredTotal = MarketTotal(1e12, change24h = 1.0, PriceCurrency.Default)

/**
 * The index on a half circle, from fear (red, left) to greed (green, right), with a mark where it is today. Its source
 * is beside it, as the source asks.
 */
@Composable
private fun FearGreedGauge(index: FearGreed) {
    val mood = stringResource(
        when (index.mood) {
            Mood.EXTREME_FEAR -> R.string.fear_greed_extreme_fear
            Mood.FEAR -> R.string.fear_greed_fear
            Mood.NEUTRAL -> R.string.fear_greed_neutral
            Mood.GREED -> R.string.fear_greed_greed
            Mood.EXTREME_GREED -> R.string.fear_greed_extreme_greed
        }
    )
    val description = stringResource(R.string.fear_greed_line, index.value, mood) + ", " + AppConfig.FearGreed.SOURCE_NAME
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val markColor = MaterialTheme.colorScheme.onSurface
        val gapColor = MaterialTheme.colorScheme.background
        Box(contentAlignment = Alignment.BottomCenter) {
            Canvas(Modifier.size(AppConfig.FearGreed.GAUGE_WIDTH_DP.dp, (AppConfig.FearGreed.GAUGE_WIDTH_DP / 2 + 4).dp)) {
                drawGauge(index.value, markColor, gapColor)
            }
            Text(
                text = index.value.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        SummaryTexts(stringResource(R.string.fear_greed_title), mood) {
            Text(
                text = AppConfig.FearGreed.SOURCE_NAME,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MarketValue(total: MarketTotal) {
    val locale = appLocale()
    val isUp = roundedChange(total.change24h) >= 0
    val color = if (isUp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val value = formatCompactPrice(total.value, total.currency, locale, compactSuffixes())
    val change = formatChange(total.change24h, locale)
    val description = stringResource(R.string.market_total_description, AppConfig.Market.LISTED_COINS_COUNT, value, change)
    val heights = remember(total.trend) { chartHeights(total.trend) }
    Column(
        // As wide as its widest line of text, so the chart under them ends where they do.
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .widthIn(min = AppConfig.Market.TOTAL_TREND_WIDTH_DP.dp)
            .clearAndSetSemantics { contentDescription = description }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.market_total_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(text = (if (isUp) "▲ " else "▼ ") + change, style = MaterialTheme.typography.labelSmall, color = color)
        }
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        // Its room is kept while the prices of the day are on their way, so the list does not jump.
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(AppConfig.Market.TOTAL_TREND_HEIGHT_DP.dp)
        ) { if (heights.size > 1) drawTrend(heights, color) }
    }
}

/** A small title, the thing itself and one more line. */
@Composable
private fun SummaryTexts(title: String, main: String, last: @Composable () -> Unit) {
    Column {
        Text(text = title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = main, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        last()
    }
}

/** Where [value] is on the half circle, in degrees clockwise from the right: 180 is the left end, 360 the right one. */
internal fun gaugeAngle(value: Int): Float = 180f + value.coerceIn(0, 100) * 1.8f

private fun DrawScope.drawGauge(value: Int, markColor: Color, gapColor: Color) {
    val thickness = AppConfig.FearGreed.GAUGE_THICKNESS_DP.dp.toPx()
    val markRadius = thickness * 0.8f
    val radius = size.width / 2 - markRadius
    // The round ends go a little below the middle, and need room there.
    val center = Offset(size.width / 2, size.height - thickness / 2)
    // Starts at the right and goes round through the bottom, so each round end keeps the color of its side.
    val colors = Brush.sweepGradient(
        0f to GreedColor, 0.25f to GreedColor, 0.25f to FearColor, 0.5f to FearColor,
        0.75f to NeutralMoodColor, 1f to GreedColor,
        center = center
    )
    drawArc(
        brush = colors,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2, radius * 2),
        style = Stroke(width = thickness, cap = StrokeCap.Round)
    )
    val angle = Math.toRadians(gaugeAngle(value).toDouble())
    val mark = Offset(center.x + radius * cos(angle).toFloat(), center.y + radius * sin(angle).toFloat())
    drawCircle(gapColor, radius = markRadius, center = mark)
    drawCircle(markColor, radius = markRadius * 0.65f, center = mark)
}
