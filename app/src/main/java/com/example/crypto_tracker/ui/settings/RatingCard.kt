package com.example.crypto_tracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow

/**
 * Asks for a rating without interrupting anything. It asks for no number of stars: Google Play does not allow an
 * app to push for good ratings.
 */
@Composable
internal fun RatingCard(onRate: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    GroupCard(modifier = modifier) {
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
