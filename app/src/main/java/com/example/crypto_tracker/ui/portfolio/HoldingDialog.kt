package com.example.crypto_tracker.ui.portfolio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatExactPrice
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.format.inputText
import com.example.crypto_tracker.format.isWrongPriceInput
import com.example.crypto_tracker.format.parsePriceInput
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.rememberThousands
import com.example.crypto_tracker.ui.simple.textFor

/** What the dialog starts from for a coin that is not in the portfolio: no amount yet. */
internal fun newHolding(coin: CryptoCoin) =
    Holding(coin.id, coin.symbol, coin.name, amount = 0.0, currency = coin.currency, imageUrl = coin.imageUrl)

/**
 * Asks how much of a coin the user has and, if they want to see the profit, what each one cost. The line under each
 * field repeats how the number was understood, so a misread decimal mark is noticed before saving.
 *
 * @param holding The saved one, or [newHolding].
 * @param coin The coin with its price, or null when there is none now.
 */
@Composable
internal fun HoldingDialog(
    holding: Holding,
    coin: CryptoCoin?,
    onSave: (Holding) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val locale = appLocale()
    val haptics = rememberHaptics()
    val isNew = holding.amount <= 0.0
    // A price that was saved stays in its own currency; a new one is in that of the prices on screen.
    val currency = if (holding.averagePrice != null || coin == null) holding.currency else coin.currency
    var amountText by rememberSaveable(holding.coinId) { mutableStateOf(if (isNew) "" else inputText(holding.amount, locale)) }
    var priceText by rememberSaveable(holding.coinId) { mutableStateOf(holding.averagePrice?.let { inputText(it, locale) }.orEmpty()) }
    val amount = parsePriceInput(amountText, locale, AppConfig.Converter.MAX_AMOUNT)
    val price = parsePriceInput(priceText, locale)
    val isValid = amount != null && (priceText.isBlank() || price != null)
    // "0" may be the beginning of "0.5": it is only wrong for who says it is ready.
    var isDone by remember(amountText, priceText) { mutableStateOf(false) }
    val isAmountWrong = amount == null && (isWrongPriceInput(amountText, locale, AppConfig.Converter.MAX_AMOUNT) || isDone)
    val isPriceWrong = price == null && (isWrongPriceInput(priceText, locale) || isDone && priceText.isNotBlank())
    val save = {
        isDone = true
        if (amount != null && isValid) {
            haptics.perform(Haptic.CONFIRM)
            onSave(holding.copy(amount = amount, averagePrice = price, currency = currency))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(holding.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NumberField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = stringResource(R.string.portfolio_amount, holding.symbol),
                    isError = isAmountWrong,
                    help = if (amount == null || coin == null) null else stringResource(
                        R.string.portfolio_worth,
                        formatSmartPrice(amount * coin.currentPrice, coin.currency, locale)
                    ),
                    imeAction = ImeAction.Next
                )
                NumberField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = stringResource(R.string.portfolio_average_price, currency.code),
                    isError = isPriceWrong,
                    help = if (price == null) stringResource(textFor(R.string.portfolio_average_price_hint, R.string.portfolio_average_price_hint_bitcoin))
                    else formatExactPrice(price, currency, locale),
                    imeAction = ImeAction.Done,
                    onDone = save
                )
                if (!isNew) {
                    TextButton(onClick = {
                        haptics.perform(Haptic.REMOVE)
                        onRemove()
                    }) { Text(stringResource(R.string.portfolio_remove)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = save, enabled = isValid) { Text(stringResource(R.string.dialog_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } }
    )
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    help: String?,
    imeAction: ImeAction,
    onDone: () -> Unit = {}
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        supportingText = { Text(if (isError) stringResource(R.string.portfolio_invalid) else help.orEmpty()) },
        visualTransformation = rememberThousands(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth()
    )
}
