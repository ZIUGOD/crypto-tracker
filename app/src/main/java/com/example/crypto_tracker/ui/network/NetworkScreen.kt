package com.example.crypto_tracker.ui.network

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.crypto_tracker.LocalBarRoom
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.BitcoinNetwork
import com.example.crypto_tracker.data.model.Block
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.Issuance
import com.example.crypto_tracker.data.model.MinerShare
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.screenEndRoom
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.Figure
import com.example.crypto_tracker.ui.components.FigureGroup
import com.example.crypto_tracker.ui.components.FigureRow
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.SectionHeader
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.isAppDark
import com.example.crypto_tracker.ui.components.openInApp
import com.example.crypto_tracker.ui.home.SavedDataPill
import com.example.crypto_tracker.ui.news.ageText
import com.example.crypto_tracker.ui.theme.FinancialText

/** Everything about the network, in the place of Home until the user goes back. */
@Composable
internal fun NetworkScreen(
    viewModel: BitcoinNetworkViewModel,
    coin: CryptoCoin,
    isPriceRecent: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepFresh(viewModel, withDetails = true)
    BackHandler(onBack = onBack)

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.wallet_back))
                }
                Text(
                    text = stringResource(R.string.network_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
                    .padding(bottom = screenEndRoom())
            ) {
                val network = state.network
                when {
                    network.blocks.isNotEmpty() -> {
                        LastBlock(network.blocks.first(), state.nowMillis)
                        Fees(network, coin, isPriceRecent)
                    }
                    state.summaryFailed -> NetworkUnavailable()
                    else -> NetworkSkeleton(lines = 6)
                }
                when {
                    network.detailsAtMillis != null -> Mining(network)
                    // One message is enough when nothing came at all.
                    state.detailsFailed -> if (network.blocks.isNotEmpty()) {
                        SectionHeader(stringResource(R.string.network_section_mining))
                        NetworkUnavailable()
                    }
                    else -> {
                        SectionHeader(stringResource(R.string.network_section_mining))
                        NetworkSkeleton(lines = 2)
                    }
                }
                network.blocks.firstOrNull()?.let { Supply(Issuance(it.height), state.nowMillis) }
                if (network.miners.isNotEmpty()) Miners(network.miners)
                if (network.blocks.isNotEmpty()) LatestBlocks(network.blocks.take(AppConfig.BitcoinNetwork.BLOCKS_SHOWN), state.nowMillis)
                Credit()
            }
        }
        val since = state.staleSince(withDetails = true)
        AnimatedVisibility(
            visible = since != null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBarRoom.current + 12.dp),
            enter = fadeIn(),
            exit = fadeOut()
        ) { SavedDataPill(ageText(since, state.nowMillis).orEmpty()) }
    }
}

@Composable
private fun LastBlock(block: Block, nowMillis: Long) {
    val locale = appLocale()
    SectionHeader(stringResource(R.string.network_last_block))
    FigureGroup(
        listOf(
            Figure(R.string.network_block_number, R.string.network_last_block_explained, formatCount(block.height, locale)),
            Figure(R.string.network_block_when, R.string.network_block_when_explained, ageText(block.atMillis, nowMillis).orEmpty()),
            Figure(R.string.network_miner, R.string.network_miner_explained, block.miner),
            Figure(R.string.network_reward, R.string.network_reward_explained, formatCoins(block.rewardSats, locale)),
            Figure(R.string.network_transactions, R.string.network_transactions_explained, formatCount(block.transactions, locale))
        )
    )
}

@Composable
private fun Fees(network: BitcoinNetwork, coin: CryptoCoin, isPriceRecent: Boolean) {
    val fees = network.fees ?: return
    val locale = appLocale()
    val text = { rate: Double ->
        listOfNotNull(formatTransferCost(rate, coin, isPriceRecent, locale), formatFeeRate(rate, locale)).joinToString(" · ")
    }
    SectionHeader(stringResource(R.string.network_fee))
    FigureGroup(
        listOf(
            Figure(R.string.network_fee_next, R.string.network_fee_explained, text(fees.nextBlock)),
            Figure(R.string.network_fee_half_hour, R.string.network_fee_explained, text(fees.halfHour)),
            Figure(R.string.network_fee_hour, R.string.network_fee_explained, text(fees.hour))
        )
    )
}

@Composable
private fun Mining(network: BitcoinNetwork) {
    val locale = appLocale()
    val figures = listOfNotNull(
        network.hashrate?.let { Figure(R.string.network_hashrate, R.string.network_hashrate_explained, formatHashrate(it, locale)) },
        network.adjustment?.let {
            Figure(
                R.string.network_adjustment,
                R.string.network_adjustment_explained,
                "${formatChange(it.changePercent, locale)} · ${dateText(it.atMillis, "dMMM")}"
            )
        }
    )
    if (figures.isEmpty()) return
    SectionHeader(stringResource(R.string.network_section_mining))
    FigureGroup(figures)
}

/** How many bitcoins exist, how many there will ever be, and when fewer start to come. */
@Composable
private fun Supply(issuance: Issuance, nowMillis: Long) {
    val locale = appLocale()
    SectionHeader(stringResource(R.string.network_section_supply))
    CardGroup {
        GroupCard(shape = groupedShape(0, 2)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.network_issued,
                        formatCount(issuance.issuedSats / Issuance.SATS_PER_COIN, locale),
                        formatCount(Issuance.MAX_COINS, locale),
                        formatShare(issuance.issuedShare.toDouble(), decimals = 2, locale)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ShareBar(issuance.issuedShare)
            }
        }
        FigureRow(
            Figure(
                R.string.network_halving,
                R.string.network_halving_explained,
                "≈ " + dateText(issuance.halvingAtMillis(nowMillis), "MMMy")
            ),
            groupedShape(1, 3)
        )
        FigureRow(
            Figure(R.string.network_blocks_left, R.string.network_blocks_left_explained, formatCount(issuance.blocksToHalving, locale)),
            groupedShape(1, 3)
        )
        FigureRow(
            Figure(
                R.string.network_new_coins,
                R.string.network_new_coins_explained,
                "${formatCoins(issuance.subsidySats, locale)} → ${formatCoins(issuance.nextSubsidySats, locale)}"
            ),
            groupedShape(1, 2)
        )
    }
}

/** Decorative: the number is always written beside it. */
@Composable
private fun ShareBar(share: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppConfig.BitcoinNetwork.MINER_BAR_HEIGHT_DP.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
            .clearAndSetSemantics {}
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(share.coerceIn(0f, 1f))
                .height(AppConfig.BitcoinNetwork.MINER_BAR_HEIGHT_DP.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
    }
}

/** Who found the blocks of the last 24 hours: the biggest ones, and the others together. */
@Composable
private fun Miners(miners: List<MinerShare>) {
    val locale = appLocale()
    val shown = miners.take(AppConfig.BitcoinNetwork.MINERS_SHOWN)
    val others = miners.drop(AppConfig.BitcoinNetwork.MINERS_SHOWN)
    val rows = shown + listOfNotNull(
        MinerShare(stringResource(R.string.network_other_miners), others.sumOf { it.blocks }, others.sumOf { it.share })
            .takeIf { others.isNotEmpty() }
    )
    SectionHeader(stringResource(R.string.network_section_miners))
    GroupCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { miner ->
                Column(modifier = Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextPair(miner.name, formatShare(miner.share, decimals = 1, locale))
                    ShareBar(miner.share.toFloat())
                }
            }
        }
    }
}

@Composable
private fun LatestBlocks(blocks: List<Block>, nowMillis: Long) {
    val locale = appLocale()
    SectionHeader(stringResource(R.string.network_section_blocks))
    CardGroup {
        blocks.forEachIndexed { index, block ->
            GroupCard(shape = groupedShape(index, blocks.size)) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}) {
                    TextPair(formatCount(block.height, locale), ageText(block.atMillis, nowMillis).orEmpty())
                    Text(
                        text = "${block.miner} · ${formatCoins(block.rewardSats, locale)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TextPair(start: String, end: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = start,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(text = end, style = FinancialText.Change, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** The source and its license, which must stay beside the data. */
@Composable
private fun Credit() {
    val context = LocalContext.current
    val dark = isAppDark()
    FlowRow(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
        TextButton(onClick = { openInApp(context, AppConfig.BitcoinNetwork.SOURCE_PAGE_URL, dark) }) {
            Text(stringResource(R.string.network_source, AppConfig.BitcoinNetwork.SOURCE_NAME))
        }
        TextButton(onClick = { openInApp(context, AppConfig.BitcoinNetwork.LICENSE_URL, dark) }) {
            Text(AppConfig.BitcoinNetwork.LICENSE_NAME)
        }
    }
}
