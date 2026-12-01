package com.example.crypto_tracker.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

private val SegmentPadding = 4.dp

/** Check icon of the selected segment plus the space between it and the label. */
private val SegmentIconWidth = SegmentedButtonDefaults.IconSize + 8.dp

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
        ThemePicker(selected, onSelected)
    }
}

/**
 * Segmented buttons when the labels fit on one line; with large fonts or narrow windows the check icon
 * is dropped first, and then the choice becomes a list, so no label is ever cut off.
 */
@Composable
private fun ThemePicker(selected: ThemeMode, onSelected: (ThemeMode) -> Unit) {
    val labels = ThemeMode.entries.map { stringResource(it.label) }
    val labelStyle = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widestLabel: Dp = with(density) {
        labels.maxOf { textMeasurer.measure(it, labelStyle, maxLines = 1).size.width }.toDp()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
    ) {
        val textSpace = maxWidth / labels.size - SegmentPadding * 2
        if (widestLabel > textSpace) {
            Column(modifier = Modifier.selectableGroup()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    OptionRow(
                        title = labels[index],
                        selected = mode == selected,
                        onClick = { onSelected(mode) }
                    )
                }
            }
        } else {
            val showIcon = widestLabel + SegmentIconWidth <= textSpace
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    val isSelected = mode == selected
                    SegmentedButton(
                        selected = isSelected,
                        onClick = { onSelected(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                        contentPadding = PaddingValues(horizontal = SegmentPadding),
                        icon = { if (showIcon) SegmentedButtonDefaults.Icon(isSelected) }
                    ) {
                        Text(text = labels[index], maxLines = 1)
                    }
                }
            }
        }
    }
}
