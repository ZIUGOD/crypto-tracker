package com.example.crypto_tracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role

/** A row that leads somewhere, as an item of a group of cards. */
@Composable
fun LinkCard(
    icon: ImageVector,
    title: String,
    trailingIcon: ImageVector,
    shape: Shape,
    onClick: () -> Unit,
    description: String? = null
) {
    GroupCard(shape = shape) {
        PreferenceRow(
            icon = icon,
            title = title,
            description = description,
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
            trailing = {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }
}
