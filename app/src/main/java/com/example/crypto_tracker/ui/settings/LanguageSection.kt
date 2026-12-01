package com.example.crypto_tracker.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Language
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow

/**
 * Language card showing the current choice; tapping it opens a dialog listing every [AppLanguage],
 * so a new language shows up there automatically.
 */
@Composable
internal fun LanguageSection(
    selected: AppLanguage,
    onSelected: (AppLanguage) -> Unit
) {
    var choosing by rememberSaveable { mutableStateOf(false) }

    GroupCard {
        PreferenceRow(
            icon = Icons.Outlined.Language,
            title = stringResource(R.string.language_title),
            description = selected.nativeName,
            modifier = Modifier.clickable(role = Role.Button) { choosing = true },
            trailing = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }

    if (choosing) {
        LanguageDialog(
            selected = selected,
            onSelected = { language ->
                choosing = false
                onSelected(language)
            },
            onDismiss = { choosing = false }
        )
    }
}

@Composable
private fun LanguageDialog(
    selected: AppLanguage,
    onSelected: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_title)) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .selectableGroup()
            ) {
                AppLanguage.entries.forEach { language ->
                    OptionRow(
                        title = language.nativeName,
                        selected = language == selected,
                        onClick = { onSelected(language) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}
