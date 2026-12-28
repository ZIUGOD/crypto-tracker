package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.switchHaptic

/**
 * Search field of the coin list, with a star and a bell that leave only the favorite or the pinned coins in it.
 *
 * @param groups Those with coins; the button of an empty one would leave the list empty.
 */
@Composable
internal fun CoinSearchBar(
    filter: CoinFilter,
    groups: List<CoinGroup>,
    onSearch: (String) -> Unit,
    onToggleOnly: (CoinGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val focus = LocalFocusManager.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = AppConfig.Design.SEARCH_BAR_HEIGHT_DP.dp)
                .padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            SearchField(filter.query, onSearch, onDone = { focus.clearFocus() }, Modifier.weight(1f))
            if (filter.query.isNotEmpty()) {
                IconButton(onClick = { onSearch("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.home_search_clear))
                }
            }
            CoinGroup.entries.forEach { group ->
                val isShown = filter.group == group
                if (group in groups || isShown) GroupButton(group, isShown, onToggle = { onToggleOnly(group) })
            }
        }
    }
}

/** What the coins of [group] are for: the star and the bell do different things. */
@Composable
internal fun GroupHint(group: CoinGroup) {
    Text(
        text = when (group) {
            CoinGroup.FAVORITES -> stringResource(R.string.home_favorites_explained)
            CoinGroup.PINNED -> stringResource(R.string.home_pinned_explained, AppConfig.Notifications.MAX_NOTIFIED_COINS)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun GroupButton(group: CoinGroup, isShown: Boolean, onToggle: () -> Unit) {
    val haptics = rememberHaptics()
    IconToggleButton(
        checked = isShown,
        onCheckedChange = {
            haptics.perform(switchHaptic(it))
            onToggle()
        }
    ) {
        when (group) {
            CoinGroup.FAVORITES -> Icon(
                imageVector = if (isShown) Icons.Default.Star else Icons.Outlined.StarBorder,
                contentDescription = stringResource(R.string.home_only_favorites)
            )
            CoinGroup.PINNED -> Icon(
                imageVector = if (isShown) Icons.Default.Notifications else Icons.Outlined.Notifications,
                contentDescription = stringResource(R.string.home_only_pinned)
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onSearch: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.home_search)
    BasicTextField(
        value = query,
        onValueChange = onSearch,
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = label },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false, // It would turn "sol" into a word.
            imeAction = ImeAction.Search
        ),
        keyboardActions = KeyboardActions(onSearch = { onDone() }),
        decorationBox = { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                field()
            }
        }
    )
}
