package com.example.crypto_tracker.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.effects.cardColor

// Building blocks of the Material You look: screens are stacks of cards grouped like the Android
// Settings app. Sizes come from AppConfig.Design and colors from MaterialTheme.colorScheme.

/** Which ends of a card group an item touches, and so which of its corners are fully rounded. */
internal data class GroupEnds(val roundTop: Boolean, val roundBottom: Boolean)

/** Ends of the item at [index] in a group of [count] cards. */
internal fun groupEnds(index: Int, count: Int): GroupEnds =
    GroupEnds(roundTop = index == 0, roundBottom = index == count - 1)

/** Shape of the card at [index] of [count]: large corners at the ends of the group, small ones inside. */
fun groupedShape(index: Int, count: Int): Shape {
    val ends = groupEnds(index, count)
    val outer = AppConfig.Design.GROUP_CORNER_DP.dp
    val inner = AppConfig.Design.GROUP_ITEM_CORNER_DP.dp
    val top = if (ends.roundTop) outer else inner
    val bottom = if (ends.roundBottom) outer else inner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** Vertical stack of the cards of one group. */
@Composable
fun CardGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp),
        content = content
    )
}

/** One tonal card. [shape] defaults to a card standing alone. */
@Composable
fun GroupCard(
    modifier: Modifier = Modifier,
    shape: Shape = groupedShape(0, 1),
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = cardColor(color)) {
        Column(content = content)
    }
}

/** Accent label above a group. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(start = 12.dp, end = 12.dp, top = 24.dp, bottom = 8.dp)
            .semantics { heading() }
    )
}

/** Explanatory text below a group. */
@Composable
fun Footnote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 20.dp, vertical = 10.dp)
    )
}

/** The leading icon of a card, on a round tinted background. Decorative: the card text names it. */
@Composable
fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(AppConfig.Design.ICON_BADGE_SIZE_DP.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.matchParentSize(),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {}
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(AppConfig.Design.ICON_BADGE_ICON_SIZE_DP.dp)
        )
    }
}

/** Content of a settings-style card: icon, title, optional description and optional trailing control. */
@Composable
fun PreferenceRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

/** A card whose whole surface toggles a switch. */
@Composable
fun SwitchCard(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape = groupedShape(0, 1),
    checkedIcon: ImageVector = Icons.Default.Check,
    uncheckedIcon: ImageVector? = null
) {
    val haptics = rememberHaptics()
    GroupCard(shape = shape) {
        PreferenceRow(
            icon = icon,
            title = title,
            description = description,
            // Toggle semantics sit on the row, so the switch itself takes no click of its own.
            modifier = Modifier.toggleable(
                value = checked,
                onValueChange = {
                    haptics.perform(switchHaptic(it))
                    onCheckedChange(it)
                },
                role = Role.Switch
            ),
            trailing = {
                AppSwitch(checked, onCheckedChange = null, checkedIcon = checkedIcon, uncheckedIcon = uncheckedIcon)
            }
        )
    }
}

/** What turning a switch to [on] feels like. */
fun switchHaptic(on: Boolean): Haptic = if (on) Haptic.SWITCH_ON else Haptic.SWITCH_OFF

/**
 * Material 3 switch with an icon in the thumb: [checkedIcon] while on, [uncheckedIcon] (if any) while off.
 *
 * @param hapticOnTap False when the change may be refused: the caller then plays the feedback once it knows.
 */
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    checkedIcon: ImageVector = Icons.Default.Check,
    uncheckedIcon: ImageVector? = null,
    hapticOnTap: Boolean = true
) {
    val haptics = rememberHaptics()
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange?.let { change ->
            {
                if (hapticOnTap) haptics.perform(switchHaptic(it))
                change(it)
            }
        },
        modifier = modifier,
        thumbContent = (if (checked) checkedIcon else uncheckedIcon)?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            }
        }
    )
}
