package com.example.crypto_tracker.ui.network

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.Issuance
import com.example.crypto_tracker.ui.components.Branches
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.Figure
import com.example.crypto_tracker.ui.components.FigureRow
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.LinkCard
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.SkeletonLine
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.skeletonPulse
import com.example.crypto_tracker.ui.components.switchHaptic
import com.example.crypto_tracker.ui.news.ageText

/** The network on Home: the user opens and closes it there, and only while it is open is anything asked for. */
@Composable
internal fun NetworkSection(viewModel: BitcoinNetworkViewModel, coin: CryptoCoin, isPriceRecent: Boolean, onSeeAll: () -> Unit) {
    val isOpen by viewModel.isOpen.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.readChoice()
        onStopOrDispose {}
    }
    if (isOpen) KeepFresh(viewModel, withDetails = false)
    NetworkSummary(state, isOpen, coin, isPriceRecent, viewModel::setOpen, onSeeAll)
}

/** Live for as long as this is on screen and the app in sight. */
@Composable
internal fun KeepFresh(viewModel: BitcoinNetworkViewModel, withDetails: Boolean) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle, withDetails) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.keepFresh(withDetails) }
    }
}

@Composable
private fun NetworkSummary(
    state: NetworkUiState,
    isOpen: Boolean,
    coin: CryptoCoin,
    isPriceRecent: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onSeeAll: () -> Unit
) {
    val haptics = rememberHaptics()
    val turn by animateFloatAsState(if (isOpen) 180f else 0f, label = "networkArrow")
    Column {
        GroupCard(shape = groupedShape(0, if (isOpen) 2 else 1)) {
            PreferenceRow(
                icon = Icons.Outlined.Hub,
                title = stringResource(R.string.network_title),
                description = stringResource(R.string.network_description),
                modifier = Modifier.toggleable(isOpen, role = Role.Switch) {
                    haptics.perform(switchHaptic(it))
                    onOpenChange(it)
                },
                trailing = {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(turn)
                    )
                }
            )
        }
        Branches(isOpen) {
            CardGroup(modifier = Modifier.padding(top = AppConfig.Design.GROUP_ITEM_GAP_DP.dp)) {
                val figures = summaryFigures(state, coin, isPriceRecent)
                when {
                    figures.isNotEmpty() -> figures.forEach { FigureRow(it, groupedShape(1, 3)) }
                    state.summaryFailed -> NetworkUnavailable()
                    else -> NetworkSkeleton(SUMMARY_LINES)
                }
                val since = state.staleSince(withDetails = false)
                LinkCard(
                    icon = Icons.Outlined.ViewInAr,
                    title = stringResource(R.string.network_see_all),
                    description = if (since == null) stringResource(R.string.network_source, AppConfig.BitcoinNetwork.SOURCE_NAME)
                    else stringResource(R.string.home_status_saved, ageText(since, state.nowMillis).orEmpty()),
                    trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    shape = groupedShape(1, 2),
                    onClick = onSeeAll
                )
            }
        }
    }
}

private const val SUMMARY_LINES = 3

/** The three that say most: whether it is alive, what sending costs and when the next halving comes. */
@Composable
private fun summaryFigures(state: NetworkUiState, coin: CryptoCoin, isPriceRecent: Boolean): List<Figure> {
    val last = state.network.blocks.firstOrNull() ?: return emptyList()
    val locale = appLocale()
    return listOfNotNull(
        Figure(
            R.string.network_last_block,
            R.string.network_last_block_explained,
            "${formatCount(last.height, locale)} · ${ageText(last.atMillis, state.nowMillis)}"
        ),
        state.network.fees?.let {
            Figure(
                R.string.network_fee,
                R.string.network_fee_explained,
                formatTransferCost(it.nextBlock, coin, isPriceRecent, locale) ?: formatFeeRate(it.nextBlock, locale)
            )
        },
        Figure(
            R.string.network_halving,
            R.string.network_halving_explained,
            "≈ " + dateText(Issuance(last.height).halvingAtMillis(state.nowMillis), "MMMy")
        )
    )
}

/** Nothing came and nothing is saved. It is asked for again by itself. */
@Composable
internal fun NetworkUnavailable() {
    GroupCard(shape = groupedShape(1, 3)) {
        Text(
            text = stringResource(R.string.network_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

/** [lines] numbers on their way, each as tall as the real one. */
@Composable
internal fun NetworkSkeleton(lines: Int) {
    val description = stringResource(R.string.network_loading)
    Column(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp)
    ) {
        repeat(lines) {
            GroupCard(shape = groupedShape(1, 3)) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp).skeletonPulse()) {
                    SkeletonLine(MaterialTheme.typography.bodyMedium, widthFraction = 0.6f)
                }
            }
        }
    }
}
