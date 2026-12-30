package com.example.crypto_tracker.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.config.AppConfig

// The tree: what depends on something hangs from it by a line, a step to the side, like the answers in a comment thread.
// Every option that exists because of another one is shown this way. Sizes come from AppConfig.Design.

/** A card whose root is a switch. Its [branches] show only while it is on. */
@Composable
internal fun SwitchTree(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape = groupedShape(0, 1),
    branches: @Composable ColumnScope.() -> Unit
) {
    val haptics = rememberHaptics()
    TreeCard(
        icon = icon,
        title = title,
        description = description,
        isOpen = checked,
        shape = shape,
        modifier = Modifier.toggleable(checked, role = Role.Switch) {
            haptics.perform(switchHaptic(it))
            onCheckedChange(it)
        },
        trailing = { AppSwitch(checked, onCheckedChange = null) },
        branches = branches
    )
}

/** A card with a root and, while [isOpen], what hangs from it: [TreeItem]s and [TreeBranch]es. */
@Composable
internal fun TreeCard(
    icon: ImageVector,
    title: String,
    isOpen: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null,
    shape: Shape = groupedShape(0, 1),
    trailing: (@Composable () -> Unit)? = null,
    branches: @Composable ColumnScope.() -> Unit
) {
    val line = treeLineColor()
    GroupCard(shape = shape) {
        PreferenceRow(
            icon = icon,
            title = title,
            description = description,
            modifier = if (isOpen) modifier.trunkFrom(lineAt(1), AppConfig.Design.ICON_BADGE_SIZE_DP.dp / 2, line) else modifier,
            trailing = trailing
        )
        Branches(isOpen) { Column(modifier = Modifier.padding(bottom = 8.dp), content = branches) }
    }
}

/** What comes and goes with the choice it hangs from. */
@Composable
internal fun Branches(isShown: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = isShown, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { content() }
}

/**
 * One option of a tree: its [control] (a radio button, a checkbox or a [TreeIcon]) at the end of the line, the text and,
 * if it needs room of its own, more [below].
 *
 * @param modifier Takes the tap, on the whole row.
 * @param isLast Whether the line ends here.
 * @param level 1 hangs from the root, 2 from an item of level 1.
 * @param passesRoot On level 2, whether the line of the root goes on to other items.
 * @param hasBranches Whether items of the next level follow, so their line starts here.
 */
@Composable
internal fun TreeItem(
    title: String,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null,
    level: Int = 1,
    passesRoot: Boolean = false,
    hasBranches: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    control: @Composable () -> Unit,
    below: (@Composable () -> Unit)? = null
) {
    val line = treeLineColor()
    val roots = if (level > 1 && passesRoot) Modifier.passing(lineAt(1), line) else Modifier
    val start = lineAt(level) + BRANCH
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            .then(roots)
            .branch(lineAt(level), isLast, line)
            .then(if (hasBranches) Modifier.trunkFrom(lineAt(level + 1), CONTROL / 2, line) else Modifier)
            .heightIn(min = 48.dp)
            .padding(start = start, end = 16.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(CONTROL_GAP),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(CONTROL), contentAlignment = Alignment.Center) { control() }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (description != null) Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing?.invoke()
    }
    if (below != null) Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(roots)
            .then(if (isLast) Modifier else Modifier.passing(lineAt(level), line))
            .padding(start = start, end = 16.dp, bottom = 8.dp)
    ) { below() }
}

/** Hangs anything else from the root, such as a row with buttons of its own. */
@Composable
internal fun TreeBranch(isLast: Boolean, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().branch(lineAt(1), isLast, treeLineColor()).padding(start = lineAt(1) + BRANCH)) { content() }
}

/** For an item that is not picked itself. Decorative: the text names it. */
@Composable
internal fun TreeIcon(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(CONTROL))
}

@Composable
internal fun treeLineColor(): Color = MaterialTheme.colorScheme.outline

/** From a line to what hangs from it. */
private val BRANCH = AppConfig.Design.TREE_BRANCH_DP.dp
private val LINE = AppConfig.Design.TREE_LINE_DP.dp
private val BEND = AppConfig.Design.TREE_BEND_DP.dp

/** Radio buttons, checkboxes and icons take the same room. */
private val CONTROL = 20.dp
private val CONTROL_GAP = 12.dp

/** From the edge of the card to the line of [level]: under the icon of the root, then under the control of the level before. */
private fun lineAt(level: Int): Dp = 12.dp + AppConfig.Design.ICON_BADGE_SIZE_DP.dp / 2 + (BRANCH + CONTROL / 2) * (level - 1)

/** Starts a line at [x] under an icon of radius [radius], down to the next row. */
private fun Modifier.trunkFrom(x: Dp, radius: Dp, color: Color) = drawBehind {
    drawLine(color, Offset(x.toPx(), size.height / 2 + radius.toPx()), Offset(x.toPx(), size.height), LINE.toPx())
}

/** A line at [x] that only goes by. */
private fun Modifier.passing(x: Dp, color: Color) = drawBehind {
    drawLine(color, Offset(x.toPx(), 0f), Offset(x.toPx(), size.height), LINE.toPx())
}

/** Hangs this row from the line at [x], which ends here when [isLast]. */
private fun Modifier.branch(x: Dp, isLast: Boolean, color: Color): Modifier =
    (if (isLast) this else passing(x, color)).drawBehind {
        val left = x.toPx()
        val middle = size.height / 2
        val bend = BEND.toPx()
        val path = Path().apply {
            moveTo(left, 0f)
            lineTo(left, middle - bend)
            quadraticTo(left, middle, left + bend, middle)
            lineTo((x + BRANCH - 4.dp).toPx(), middle)
        }
        drawPath(path, color, style = Stroke(LINE.toPx(), cap = StrokeCap.Round))
    }
