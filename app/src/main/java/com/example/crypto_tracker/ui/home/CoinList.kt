package com.example.crypto_tracker.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.LocalBarRoom
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.marketTotalOf
import com.example.crypto_tracker.data.repository.FearGreed
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.tour.pointedAt
import kotlin.math.exp
import kotlin.math.roundToInt

/** What can be done with the coin list. */
class CoinListActions(
    val onToggleExpanded: (String) -> Unit = {},
    val onTogglePinned: (String) -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onToggleFavorite: (String) -> Unit = {},
    val onEditHolding: (CryptoCoin) -> Unit = {},
    val onShare: suspend (CryptoCoin) -> Unit = {},
    val onStartHere: () -> Unit = {},
    val onLoadLongChart: (CryptoCoin) -> Unit = {},
    val onToggleOnly: (CoinGroup) -> Unit = {},
    val onClearFilter: () -> Unit = {},
    val onShowAll: () -> Unit = {},
    val onCoinsShown: (List<String>) -> Unit = {}
)

/**
 * The ranking under its search bar, which leaves while the user scrolls down and returns on the way up. It is short
 * while the user hides the ranking.
 */
@Composable
internal fun CoinList(
    state: HomeUiState.Success,
    filter: CoinFilter,
    pinnedCoinIds: Set<String>,
    favoriteCoinIds: Set<String>,
    ownCoinIds: Set<String>,
    heldCoinIds: Set<String>,
    expandedCoinId: String?,
    loadingChartId: String?,
    longCharts: Map<String, LongChart>,
    actions: CoinListActions,
    topRequests: Int,
    showSummary: Boolean,
    fearGreed: FearGreed?,
    isFearGreedLoading: Boolean,
    isChoosing: Boolean,
    coinAlerts: @Composable (CryptoCoin, Boolean) -> Unit
) {
    val hidden = LocalHiddenParts.current
    val onlyBitcoin = HideablePart.OTHER_COINS in hidden
    val hidesRanking = HideablePart.RANKING in hidden && !onlyBitcoin
    // Whoever is choosing a coin for the portfolio sees them all.
    val isShort = hidesRanking && !isChoosing
    val coins = remember(state.coins, filter, ownCoinIds, isShort) { filter.applyTo(state.coins, ownCoinIds, isShort) }
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val bar = remember(listState) { HidingBar(listState) }

    // Only for a finger on the list. It also scrolls by itself, to show the field being typed in above the keyboard.
    LaunchedEffect(listState, focus) {
        listState.interactionSource.interactions.collect { if (it is DragInteraction.Start) focus.clearFocus() }
    }

    BackHandler(enabled = filter.isActive) {
        focus.clearFocus()
        actions.onClearFilter()
    }

    // Other results start from the top. Not on the first composition, which may be a rotation.
    var shownFilter by remember { mutableStateOf(filter) }
    LaunchedEffect(filter) {
        if (filter == shownFilter) return@LaunchedEffect
        shownFilter = filter
        bar.show()
        listState.scrollToItem(0)
    }

    // The short list starts from its top too, whatever the place in the long one.
    var wasShort by remember { mutableStateOf(isShort) }
    LaunchedEffect(isShort) {
        if (isShort && !wasShort) {
            bar.show()
            listState.scrollToItem(0)
        }
        wasShort = isShort
    }

    // Those made before this list was on screen are not for it.
    var handledTopRequests by remember { mutableIntStateOf(topRequests) }
    LaunchedEffect(topRequests) {
        if (topRequests == handledTopRequests) return@LaunchedEffect
        handledTopRequests = topRequests
        bar.show()
        listState.animateScrollToItem(0)
    }

    // The card that has just been opened comes to the middle of the screen while it grows.
    var focusedCoinId by remember { mutableStateOf(expandedCoinId) }
    val peek = with(LocalDensity.current) { AppConfig.Design.UNFOCUSED_PEEK_DP.dp.toPx() }
    LaunchedEffect(expandedCoinId) {
        if (expandedCoinId == focusedCoinId) return@LaunchedEffect
        focusedCoinId = expandedCoinId
        if (expandedCoinId != null) listState.bringToMiddle(expandedCoinId, bar, peek)
    }
    // Only while the open card is in sight: whoever scrolls on wants to read the others.
    val isFocused by remember(expandedCoinId) {
        derivedStateOf { expandedCoinId != null && listState.layoutInfo.visibleItemsInfo.any { it.key == expandedCoinId } }
    }

    // Only at rest: nothing is worked out while the list moves.
    val shownCoins by rememberUpdatedState(coins)
    LaunchedEffect(listState) {
        snapshotFlow {
            if (listState.isScrollInProgress) null
            else listState.layoutInfo.visibleItemsInfo.mapNotNull { shownCoins.getOrNull(it.index)?.id }
        }.collect { if (it != null) actions.onCoinsShown(it) }
    }

    // Above the keyboard, so the field being typed in scrolls into view.
    Box(modifier = Modifier.fillMaxSize().imePadding().clipToBounds().nestedScroll(bar)) {
        val barHeight = with(LocalDensity.current) { bar.height.toDp() }
        LazyColumn(
            // Cards end where the bar begins, which has no background of its own: the colors behind go on under it.
            modifier = Modifier.fillMaxSize().drawWithContent { clipRect(top = bar.height + bar.offset) { this@drawWithContent.drawContent() } },
            state = listState,
            verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp),
            // Room at the end for the pill, so it never hides the last coin.
            contentPadding = PaddingValues(
                top = barHeight,
                bottom = LocalBarRoom.current + if (state.isStale) 56.dp else AppConfig.Design.SCREEN_MARGIN_DP.dp
            )
        ) {
            itemsIndexed(items = coins, key = { _, coin -> coin.id }, contentType = { _, _ -> "coin" }) { index, coin ->
                val isPriceRecent = !state.isStale && coin.priceAtMillis == null
                CryptoRankCard(
                    coin = coin,
                    isNotified = coin.id in pinnedCoinIds,
                    isFavorite = coin.id in favoriteCoinIds,
                    isHeld = coin.id in heldCoinIds,
                    isExpanded = coin.id == expandedCoinId,
                    isChartLoading = coin.id == loadingChartId,
                    longChart = longCharts[coin.id],
                    isPriceRecent = isPriceRecent,
                    isTourExample = index == 0,
                    isHoldingWanted = isChoosing,
                    onToggleExpand = {
                        focus.clearFocus() // The keyboard would cover the details.
                        actions.onToggleExpanded(coin.id)
                    },
                    onToggleNotification = { actions.onTogglePinned(coin.id) },
                    actions = CoinCardActions(
                        onToggleFavorite = { actions.onToggleFavorite(coin.id) },
                        onEditHolding = { actions.onEditHolding(coin) },
                        onShare = { actions.onShare(coin) },
                        onStartHere = actions.onStartHere,
                        onLoadLongChart = { actions.onLoadLongChart(coin) }
                    ),
                    shape = groupedShape(index, coins.size),
                    modifier = Modifier
                        .steppedBack(isFocused && coin.id != expandedCoinId)
                        // The first one stands for all of them.
                        .then(if (isChoosing && expandedCoinId == null && index == 0) Modifier.pointedAt(groupedShape(index, coins.size)) else Modifier),
                    alerts = { coinAlerts(coin, isPriceRecent) }
                )
            }
            if (hidesRanking && !isChoosing && !filter.isActive) {
                item(key = "more", contentType = "more") { MoreCoinsButton(actions.onShowAll) }
            }
        }
        if (coins.isEmpty()) NothingFound(Modifier.padding(top = barHeight))
        Column(
            modifier = Modifier
                .offset { IntOffset(0, bar.offset.roundToInt()) }
                .onSizeChanged { bar.height = it.height }
        ) {
            AppTitle()
            if (showSummary) MarketSummary(
                index = fearGreed,
                // Bitcoin alone is not the market.
                total = if (onlyBitcoin) null else remember(state.coins) { marketTotalOf(state.coins) },
                isIndexLoading = isFearGreedLoading
            )
            // With a single coin there is nothing to look for.
            if (onlyBitcoin) Spacer(Modifier.height(8.dp)) else CoinSearchBar(
                filter = filter,
                groups = CoinGroup.entries.filter {
                    when (it) {
                        CoinGroup.FAVORITES -> favoriteCoinIds.isNotEmpty()
                        CoinGroup.PINNED -> pinnedCoinIds.isNotEmpty()
                    }
                },
                onSearch = actions.onSearch,
                onToggleOnly = actions.onToggleOnly,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            filter.group?.let { GroupHint(it) }
        }
        AnimatedVisibility(
            visible = state.isStale,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = LocalBarRoom.current + 12.dp),
            enter = fadeIn(),
            exit = fadeOut()
        ) { SavedDataPill(state.lastUpdated) }
    }
}

/** Moves a bar of [height] pixels out of the way together with the list under it, and back on the first scroll up. */
private class HidingBar(private val list: LazyListState) : NestedScrollConnection {
    var height by mutableIntStateOf(0)

    /** What the scrolls add up to, from 0 to minus [height]. */
    private var scrolledBy by mutableFloatStateOf(0f)

    /**
     * From 0 (in place) to minus [height] (gone). Never further than the list is from its top: one that gets shorter, as
     * when an open card closes, goes back there with no scroll, and the bar would leave an empty space.
     */
    val offset: Float
        get() = if (list.firstVisibleItemIndex > 0) scrolledBy else maxOf(scrolledBy, -list.firstVisibleItemScrollOffset.toFloat())

    fun show() {
        scrolledBy = 0f
    }

    /** Goes along with a list that moved by itself. */
    fun follow(scrolled: Float) {
        scrolledBy = (scrolledBy - scrolled).coerceIn(-height.toFloat(), 0f)
    }

    /** Follows what the list really moved, so the bar stays while a short list has nowhere to go. */
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        scrolledBy = (scrolledBy + consumed.y).coerceIn(-height.toFloat(), 0f)
        return Offset.Zero
    }
}

/**
 * Moves the item [key] to the middle of the room under [bar], or to its top (with [peek] pixels of the one above) when it is taller, following it while it
 * grows. A finger on the list ends it.
 */
private suspend fun LazyListState.bringToMiddle(key: String, bar: HidingBar, peek: Float) = scroll {
    val durationMs = AppConfig.Design.CARD_EXPAND_DURATION_MS + 400
    val start = withFrameNanos { it }
    var last = start
    while (last - start < durationMs * 1_000_000L) {
        val now = withFrameNanos { it }
        val item = layoutInfo.visibleItemsInfo.find { it.key == key } ?: break
        val top = layoutInfo.viewportStartOffset + bar.height + bar.offset
        val room = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding - top
        val wanted = top + maxOf(peek, (room - item.size) / 2)
        // Closes the same share of what is left in the same time, whatever the frame rate.
        val share = 1f - exp(-(now - last) / 90_000_000f)
        bar.follow(scrollBy((item.offset - wanted) * share))
        last = now
    }
}

/** Fades and blurs a card that is not the one being read. Before Android 12 there is no blur, only the fading. */
@Composable
private fun Modifier.steppedBack(isBack: Boolean): Modifier {
    val amount by animateFloatAsState(if (isBack) 1f else 0f, tween(AppConfig.Design.CARD_EXPAND_DURATION_MS), label = "steppedBack")
    if (amount == 0f) return this
    return blur((AppConfig.Design.UNFOCUSED_BLUR_DP * amount).dp).alpha(1f - (1f - AppConfig.Design.UNFOCUSED_ALPHA) * amount)
}

/** Under the list while the ranking is hidden: the ranking is not hidden any more, here and in Settings. */
@Composable
private fun MoreCoinsButton(onClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        OutlinedButton(onClick = onClick) {
            Text(stringResource(R.string.home_show_all))
        }
    }
}

@Composable
private fun NothingFound(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.home_search_empty, AppConfig.Market.TOP_COINS_COUNT),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp)
    )
}

/** Tells that the prices are old ones, and from when. It floats over the list, so the list never moves for it. */
@Composable
private fun SavedDataPill(savedAt: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.inverseSurface,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Outlined.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text = stringResource(R.string.home_status_saved, savedAt), style = MaterialTheme.typography.labelMedium)
        }
    }
}
