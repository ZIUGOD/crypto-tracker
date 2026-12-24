package com.example.crypto_tracker.ui.news

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.NewsTopic
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.ScreenHeader
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.home.HomeError
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * News tab: a few headlines about Bitcoin, or about another coin the user picks. Stateful entry point;
 * [NewsContent] decides what is drawn.
 *
 * @param topicToOpen Topic of a tapped news notification, shown instead of the last one chosen.
 * @param onTopicOpened Invoked once [topicToOpen] is selected.
 */
@Composable
fun NewsScreen(
    modifier: Modifier = Modifier,
    viewModel: NewsViewModel = viewModel(factory = NewsViewModel.Factory),
    topicToOpen: String? = null,
    onTopicOpened: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Coming back to the tab refreshes headlines that got old; nothing else ever does.
    LaunchedEffect(viewModel) { viewModel.onScreenShown() }
    LaunchedEffect(topicToOpen) {
        if (topicToOpen != null) {
            viewModel.selectTopic(topicToOpen)
            viewModel.onScreenShown() // If it was already the chosen one, shows what the background check saved
            onTopicOpened()
        }
    }
    // Another topic is another list: start it from the top.
    LaunchedEffect(state.selectedTopicId) { viewModel.scrollState.scrollTo(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
    ) {
        ScreenHeader(
            title = stringResource(R.string.news_title),
            subtitle = stringResource(R.string.news_subtitle)
        )
        TopicChips(state.topics, state.selectedTopicId, viewModel::selectTopic)
        StatusRow(state)

        when (val content = state.content) {
            NewsContent.Loading -> LoadingState()
            is NewsContent.Error -> ErrorState(content.reason, viewModel::retry)
            is NewsContent.Articles -> ArticleList(content, state, viewModel)
        }
    }
}

/** Bitcoin first and always there; picking another coin is what loads its news. */
@Composable
private fun TopicChips(topics: List<NewsTopic>, selectedId: String, onSelected: (String) -> Unit) {
    val haptics = rememberHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        topics.forEach { topic ->
            FilterChip(
                selected = topic.id == selectedId,
                onClick = {
                    if (topic.id != selectedId) haptics.perform(Haptic.SELECT)
                    onSelected(topic.id)
                },
                label = { Text(topic.name) }
            )
        }
    }
}

/** Progress while fetching on the left, when the shown headlines were fetched on the right. */
@Composable
private fun StatusRow(state: NewsUiState) {
    val articles = state.content as? NewsContent.Articles
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (state.isRefreshing) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(6.dp))
                StatusText(stringResource(R.string.news_status_updating))
            }
        }
        if (articles != null) {
            val time = remember(articles.savedAtMillis) {
                SimpleDateFormat(AppConfig.Timing.CACHED_DATE_TIME_PATTERN, Locale.getDefault())
                    .format(Date(articles.savedAtMillis))
            }
            StatusText(
                stringResource(if (articles.isStale) R.string.news_status_saved else R.string.news_status_updated, time)
            )
        }
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ColumnScope.ArticleList(content: NewsContent.Articles, state: NewsUiState, viewModel: NewsViewModel) {
    // Taken once per list: ages should not tick under someone reading.
    val now = remember(content) { System.currentTimeMillis() }
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(viewModel.scrollState),
        verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp)
    ) {
        content.articles.forEachIndexed { index, article ->
            NewsCard(
                article = article,
                topic = state.topics.first { it.id == state.selectedTopicId },
                logoUrl = state.topicLogos[state.selectedTopicId],
                isExpanded = article.url == state.expandedUrl,
                nowMillis = now,
                onToggleExpand = { viewModel.toggleExpanded(article.url) },
                shape = groupedShape(index, content.articles.size)
            )
        }
        Text(
            text = stringResource(R.string.news_footer, AppConfig.News.SOURCE_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp)
        )
        Spacer(modifier = Modifier.height(AppConfig.Design.SCREEN_MARGIN_DP.dp))
    }
}

@Composable
private fun ColumnScope.LoadingState() {
    CenteredColumn {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.news_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ColumnScope.ErrorState(reason: HomeError, onRetry: () -> Unit) {
    val (title, hint) = when (reason) {
        HomeError.NO_CONNECTION ->
            stringResource(R.string.news_error_no_connection_title) to stringResource(R.string.news_error_no_connection_hint)
        HomeError.UNAVAILABLE ->
            stringResource(R.string.news_error_unavailable_title) to stringResource(R.string.news_error_unavailable_hint)
    }
    CenteredColumn {
        Icon(
            imageVector = Icons.Outlined.CloudOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = hint,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text(text = stringResource(R.string.home_try_again))
        }
    }
}

/** Fills the remaining height and centers its content. */
@Composable
private fun ColumnScope.CenteredColumn(content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}
