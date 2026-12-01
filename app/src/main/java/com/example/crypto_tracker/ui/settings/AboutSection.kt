package com.example.crypto_tracker.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.Footnote
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.SectionHeader
import com.example.crypto_tracker.ui.components.groupedShape

private data class AppFeature(val icon: ImageVector, val title: String, val description: String)

@Composable
private fun appFeatures(): List<AppFeature> = listOf(
    AppFeature(
        icon = Icons.Outlined.EmojiEvents,
        title = stringResource(R.string.about_feature_rankings_title, AppConfig.Market.TOP_COINS_COUNT),
        description = stringResource(R.string.about_feature_rankings_description)
    ),
    AppFeature(
        icon = Icons.Outlined.Notifications,
        title = stringResource(R.string.about_feature_notifications_title),
        description = stringResource(
            R.string.about_feature_notifications_description,
            AppConfig.Notifications.MAX_NOTIFIED_COINS
        )
    ),
    AppFeature(
        icon = Icons.Outlined.Lock,
        title = stringResource(R.string.about_feature_privacy_title),
        description = stringResource(R.string.about_feature_privacy_description)
    )
)

/** Short description of the app and its main features. */
@Composable
internal fun AboutSection() {
    SectionHeader(stringResource(R.string.about_title))
    val features = appFeatures()
    CardGroup {
        features.forEachIndexed { index, feature ->
            GroupCard(shape = groupedShape(index, features.size)) {
                PreferenceRow(
                    icon = feature.icon,
                    title = feature.title,
                    description = feature.description
                )
            }
        }
    }
    Footnote(stringResource(R.string.about_summary))
}
