package com.example.crypto_tracker.ui.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAlert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.alerts.AlertDirection
import com.example.crypto_tracker.alerts.PriceAlert
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.format.formatExactPrice
import com.example.crypto_tracker.ui.components.AppSwitch
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.CoinBadge
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.rememberHaptics

/** "Rises to $100,000.00". */
@Composable
internal fun alertCondition(direction: AlertDirection?, target: Double, currency: PriceCurrency): String = stringResource(
    when (direction) {
        AlertDirection.RISES -> R.string.alert_rises_to
        AlertDirection.FALLS -> R.string.alert_falls_to
        null -> R.string.alert_reaches
    },
    formatExactPrice(target, currency, appLocale())
)

/** Inside an open coin card: this coin's alerts and the button that creates one. */
@Composable
internal fun CoinAlerts(
    coin: CryptoCoin,
    isPriceRecent: Boolean,
    allAlerts: List<PriceAlert>,
    canCreate: Boolean,
    onCreate: (Double) -> Unit,
    onActiveChange: (PriceAlert, Boolean) -> Unit,
    onDelete: (PriceAlert) -> Unit
) {
    var creating by rememberSaveable(coin.id) { mutableStateOf(false) }
    val isFull = allAlerts.size >= AppConfig.Alerts.MAX_ALERTS
    val coinAlerts = allAlerts.filter { it.coinId == coin.id }
    if (coinAlerts.isEmpty() && !canCreate) return

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        coinAlerts.forEach { alert ->
            key(alert.id) { AlertRow(alert, onActiveChange, onDelete, showCoin = false) }
        }
        if (canCreate) FilledTonalButton(
            onClick = { creating = true },
            enabled = !isFull,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.alert_create))
        }
        if (canCreate && isFull) {
            Text(
                text = stringResource(R.string.alert_limit_reached, AppConfig.Alerts.MAX_ALERTS),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (creating) {
        PriceAlertDialog(
            coin = coin,
            isPriceRecent = isPriceRecent,
            onCreate = { target ->
                creating = false
                onCreate(target)
            },
            onDismiss = { creating = false }
        )
    }
}

/** In Settings: every alert, including those of coins that are no longer in the list. */
@Composable
internal fun PriceAlertsSection(
    alerts: List<PriceAlert>,
    onActiveChange: (PriceAlert, Boolean) -> Unit,
    onDelete: (PriceAlert) -> Unit,
    modifier: Modifier = Modifier
) {
    CardGroup(modifier) {
        GroupCard(shape = groupedShape(0, alerts.size + 1)) {
            PreferenceRow(
                icon = Icons.Outlined.AddAlert,
                title = stringResource(R.string.alerts_title),
                description = if (alerts.isEmpty()) stringResource(R.string.alerts_empty) else stringResource(
                    R.string.alerts_count,
                    alerts.size,
                    AppConfig.Alerts.MAX_ALERTS,
                    AppConfig.Alerts.CHECK_INTERVAL_MINUTES.toInt()
                )
            )
        }
        alerts.forEachIndexed { index, alert ->
            key(alert.id) {
                GroupCard(shape = groupedShape(index + 1, alerts.size + 1)) {
                    AlertRow(alert, onActiveChange, onDelete, showCoin = true, Modifier.padding(start = 12.dp, end = 4.dp))
                }
            }
        }
    }
}

/** One alert: its condition, a switch and a delete button. [showCoin] adds the coin where it is not obvious. */
@Composable
private fun AlertRow(
    alert: PriceAlert,
    onActiveChange: (PriceAlert, Boolean) -> Unit,
    onDelete: (PriceAlert) -> Unit,
    showCoin: Boolean,
    modifier: Modifier = Modifier
) {
    val condition = alertCondition(alert.direction, alert.target, alert.currency)
    val switchLabel = stringResource(R.string.alert_switch, alert.name, condition)
    val haptics = rememberHaptics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showCoin) CoinBadge(alert.imageUrl, alert.symbol.take(1), AppConfig.Design.ICON_BADGE_SIZE_DP.dp)
        Column(modifier = Modifier.weight(1f)) {
            if (showCoin) Text(alert.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = condition,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AppSwitch(
            checked = alert.active,
            onCheckedChange = { onActiveChange(alert, it) },
            modifier = Modifier.semantics { contentDescription = switchLabel }
        )
        IconButton(
            onClick = {
                haptics.perform(Haptic.REMOVE)
                onDelete(alert)
            }
        ) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.alert_delete, alert.name, condition),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
