package com.example.crypto_tracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow

/**
 * Asks for a rating without interrupting anything. It hangs from the top of the phone, out of the settings, which keep
 * their order under it. It asks for no number of stars: Google Play does not allow an app to push for good ratings.
 *
 * @param isAtTop Whether only the status bar is above it. An ad there is never covered: the card hangs from it instead.
 */
@Composable
internal fun RatingCard(isAtTop: Boolean, onRate: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val corner = AppConfig.Design.GROUP_CORNER_DP.dp
    GroupCard(
        modifier = if (isAtTop) modifier.underStatusBar() else modifier,
        shape = RoundedCornerShape(bottomStart = corner, bottomEnd = corner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        if (isAtTop) Spacer(Modifier.height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding()))
        PreferenceRow(
            icon = Icons.Outlined.StarRate,
            title = stringResource(R.string.rating_card_title),
            description = stringResource(R.string.rating_card_text)
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.rating_card_dismiss)) }
            TextButton(onClick = onRate) { Text(stringResource(R.string.project_rate)) }
        }
    }
}

/** Reaches up behind the status bar, which the app keeps free, without taking more room under it. */
@Composable
private fun Modifier.underStatusBar(): Modifier {
    val insets = WindowInsets.statusBars
    return layout { measurable, constraints ->
        val top = insets.getTop(this)
        val card = measurable.measure(constraints)
        layout(card.width, (card.height - top).coerceAtLeast(0)) { card.place(0, -top) }
    }
}
