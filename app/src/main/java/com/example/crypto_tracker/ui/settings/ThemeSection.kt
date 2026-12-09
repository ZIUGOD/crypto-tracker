package com.example.crypto_tracker.ui.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow

@get:StringRes
private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_auto
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
        ThemeMode.OLED -> R.string.theme_oled
    }

/** Appearance card: Auto, Light, Dark or OLED. */
@Composable
internal fun ThemeSection(
    selected: ThemeMode,
    onSelected: (ThemeMode) -> Unit,
    shape: Shape
) {
    GroupCard(shape = shape) {
        PreferenceRow(
            icon = Icons.Outlined.Contrast,
            title = stringResource(R.string.theme_title),
            description = stringResource(R.string.theme_description)
        )
        ChoicePicker(
            options = ThemeMode.entries,
            labels = ThemeMode.entries.map { stringResource(it.label) },
            selected = selected,
            onSelected = onSelected
        )
    }
}
