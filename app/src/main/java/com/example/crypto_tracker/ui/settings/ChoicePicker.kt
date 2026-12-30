package com.example.crypto_tracker.ui.settings

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.rememberHaptics

private val SegmentPadding = 4.dp

/** Check icon of the selected segment plus the space between it and the label. */
private val SegmentIconWidth = SegmentedButtonDefaults.IconSize + 8.dp

/**
 * Pick one of [options], shown as [labels] (same order). Segmented buttons when the labels fit on one
 * line; with large fonts or narrow windows the check icon is dropped first, and then the choice becomes
 * a list, so no label is ever cut off.
 */
@Composable
internal fun <T> ChoicePicker(
    options: List<T>,
    labels: List<String>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    margin: Dp = 12.dp
) {
    val labelStyle = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val widestLabel: Dp = with(density) {
        labels.maxOf { textMeasurer.measure(it, labelStyle, maxLines = 1).size.width }.toDp()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = margin, end = margin, bottom = margin)
    ) {
        val textSpace = maxWidth / labels.size - SegmentPadding * 2
        if (widestLabel > textSpace) {
            Column(modifier = Modifier.selectableGroup()) {
                options.forEachIndexed { index, option ->
                    OptionRow(
                        title = labels[index],
                        selected = option == selected,
                        onClick = { onSelected(option) }
                    )
                }
            }
        } else {
            val showIcon = widestLabel + SegmentIconWidth <= textSpace
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, option ->
                    val isSelected = option == selected
                    SegmentedButton(
                        selected = isSelected,
                        onClick = {
                            if (!isSelected) haptics.perform(Haptic.SELECT)
                            onSelected(option)
                        },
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
