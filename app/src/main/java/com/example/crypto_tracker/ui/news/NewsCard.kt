package com.example.crypto_tracker.ui.news

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.crypto_tracker.R
import com.example.crypto_tracker.ui.components.treeLineColor
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.effects.cardColor
import com.example.crypto_tracker.data.model.NewsArticle
import com.example.crypto_tracker.data.model.NewsTopic
import com.example.crypto_tracker.ui.components.CoinBadge
import com.example.crypto_tracker.ui.components.isAppDark
import com.example.crypto_tracker.ui.components.openInApp
import com.example.crypto_tracker.ui.components.openInBrowser
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.home.CollapseBar
import com.example.crypto_tracker.ui.home.CollapseFadeSpec
import com.example.crypto_tracker.ui.home.CollapseSizeSpec
import com.example.crypto_tracker.ui.home.ExpandFadeSpec
import com.example.crypto_tracker.ui.home.ExpandSizeSpec
import com.example.crypto_tracker.ui.home.expandHaptic

/** Longest headline shown in the closed card; longer ones end in an ellipsis (the open card shows it all). */
private const val CLOSED_TITLE_MAX_LINES = 3

/**
 * One headline. Closed: source, age and the title. Open: also the cover image, the lead (selectable, so it can
 * be copied) and a button to read the article on the publisher's site. Tapping the header opens and closes it;
 * the bottom arrow closes it too, and opening another article closes this one.
 */
@Composable
internal fun NewsCard(
    article: NewsArticle,
    topic: NewsTopic,
    logoUrl: String?,
    isExpanded: Boolean,
    nowMillis: Long,
    onToggleExpand: () -> Unit,
    shape: Shape
) {
    val haptics = rememberHaptics()
    val toggleExpand = {
        haptics.perform(expandHaptic(expanding = !isExpanded))
        onToggleExpand()
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = cardColor(if (isExpanded) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column {
            NewsCardSummary(article, topic, logoUrl, isExpanded, nowMillis, toggleExpand)
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = ExpandSizeSpec) + fadeIn(animationSpec = ExpandFadeSpec),
                exit = shrinkVertically(animationSpec = CollapseSizeSpec) + fadeOut(animationSpec = CollapseFadeSpec)
            ) {
                NewsCardDetails(article, onCollapse = toggleExpand)
            }
        }
    }
}

@Composable
private fun NewsCardSummary(
    article: NewsArticle,
    topic: NewsTopic,
    logoUrl: String?,
    isExpanded: Boolean,
    nowMillis: Long,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // The header opens and closes the card; the details below stay free for selecting text.
            .clickable(onClick = onToggle)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The coin this is about, so a glance says what is being read.
        CoinBadge(logoUrl, topic.name.take(1), AppConfig.News.TOPIC_LOGO_SIZE_DP.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = sourceLine(article, nowMillis),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = article.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (isExpanded) Int.MAX_VALUE else CLOSED_TITLE_MAX_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
        val arrowRotation by animateFloatAsState(
            targetValue = if (isExpanded) 180f else 0f,
            animationSpec = tween(
                if (isExpanded) AppConfig.Design.CARD_EXPAND_DURATION_MS else AppConfig.Design.CARD_COLLAPSE_DURATION_MS,
                easing = FastOutSlowInEasing
            ),
            label = "newsArrowRotation"
        )
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = stringResource(if (isExpanded) R.string.coin_collapse_details else R.string.news_expand_article),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(20.dp)
                .rotate(arrowRotation)
        )
    }
}

/** "Bitcoin Optech · 3 d ago"; just the source when the article has no date. */
@Composable
private fun sourceLine(article: NewsArticle, nowMillis: Long): String {
    val age = ageText(article.publishedAtMillis, nowMillis)
    return if (age == null) article.source else "${article.source} · $age"
}

/** "3 min ago", or null without a date. */
@Composable
internal fun ageText(atMillis: Long?, nowMillis: Long): String? = when (val age = newsAge(atMillis, nowMillis)) {
    null -> null
    NewsAge.JustNow -> stringResource(R.string.news_age_now)
    is NewsAge.Minutes -> stringResource(R.string.news_age_minutes, age.count)
    is NewsAge.Hours -> stringResource(R.string.news_age_hours, age.count)
    is NewsAge.Days -> stringResource(R.string.news_age_days, age.count)
}

@Composable
private fun NewsCardDetails(article: NewsArticle, onCollapse: () -> Unit) {
    // Like a reply thread: a line runs down from the coin logo and the details sit beside it, lined up with the title.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(start = 12.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(AppConfig.News.TOPIC_LOGO_SIZE_DP.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .width(AppConfig.Design.TREE_LINE_DP.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(treeLineColor())
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NewsCardBody(article, onCollapse)
        }
    }
}

/** The open article's content: cover, lead, the two ways to read it and the collapse arrow. */
@Composable
private fun ColumnScope.NewsCardBody(article: NewsArticle, onCollapse: () -> Unit) {
    val context = LocalContext.current
    val dark = isAppDark()
    if (article.imageUrl != null) {
        AsyncImage(
            model = article.imageUrl,
            contentDescription = null, // Decorative: the title says what the article is about
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.medium)
        )
    }
    if (article.summary.isNotBlank()) {
        // Long-press to select and copy the lead; the buttons stay out of it.
        SelectionContainer {
            Text(
                text = article.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    // Reading happens on the publisher's page, either in a window over the app or in the browser.
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilledTonalButton(
            onClick = { openInApp(context, article.url, dark) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(R.string.news_read_in_app))
        }
        TextButton(
            onClick = { openInBrowser(context, article.url) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(R.string.news_open_in_browser, article.source))
        }
    }
    CollapseBar(onCollapse)
}
