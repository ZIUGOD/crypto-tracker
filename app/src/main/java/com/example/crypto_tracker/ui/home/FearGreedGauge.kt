package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.crypto_tracker.data.repository.FearGreed
import com.example.crypto_tracker.data.repository.FearGreedRepository
import com.example.crypto_tracker.data.repository.Mood
import com.example.crypto_tracker.ui.theme.FearColor
import com.example.crypto_tracker.ui.theme.GreedColor
import com.example.crypto_tracker.ui.theme.NeutralMoodColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/** Apart from the prices: without the index the gauge is just not there. */
class FearGreedViewModel(private val repository: FearGreedRepository) : ViewModel() {
    private val _index = MutableStateFlow(if (AppConfig.FearGreed.SHOW) repository.saved() else null)
    val index = _index.asStateFlow()

    /** Call when the screen is shown; asks the source only when it should have a new value. */
    fun refresh() {
        if (AppConfig.FearGreed.SHOW) viewModelScope.launch { _index.value = repository.current() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { FearGreedViewModel(FearGreedRepository(checkNotNull(this[APPLICATION_KEY]))) }
        }
    }
}

/**
 * The index on a half circle, from fear (red, left) to greed (green, right), with a mark where it is today. Its source
 * is beside it, as the source asks.
 */
@Composable
internal fun FearGreedGauge(index: FearGreed, modifier: Modifier = Modifier) {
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
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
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
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = stringResource(R.string.fear_greed_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(text = mood, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = AppConfig.FearGreed.SOURCE_NAME,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
