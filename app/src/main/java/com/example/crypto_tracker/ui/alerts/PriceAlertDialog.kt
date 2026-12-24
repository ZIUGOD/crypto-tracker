package com.example.crypto_tracker.ui.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.crypto_tracker.R
import com.example.crypto_tracker.alerts.AlertDirection
import com.example.crypto_tracker.alerts.parsePriceInput
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberHaptics

/**
 * Asks for the price of a new alert. The line under the field repeats how the number was understood
 * ("Rises to $100,000.00"), so a misread decimal mark is noticed before saving.
 */
@Composable
internal fun PriceAlertDialog(
    coin: CryptoCoin,
    isPriceRecent: Boolean,
    onCreate: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val locale = appLocale()
    var text by rememberSaveable { mutableStateOf("") }
    val target = parsePriceInput(text, locale)
    val isSamePrice = isPriceRecent && target == coin.currentPrice
    val isValid = target != null && !isSamePrice
    val haptics = rememberHaptics()
    val create = {
        if (target != null && isValid) {
            haptics.perform(Haptic.CONFIRM)
            onCreate(target)
        }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        // Keeps the buttons above the keyboard, also in landscape.
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text(stringResource(R.string.alert_dialog_title, coin.name)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    stringResource(
                        if (isPriceRecent) R.string.alert_price_now else R.string.alert_price_saved,
                        formatSmartPrice(coin.currentPrice, coin.currency, locale)
                    )
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.alert_price_label, coin.currency.code)) },
                    singleLine = true,
                    isError = text.isNotEmpty() && !isValid,
                    supportingText = {
                        when {
                            text.isEmpty() -> Unit
                            target == null -> Text(stringResource(R.string.alert_price_invalid))
                            isSamePrice -> Text(stringResource(R.string.alert_price_same))
                            else -> {
                                val direction = if (isPriceRecent) AlertDirection.towards(target, coin.currentPrice) else null
                                val condition = alertCondition(direction, target, coin.currency)
                                Text(stringResource(R.string.alert_preview, condition))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { create() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                )
                Text(
                    text = stringResource(R.string.alert_check_note, AppConfig.Alerts.CHECK_INTERVAL_MINUTES.toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = create, enabled = isValid) { Text(stringResource(R.string.alert_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}
