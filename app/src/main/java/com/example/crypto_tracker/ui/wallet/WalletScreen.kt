package com.example.crypto_tracker.ui.wallet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.screenEndRoom
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.format.formatAmount
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.ui.components.Footnote
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.theme.FinancialText
import com.example.crypto_tracker.wallet.MSAT_PER_COIN
import com.example.crypto_tracker.wallet.WalletEntry
import com.example.crypto_tracker.wallet.WalletPosition
import com.example.crypto_tracker.wallet.positionOf
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** The payments behind the bitcoin of the portfolio. Tapping one tells what it was and what it cost. */
@Composable
internal fun WalletScreen(
    entries: List<WalletEntry>,
    currency: PriceCurrency,
    onBack: () -> Unit,
    onPickFile: () -> Unit,
    onUpdate: (WalletEntry) -> Unit,
    onRemoveAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val position = remember(entries, currency) { positionOf(entries, currency) }
    var editedId by rememberSaveable { mutableStateOf<String?>(null) }
    var askRemove by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    Column(modifier = modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.wallet_back))
            }
            Text(stringResource(R.string.wallet_title), style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = screenEndRoom())
        ) {
            item(key = "position") {
                GroupCard(modifier = Modifier.padding(bottom = 12.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PositionText(position, currency)
                        OutlinedButton(onClick = onPickFile) { Text(stringResource(R.string.wallet_pick_file)) }
                    }
                }
            }
            itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                GroupCard(shape = groupedShape(index, entries.size)) {
                    EntryRow(entry, currency, onClick = { editedId = entry.id })
                }
            }
            item(key = "note") { Footnote(stringResource(R.string.wallet_note)) }
            item(key = "remove") { TextButton(onClick = { askRemove = true }) { Text(stringResource(R.string.wallet_remove)) } }
        }
    }

    entries.find { it.id == editedId }?.let { entry ->
        WalletEntryDialog(
            entry = entry,
            currency = currency,
            onSave = {
                onUpdate(it)
                editedId = null
            },
            onDismiss = { editedId = null }
        )
    }
    if (askRemove) {
        AlertDialog(
            onDismissRequest = { askRemove = false },
            title = { Text(stringResource(R.string.wallet_remove)) },
            text = { Text(stringResource(R.string.wallet_remove_body)) },
            confirmButton = {
                TextButton(onClick = {
                    askRemove = false
                    onRemoveAll()
                }) { Text(stringResource(R.string.wallet_remove_confirm)) }
            },
            dismissButton = { TextButton(onClick = { askRemove = false }) { Text(stringResource(R.string.dialog_cancel)) } }
        )
    }
}

/** Balance and average price, and whatever makes them less than exact. */
@Composable
internal fun PositionText(position: WalletPosition, currency: PriceCurrency) {
    val locale = appLocale()
    LabelledFigure(stringResource(R.string.wallet_balance), formatAmount(position.coins, locale) + " BTC")
    LabelledFigure(
        stringResource(R.string.wallet_average, currency.code),
        position.averagePrice?.let { formatSmartPrice(it, currency, locale) } ?: "–"
    )
    if (position.withoutPrice > 0) SmallText(stringResource(R.string.wallet_without_price, position.withoutPrice))
    if (position.isIncomplete) SmallText(stringResource(R.string.wallet_incomplete))
    else SmallText(stringResource(R.string.wallet_check_balance, formatAmount(position.inWallet, locale)))
}

@Composable
private fun LabelledFigure(label: String, figure: String) {
    Column {
        SmallText(label)
        Text(figure, style = FinancialText.Stat, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SmallText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun EntryRow(entry: WalletEntry, currency: PriceCurrency, onClick: () -> Unit) {
    val locale = appLocale()
    val isIncoming = entry.msat > 0
    val kind = when {
        entry.isPurchase -> R.string.wallet_purchase
        entry.isTransfer -> R.string.wallet_transfer
        else -> R.string.wallet_sent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.wallet_edit), onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(kind), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            SmallText(dateText(entry, locale))
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = (if (isIncoming) "+" else "-") + formatAmount(Math.abs(entry.msat) / MSAT_PER_COIN, locale) + " BTC",
                style = FinancialText.Change,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (entry.isPurchase) {
                SmallText(
                    entry.costIn(currency)?.let { formatSmartPrice(it, currency, locale) }
                        ?: stringResource(R.string.wallet_price_missing)
                )
            }
        }
    }
}

internal fun dateText(entry: WalletEntry, locale: Locale): String =
    Instant.ofEpochMilli(entry.atMillis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
