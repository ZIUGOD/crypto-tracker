package com.example.crypto_tracker.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.crypto_tracker.R
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow

/**
 * Card showing the [current] choice; tapping it opens a dialog with [options] (shown as [labels], same
 * order) and, last, an "automatic" one that follows the device. [onSelected] gets null for automatic.
 */
@Composable
internal fun <T : Any> DialogChoiceCard(
    icon: ImageVector,
    title: String,
    options: List<T>,
    labels: List<String>,
    automaticLabel: String,
    current: T,
    isAutomatic: Boolean,
    onSelected: (T?) -> Unit,
    shape: Shape
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val currentLabel = labels[options.indexOf(current)]
    val choose = { choice: T? ->
        choosing = false
        onSelected(choice)
    }

    GroupCard(shape = shape) {
        PreferenceRow(
            icon = icon,
            title = title,
            description = if (isAutomatic) stringResource(R.string.choice_automatic_current, currentLabel) else currentLabel,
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
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(title) },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .selectableGroup()
                ) {
                    options.forEachIndexed { index, option ->
                        OptionRow(
                            title = labels[index],
                            selected = !isAutomatic && option == current,
                            onClick = { choose(option) }
                        )
                    }
                    OptionRow(title = automaticLabel, selected = isAutomatic, onClick = { choose(null) })
                }
            },
            confirmButton = {
                TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.dialog_cancel)) }
            }
        )
    }
}
