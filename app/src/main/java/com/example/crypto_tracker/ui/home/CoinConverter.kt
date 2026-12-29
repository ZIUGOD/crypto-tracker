package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.coinsToMoney
import com.example.crypto_tracker.format.isWrongAmount
import com.example.crypto_tracker.format.moneyToCoins
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberThousands

/**
 * Two amounts of the same value, in coins and in money: typing one gives the other. Only the typed one is kept, so
 * the other follows the price while the card is open.
 */
@Composable
internal fun CoinConverter(coin: CryptoCoin, isPriceRecent: Boolean) {
    val locale = appLocale()
    var typed by rememberSaveable(coin.id) { mutableStateOf("") }
    var typedCoins by rememberSaveable(coin.id) { mutableStateOf(true) }
    // An amount of money means nothing in another currency.
    var typedIn by rememberSaveable(coin.id) { mutableStateOf(coin.currency) }
    val text = if (typedCoins || typedIn == coin.currency) typed else ""
    val isWrong = isWrongAmount(text, locale)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.converter_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AmountField(
                value = if (typedCoins) text else moneyToCoins(text, coin.currentPrice, locale),
                label = coin.symbol,
                isError = typedCoins && isWrong,
                onValueChange = {
                    typed = it
                    typedCoins = true
                },
                modifier = Modifier.weight(1f)
            )
            AmountField(
                value = if (typedCoins) coinsToMoney(text, coin.currentPrice, locale) else text,
                label = coin.currency.code,
                isError = !typedCoins && isWrong,
                onValueChange = {
                    typed = it
                    typedCoins = false
                    typedIn = coin.currency
                },
                modifier = Modifier.weight(1f)
            )
        }
        if (!isPriceRecent) {
            Text(
                text = stringResource(R.string.converter_saved_price),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AmountField(
    value: String,
    label: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        isError = isError,
        visualTransformation = rememberThousands(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = modifier
    )
}
