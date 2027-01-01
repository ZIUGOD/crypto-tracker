package com.example.crypto_tracker.ui.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.crypto_tracker.R
import com.example.crypto_tracker.alerts.AlertDirection
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.format.isWrongPriceInput
import com.example.crypto_tracker.format.parsePriceInput
import com.example.crypto_tracker.format.priceInputFor
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.rememberThousands
import com.example.crypto_tracker.ui.simple.textFor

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
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val text = input.text
    val target = parsePriceInput(text, locale)
    val isSamePrice = isPriceRecent && target == coin.currentPrice
    val isValid = target != null && !isSamePrice
    // "0" may be the beginning of "0.5": it is only wrong for who says it is ready.
    var isDone by remember(text) { mutableStateOf(false) }
    val isWrong = target == null && (isWrongPriceInput(text, locale) || isDone && text.isNotBlank())
    val haptics = rememberHaptics()
    val create = {
        isDone = true
        if (target != null && isValid) {
            haptics.perform(Haptic.CONFIRM)
            onCreate(target)
        }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val title = stringResource(R.string.alert_dialog_title, coin.name)
    val priceNow = stringResource(
        if (isPriceRecent) R.string.alert_price_now else R.string.alert_price_saved,
        formatSmartPrice(coin.currentPrice, coin.currency, locale)
    )
    val field: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text(stringResource(R.string.alert_price_label, coin.currency.code)) },
            singleLine = true,
            isError = isWrong || isSamePrice,
            supportingText = {
                when {
                    isWrong -> Text(stringResource(R.string.alert_price_invalid))
                    target == null -> Unit
                    isSamePrice -> Text(stringResource(R.string.alert_price_same))
                    else -> {
                        val direction = if (isPriceRecent) AlertDirection.towards(target, coin.currentPrice) else null
                        val condition = alertCondition(direction, target, coin.currency)
                        Text(stringResource(R.string.alert_preview, condition))
                    }
                }
            },
            visualTransformation = rememberThousands(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { create() }),
            modifier = modifier.focusRequester(focus)
        )
    }
    val shortcuts: @Composable () -> Unit = {
        // From a saved price they would mean a change from some time ago.
        if (isPriceRecent) PercentShortcuts { percent ->
            val price = priceInputFor(coin.currentPrice, percent, locale)
            input = TextFieldValue(price, TextRange(price.length)) // The cursor at the end, to adjust the price.
        }
    }
    val createButton = @Composable {
        TextButton(onClick = create, enabled = isValid) { Text(stringResource(R.string.alert_save)) }
    }
    val cancelButton = @Composable {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
    }

    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    if (windowHeight < AppConfig.Design.SHORT_WINDOW_BELOW_HEIGHT_DP.dp) {
        ShortWindowDialog(title, priceNow, field, shortcuts, cancelButton, createButton, onDismiss)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(priceNow)
                field(Modifier.fillMaxWidth())
                shortcuts()
                Text(
                    text = stringResource(
                        textFor(R.string.alert_check_note, R.string.alert_check_note_bitcoin),
                        AppConfig.Alerts.CHECK_INTERVAL_MINUTES.toInt(),
                        (AppConfig.LivePrices.UPDATE_INTERVAL_MS / 60_000).toInt()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = createButton,
        dismissButton = cancelButton
    )
}

/** Fill in the price this far from the current one. They wrap to a second line with large text. */
@Composable
private fun PercentShortcuts(onPick: (Int) -> Unit) {
    val haptics = rememberHaptics()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppConfig.Alerts.PERCENT_SHORTCUTS.forEach { percent ->
            SuggestionChip(
                onClick = {
                    haptics.perform(Haptic.SELECT)
                    onPick(percent)
                },
                label = { Text(stringResource(R.string.alert_percent, percent)) }
            )
        }
    }
}

/**
 * The same dialog for a phone in landscape, where the keyboard takes half the height: wide and low, with the
 * buttons beside the field. It scrolls if even that does not fit (large text).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShortWindowDialog(
    title: String,
    priceNow: String,
    field: @Composable (Modifier) -> Unit,
    shortcuts: @Composable () -> Unit,
    cancelButton: @Composable () -> Unit,
    createButton: @Composable () -> Unit,
    onDismiss: () -> Unit
) {
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .imePadding()
            .padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
            .widthIn(max = AppConfig.Design.MAX_CONTENT_WIDTH_DP.dp)
    ) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AlertDialogDefaults.titleContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = priceNow,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlertDialogDefaults.textContentColor
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    field(Modifier.weight(1f))
                    cancelButton()
                    createButton()
                }
                shortcuts()
            }
        }
    }
}
