package com.example.crypto_tracker.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.ui.components.groupedShape

/** Card with the currency prices are shown in. */
@Composable
internal fun CurrencySection(
    current: PriceCurrency,
    isAutomatic: Boolean,
    onSelected: (PriceCurrency?) -> Unit,
    shape: Shape = groupedShape(0, 1)
) {
    DialogChoiceCard(
        icon = Icons.Outlined.Payments,
        title = stringResource(R.string.currency_title),
        options = PriceCurrency.entries,
        labels = PriceCurrency.entries.map { stringResource(it.labelRes) },
        automaticLabel = stringResource(R.string.currency_automatic),
        current = current,
        isAutomatic = isAutomatic,
        onSelected = onSelected,
        shape = shape
    )
}

private val PriceCurrency.labelRes: Int
    get() = when (this) {
        PriceCurrency.USD -> R.string.currency_usd
        PriceCurrency.BRL -> R.string.currency_brl
        PriceCurrency.EUR -> R.string.currency_eur
    }
