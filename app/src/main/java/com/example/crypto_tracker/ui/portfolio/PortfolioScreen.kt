package com.example.crypto_tracker.ui.portfolio

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crypto_tracker.BuildConfig
import com.example.crypto_tracker.LocalBarRoom
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.CurrencyPreferences
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.screenEndRoom
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.format.formatAmount
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.formatGain
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.format.roundedChange
import com.example.crypto_tracker.portfolio.Gain
import com.example.crypto_tracker.portfolio.HoldingValue
import com.example.crypto_tracker.portfolio.PortfolioSummary
import com.example.crypto_tracker.portfolio.summaryOf
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.CoinBadge
import com.example.crypto_tracker.ui.components.Footnote
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.LinkCard
import com.example.crypto_tracker.ui.components.ScreenHeader
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.home.HomeUiState
import com.example.crypto_tracker.ui.home.HomeViewModel
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.simple.textFor
import com.example.crypto_tracker.ui.theme.FinancialText
import com.example.crypto_tracker.ui.wallet.WalletHelpDialog
import com.example.crypto_tracker.ui.wallet.WalletImportDialog
import com.example.crypto_tracker.ui.wallet.WalletScreen
import com.example.crypto_tracker.ui.wallet.WalletViewModel

/**
 * What the user has, at the prices of the Home screen, which [homeViewModel] keeps up to date on this tab too.
 *
 * @param sharedFile Address of a wallet history to import right away, or null.
 */
@Composable
fun PortfolioScreen(
    onChooseCoin: () -> Unit,
    modifier: Modifier = Modifier,
    onShowAllCoins: () -> Unit = {},
    sharedFile: String? = null,
    onSharedFileRead: () -> Unit = {},
    homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    viewModel: PortfolioViewModel = viewModel(factory = PortfolioViewModel.Factory),
    walletViewModel: WalletViewModel = viewModel(factory = WalletViewModel.Factory)
) {
    val context = LocalContext.current
    val allHoldings by viewModel.holdings.collectAsStateWithLifecycle()
    val onlyBitcoin = HideablePart.OTHER_COINS in LocalHiddenParts.current
    val holdings = remember(allHoldings, onlyBitcoin) {
        if (onlyBitcoin) allHoldings.filter { it.coinId == WalletViewModel.BITCOIN_ID } else allHoldings
    }
    val market by homeViewModel.uiState.collectAsStateWithLifecycle()
    val prices = market as? HomeUiState.Success
    val summary = remember(holdings, prices?.coins) { summaryOf(holdings, prices?.coins.orEmpty()) }
    var editedCoinId by rememberSaveable { mutableStateOf<String?>(null) }
    val walletEntries by walletViewModel.entries.collectAsStateWithLifecycle()
    val walletImport by walletViewModel.import.collectAsStateWithLifecycle()
    var showWallet by rememberSaveable { mutableStateOf(false) }
    var showWalletHelp by rememberSaveable { mutableStateOf(false) }
    // Any type: file managers do not agree on the one of a CSV. The content decides.
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) walletViewModel.read(uri.toString())
    }
    val pickFile = { filePicker.launch(arrayOf("*/*")) }

    LaunchedEffect(sharedFile) {
        if (sharedFile != null) {
            walletViewModel.read(sharedFile)
            onSharedFileRead()
        }
    }

    // After a change of currency in Settings, the same as on the Home screen.
    LifecycleResumeEffect(homeViewModel) {
        homeViewModel.onScreenShown()
        walletViewModel.refresh()
        onPauseOrDispose {}
    }

    if (showWalletHelp) {
        WalletHelpDialog(
            onPickFile = {
                showWalletHelp = false
                pickFile()
            },
            onDismiss = { showWalletHelp = false }
        )
    }
    WalletImportDialog(walletImport, onAccept = walletViewModel::accept, onDismiss = walletViewModel::dismissImport)

    val screenModifier = modifier.fillMaxSize().padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
    if (showWallet && walletEntries.isNotEmpty()) {
        WalletScreen(
            entries = walletEntries,
            currency = holdings.find { it.coinId == WalletViewModel.BITCOIN_ID }?.currency ?: summary.currency,
            onBack = { showWallet = false },
            onPickFile = pickFile,
            onUpdate = walletViewModel::update,
            onRemoveAll = {
                showWallet = false
                walletViewModel.removeAll()
            },
            modifier = screenModifier
        )
        return
    }

    val walletAction = WalletAction(hasHistory = walletEntries.isNotEmpty(), onOpen = { showWallet = true }, onImport = { showWalletHelp = true })
    val edit = { coinId: String -> if (coinId == WalletViewModel.BITCOIN_ID && walletEntries.isNotEmpty()) showWallet = true else editedCoinId = coinId }
    val typing = when {
        !onlyBitcoin -> TypeAction(R.string.portfolio_type, R.string.portfolio_type_description) {
            homeViewModel.startChoosing()
            onChooseCoin()
        }
        // The amount comes from the imported history, which has a card of its own.
        walletEntries.isNotEmpty() -> null
        holdings.isEmpty() -> TypeAction(R.string.portfolio_type, R.string.portfolio_type_description_bitcoin) { edit(WalletViewModel.BITCOIN_ID) }
        else -> TypeAction(R.string.portfolio_change_bitcoin, null) { edit(WalletViewModel.BITCOIN_ID) }
    }
    Column(modifier = screenModifier) {
        ScreenHeader(title = stringResource(R.string.portfolio_title))
        // Otherwise they would seem lost.
        if (holdings.size < allHoldings.size) {
            Footnote(stringResource(R.string.portfolio_hidden_coins))
            TextButton(onClick = onShowAllCoins) { Text(stringResource(R.string.home_show_all)) }
        }
        if (holdings.isEmpty()) EmptyPortfolio(typing = typing, walletAction = walletAction)
        else PortfolioContent(
            summary,
            savedAt = prices?.takeIf { it.isStale }?.lastUpdated,
            typing = typing,
            walletAction = walletAction,
            onEdit = edit
        )
    }

    val edited = summary.items.find { it.holding.coinId == editedCoinId }
        ?: if (onlyBitcoin && editedCoinId == WalletViewModel.BITCOIN_ID) newBitcoin(prices?.coins, context) else null
    edited?.let { item ->
        HoldingDialog(
            holding = item.holding,
            coin = item.coin,
            onSave = {
                viewModel.save(it)
                editedCoinId = null
            },
            onRemove = {
                viewModel.remove(item.holding.coinId)
                editedCoinId = null
            },
            onDismiss = { editedCoinId = null }
        )
    }
}

/** Bitcoin before the user has any here. Without a price yet, the amount can be noted all the same. */
private fun newBitcoin(coins: List<CryptoCoin>?, context: Context): HoldingValue {
    val coin = coins?.find { it.id == WalletViewModel.BITCOIN_ID }
    val holding = coin?.let(::newHolding)
        ?: Holding(WalletViewModel.BITCOIN_ID, "BTC", "Bitcoin", amount = 0.0, currency = CurrencyPreferences(context).getCurrency())
    return HoldingValue(holding, coin)
}

/** How to type in what the user has: for any coin, through the list of Home; for Bitcoin alone, right here. */
private class TypeAction(@param:StringRes val title: Int, @param:StringRes val description: Int?, val onClick: () -> Unit)

private class WalletAction(val hasHistory: Boolean, val onOpen: () -> Unit, val onImport: () -> Unit)

/** The two ways to fill the portfolio: typing or the file of a wallet. An imported history takes the place of the second. */
@Composable
private fun AddOptions(typing: TypeAction?, wallet: WalletAction, modifier: Modifier = Modifier) {
    val showsWallet = wallet.hasHistory || BuildConfig.WALLET_IMPORT
    val count = listOfNotNull(typing, wallet.takeIf { showsWallet }).size
    CardGroup(modifier) {
        if (typing != null) LinkCard(
            icon = Icons.Outlined.Edit,
            title = stringResource(typing.title),
            description = typing.description?.let { stringResource(it) },
            trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            shape = groupedShape(0, count),
            onClick = typing.onClick
        )
        if (showsWallet) LinkCard(
            icon = if (wallet.hasHistory) Icons.Outlined.History else Icons.Outlined.FileOpen,
            title = stringResource(if (wallet.hasHistory) R.string.wallet_title else R.string.wallet_import),
            description = stringResource(if (wallet.hasHistory) R.string.wallet_title_description else R.string.wallet_import_description),
            trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            shape = groupedShape(count - 1, count),
            onClick = if (wallet.hasHistory) wallet.onOpen else wallet.onImport
        )
    }
}

/** @param savedAt Time of the prices when they are old ones. */
@Composable
private fun PortfolioContent(
    summary: PortfolioSummary,
    savedAt: String?,
    typing: TypeAction?,
    walletAction: WalletAction,
    onEdit: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = screenEndRoom())
    ) {
        item(key = "total") { TotalCard(summary, savedAt, Modifier.padding(bottom = 12.dp)) }
        itemsIndexed(summary.items, key = { _, item -> item.holding.coinId }) { index, item ->
            GroupCard(shape = groupedShape(index, summary.items.size)) { HoldingRow(item, onClick = { onEdit(item.holding.coinId) }) }
        }
        item(key = "add") { AddOptions(typing, walletAction, Modifier.padding(vertical = 12.dp)) }
        item(key = "note") { Footnote(stringResource(R.string.portfolio_note)) }
    }
}

@Composable
private fun TotalCard(summary: PortfolioSummary, savedAt: String?, modifier: Modifier = Modifier) {
    val locale = appLocale()
    GroupCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.portfolio_total),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            val totalStyle = MaterialTheme.typography.headlineMedium
            Text(
                text = summary.total?.let { formatSmartPrice(it, summary.currency, locale) } ?: "–",
                style = totalStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = totalStyle.fontSize)
            )
            summary.dayGain?.let { GainLine(stringResource(R.string.portfolio_day_change), it, summary.currency) }
            summary.gain?.let {
                val label = if (summary.isGainPartial) stringResource(R.string.portfolio_gain_partial, summary.currency.code)
                else stringResource(R.string.portfolio_gain)
                GainLine(label, it, summary.currency)
            }
            if (savedAt != null) Note(stringResource(R.string.home_status_saved, savedAt))
            if (summary.withoutPrice.isNotEmpty()) {
                Note(stringResource(R.string.portfolio_without_price, summary.withoutPrice.joinToString { it.symbol }))
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Direction is told by the sign, not by color alone. */
@Composable
private fun gainColor(gain: Gain) =
    if (roundedChange(gain.percent) >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error

@Composable
private fun GainLine(label: String, gain: Gain, currency: PriceCurrency) {
    val locale = appLocale()
    Column {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = "${formatGain(gain.money, currency, locale)} (${formatChange(gain.percent, locale)})",
            style = FinancialText.Stat,
            color = gainColor(gain)
        )
    }
}

@Composable
private fun HoldingRow(item: HoldingValue, onClick: () -> Unit) {
    val locale = appLocale()
    val holding = item.holding
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.portfolio_edit), onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoinBadge(item.coin?.imageUrl ?: holding.imageUrl, holding.symbol.take(1), AppConfig.Design.ICON_BADGE_SIZE_DP.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = holding.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatAmount(holding.amount, locale)} ${holding.symbol}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            holding.averagePrice?.let { Note(stringResource(R.string.portfolio_average, formatSmartPrice(it, holding.currency, locale))) }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = item.value?.let { formatSmartPrice(it, item.coin!!.currency, locale) } ?: "–",
                style = FinancialText.Price,
                color = MaterialTheme.colorScheme.onSurface
            )
            item.gain?.let {
                Text(text = formatChange(it.percent, locale), style = FinancialText.Change, color = gainColor(it))
            }
        }
    }
}

@Composable
private fun EmptyPortfolio(typing: TypeAction?, walletAction: WalletAction) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 24.dp, bottom = 24.dp + LocalBarRoom.current),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = Icons.Outlined.AccountBalanceWallet,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp)
        )
        Text(
            text = stringResource(textFor(R.string.portfolio_empty, R.string.portfolio_empty_bitcoin)),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        AddOptions(typing, walletAction)
    }
}
