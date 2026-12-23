package com.example.crypto_tracker.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.ui.components.groupedShape

/** Language card; its dialog lists every [AppLanguage], so a new language shows up there by itself. */
@Composable
internal fun LanguageSection(
    current: AppLanguage,
    isAutomatic: Boolean,
    onSelected: (AppLanguage?) -> Unit,
    shape: Shape = groupedShape(0, 1)
) {
    DialogChoiceCard(
        icon = Icons.Outlined.Language,
        title = stringResource(R.string.language_title),
        options = AppLanguage.entries,
        labels = AppLanguage.entries.map { it.nativeName },
        automaticLabel = stringResource(R.string.language_automatic),
        current = current,
        isAutomatic = isAutomatic,
        onSelected = onSelected,
        shape = shape
    )
}
