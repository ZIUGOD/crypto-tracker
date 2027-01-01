package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.ui.components.appLocale

/** Where [price] is between [low] (0) and [high] (1), or null when they make no range. */
internal fun positionBetween(low: Double?, high: Double?, price: Double): Float? {
    if (low == null || high == null || low >= high) return null
    return ((price - low) / (high - low)).coerceIn(0.0, 1.0).toFloat()
}

/** The lowest and the highest price of the day, with a dot where the price is between them. Nothing without a range. */
@Composable
internal fun DayRange(coin: CryptoCoin, modifier: Modifier = Modifier) {
    val low = coin.shownLow24h
    val high = coin.shownHigh24h
    val position = positionBetween(low, high, coin.currentPrice) ?: return
    val locale = appLocale()
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val dotColor = MaterialTheme.colorScheme.primary
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // The two numbers below say the same to a screen reader.
        Canvas(Modifier.fillMaxWidth().height(AppConfig.Design.DAY_RANGE_DOT_DP.dp)) {
            val radius = size.height / 2
            val x = radius + (size.width - size.height) * position
            drawLine(lineColor, Offset(radius, radius), Offset(size.width - radius, radius), radius * 0.8f, StrokeCap.Round)
            drawLine(dotColor, Offset(radius, radius), Offset(x, radius), radius * 0.8f, StrokeCap.Round)
            drawCircle(dotColor, radius, Offset(x, radius))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MarketStatItem(
                R.string.coin_stat_low_24h,
                R.string.coin_stat_low_24h_explained,
                formatSmartPrice(checkNotNull(low), coin.currency, locale),
                Modifier.weight(1f)
            )
            MarketStatItem(
                R.string.coin_stat_high_24h,
                R.string.coin_stat_high_24h_explained,
                formatSmartPrice(checkNotNull(high), coin.currency, locale),
                Modifier.weight(1f),
                Alignment.End
            )
        }
    }
}
