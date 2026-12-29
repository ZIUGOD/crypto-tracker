package com.example.crypto_tracker.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.SwitchCard
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.switchHaptic

/** Switch for the news notifications and, while it is on, the topics to follow (any number of them). */
@Composable
internal fun NewsNotificationSection(
    enabled: Boolean,
    followedTopicIds: Set<String>,
    onEnabledChange: (Boolean) -> Unit,
    onTopicToggled: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHaptics()
    val offersTopics = enabled && AppConfig.News.TOPICS.size > 1
    CardGroup(modifier) {
        SwitchCard(
            icon = Icons.AutoMirrored.Outlined.Article,
            title = stringResource(R.string.news_notifications_title),
            description = stringResource(R.string.news_notifications_description, AppConfig.News.NOTIFY_INTERVAL_HOURS.toInt()),
            checked = enabled,
            onCheckedChange = onEnabledChange,
            shape = groupedShape(0, if (offersTopics) 2 else 1)
        )
        AnimatedVisibility(
            visible = offersTopics,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            GroupCard(shape = groupedShape(1, 2)) {
                PreferenceRow(
                    icon = Icons.Outlined.Tag,
                    title = stringResource(R.string.news_topics_title),
                    description = if (followedTopicIds.isEmpty()) stringResource(R.string.news_topics_none) else null
                )
                FlowRow(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppConfig.News.TOPICS.forEach { topic ->
                        val followed = topic.id in followedTopicIds
                        FilterChip(
                            selected = followed,
                            onClick = {
                                haptics.perform(switchHaptic(!followed))
                                onTopicToggled(topic.id)
                            },
                            label = { Text(topic.name) },
                            leadingIcon = if (!followed) null else {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
