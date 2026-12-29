package com.example.crypto_tracker.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.Footnote
import com.example.crypto_tracker.ui.components.SwitchCard
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.simple.SimpleModeState

/** The simple mode and, while it is on, what the user can also take out of the app. */
@Composable
internal fun SimpleModeSection(simpleMode: SimpleModeState, modifier: Modifier = Modifier) {
    val parts = if (simpleMode.isOn) HideablePart.entries else emptyList()
    Column(modifier) {
        CardGroup {
            SwitchCard(
                icon = Icons.Outlined.Spa,
                title = stringResource(R.string.simple_mode_title),
                description = stringResource(R.string.simple_mode_description),
                checked = simpleMode.isOn,
                onCheckedChange = { simpleMode.isOn = it },
                shape = groupedShape(0, parts.size + 1)
            )
            parts.forEachIndexed { index, part ->
                val (icon, title, description) = when (part) {
                    HideablePart.OTHER_COINS ->
                        Triple(Icons.Outlined.CurrencyBitcoin, R.string.hide_other_coins, R.string.hide_other_coins_description)
                    HideablePart.NEWS ->
                        Triple(Icons.AutoMirrored.Outlined.Article, R.string.hide_news, R.string.hide_news_description)
                    HideablePart.PORTFOLIO ->
                        Triple(Icons.Outlined.AccountBalanceWallet, R.string.hide_portfolio, R.string.hide_portfolio_description)
                    HideablePart.ALERTS ->
                        Triple(Icons.Outlined.NotificationsOff, R.string.hide_alerts, R.string.hide_alerts_description)
                }
                SwitchCard(
                    icon = icon,
                    title = stringResource(title),
                    description = stringResource(description),
                    checked = part in simpleMode.chosen,
                    onCheckedChange = { simpleMode.setHidden(part, it) },
                    shape = groupedShape(index + 1, parts.size + 1)
                )
            }
        }
        if (simpleMode.isOn) Footnote(stringResource(R.string.hide_note))
    }
}
