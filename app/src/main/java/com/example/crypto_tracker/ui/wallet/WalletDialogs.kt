package com.example.crypto_tracker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.alerts.isWrongPriceInput
import com.example.crypto_tracker.alerts.parsePriceInput
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.format.formatExactPrice
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.format.inputText
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberThousands
import com.example.crypto_tracker.wallet.Money
import com.example.crypto_tracker.wallet.WalletCsv
import com.example.crypto_tracker.wallet.WalletEntry

/** What an import found, before anything is saved, or why it failed. */
@Composable
internal fun WalletImportDialog(state: WalletImport, onAccept: () -> Unit, onDismiss: () -> Unit) {
    if (state is WalletImport.Idle) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wallet_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (state) {
                    WalletImport.Idle -> Unit
                    WalletImport.Reading -> ProgressText(stringResource(R.string.wallet_reading))
                    is WalletImport.Pricing -> ProgressText(stringResource(R.string.wallet_pricing, state.current, state.total))
                    is WalletImport.Failed -> Text(
                        when (state.reason) {
                            WalletImportError.UNKNOWN_FORMAT -> stringResource(R.string.wallet_error_format, WalletCsv.WALLETS.joinToString())
                            WalletImportError.EMPTY -> stringResource(R.string.wallet_error_empty)
                            WalletImportError.UNREADABLE -> stringResource(R.string.wallet_error_unreadable)
                        }
                    )
                    is WalletImport.Preview -> {
                        Text(stringResource(R.string.wallet_new_payments, state.newCount))
                        PositionText(state.position, state.currency)
                        if (state.replacesTyped) Text(stringResource(R.string.wallet_replaces))
                    }
                }
            }
        },
        confirmButton = {
            if (state is WalletImport.Preview) TextButton(onClick = onAccept) { Text(stringResource(R.string.dialog_save)) }
        },
        dismissButton = {
            val label = if (state is WalletImport.Failed) R.string.wallet_ok else R.string.dialog_cancel
            TextButton(onClick = onDismiss) { Text(stringResource(label)) }
        }
    )
}

/** Which wallets can be imported and what to do in them, before the file is chosen. */
@Composable
internal fun WalletHelpDialog(onPickFile: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wallet_import)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.wallet_help))
                Text(stringResource(R.string.wallet_supported, WalletCsv.WALLETS.joinToString()))
                Text(stringResource(R.string.wallet_help_safety))
            }
        },
        confirmButton = { TextButton(onClick = onPickFile) { Text(stringResource(R.string.wallet_choose_file)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } }
    )
}

/** What is being done now, also said by a screen reader when it changes. */
@Composable
private fun ProgressText(text: String) {
    Text(text, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

/** Tells what a payment was: a purchase, and for how much, or coins moved between the user's own wallets. */
@Composable
internal fun WalletEntryDialog(
    entry: WalletEntry,
    currency: PriceCurrency,
    onSave: (WalletEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val locale = appLocale()
    val paidCurrency = entry.paid?.currency ?: currency
    var isTransfer by rememberSaveable(entry.id) { mutableStateOf(entry.isTransfer) }
    var paidText by rememberSaveable(entry.id) { mutableStateOf(entry.paid?.let { inputText(it.value, locale) }.orEmpty()) }
    val paid = parsePriceInput(paidText, locale)
    val asksPrice = entry.msat > 0 && !isTransfer
    val isValid = !asksPrice || paidText.isBlank() || paid != null
    val isWrong = !isValid && isWrongPriceInput(paidText, locale)
    val found = entry.copy(paid = null).costIn(paidCurrency)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dateText(entry, locale)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = isTransfer, role = Role.Switch, onValueChange = { isTransfer = it }),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.wallet_is_transfer), modifier = Modifier.weight(1f))
                    Switch(checked = isTransfer, onCheckedChange = null)
                }
                if (asksPrice) {
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = { Text(stringResource(R.string.wallet_paid, paidCurrency.code)) },
                        singleLine = true,
                        isError = isWrong,
                        supportingText = {
                            Text(
                                when {
                                    isWrong -> stringResource(R.string.portfolio_invalid)
                                    paid != null -> formatExactPrice(paid, paidCurrency, locale)
                                    found != null -> stringResource(R.string.wallet_paid_hint, formatSmartPrice(found, paidCurrency, locale))
                                    else -> stringResource(R.string.wallet_price_missing)
                                }
                            )
                        },
                        visualTransformation = rememberThousands(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = {
                    val newPaid = if (asksPrice) paid?.let { Money(it, paidCurrency) } else entry.paid
                    onSave(entry.copy(isTransfer = isTransfer, paid = newPaid))
                }
            ) { Text(stringResource(R.string.dialog_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } }
    )
}

/** Instead of the fields for typing, which the next import would overwrite. */
@Composable
internal fun FromWalletDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bitcoin") },
        text = { Text(stringResource(R.string.wallet_edit_in_portfolio)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.wallet_ok)) } }
    )
}
