package com.example.crypto_tracker.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.ui.theme.FinancialText

/** A number with its name, and what it means in plain words, which a tap on it shows. */
internal class Figure(@param:StringRes val label: Int, @param:StringRes val explanation: Int, val value: String)

/** One number in each line, as a group of cards. */
@Composable
internal fun FigureGroup(figures: List<Figure>) {
    if (figures.isEmpty()) return
    CardGroup {
        figures.forEachIndexed { index, figure -> FigureRow(figure, groupedShape(index, figures.size)) }
    }
}

@Composable
internal fun FigureRow(figure: Figure, shape: Shape) {
    var isExplained by rememberSaveable(figure.label) { mutableStateOf(false) }
    GroupCard(shape = shape) {
        // Where the two do not fit side by side, as with large text, the value goes below instead of breaking the words.
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.stat_explain), role = Role.Button) { isExplained = true }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(figure.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(text = figure.value, style = FinancialText.Price, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    if (isExplained) StatExplanation(figure.label, figure.explanation, onDismiss = { isExplained = false })
}

/** What the number called [label] means, in plain words. */
@Composable
internal fun StatExplanation(@StringRes label: Int, @StringRes explanation: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(label)) },
        text = { Text(stringResource(explanation), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.stat_explain_close)) } }
    )
}
