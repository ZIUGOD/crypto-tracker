package com.example.crypto_tracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.ads.AdFreeOffer
import com.example.crypto_tracker.config.AppConfig
import java.util.concurrent.TimeUnit

private val adFreeHours = TimeUnit.MILLISECONDS.toHours(AppConfig.Ads.AD_FREE_MS).toInt()

/**
 * The line under a banner that offers hours without ads. It opens a question first: a finger that missed the banner
 * must not start a video, and AdMob wants the reward told before.
 */
@Composable
fun AdFreeStrip(offer: AdFreeOffer, modifier: Modifier = Modifier) {
    var asks by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { asks = true }
            .heightIn(min = AppConfig.Ads.AD_FREE_STRIP_HEIGHT_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(
            text = stringResource(R.string.ad_free_offer, adFreeHours),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
    if (!asks) return

    val close = {
        offer.cancel()
        asks = false
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.ad_free_offer, adFreeHours)) },
        text = {
            when (offer.state) {
                AdFreeOffer.State.IDLE -> Text(stringResource(R.string.ad_free_body, adFreeHours))
                AdFreeOffer.State.LOADING -> Text(
                    text = stringResource(R.string.ad_free_loading),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                AdFreeOffer.State.FAILED -> Text(stringResource(R.string.ad_free_failed))
            }
        },
        confirmButton = {
            TextButton(onClick = offer::watch, enabled = offer.state != AdFreeOffer.State.LOADING) {
                Text(stringResource(R.string.ad_free_watch))
            }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.dialog_cancel)) } }
    )
}
