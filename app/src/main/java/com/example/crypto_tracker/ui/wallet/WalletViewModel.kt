package com.example.crypto_tracker.ui.wallet

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.CurrencyPreferences
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.portfolio.PortfolioStore
import com.example.crypto_tracker.wallet.BinanceDayPrices
import com.example.crypto_tracker.wallet.DayPrices
import com.example.crypto_tracker.wallet.UnknownHistoryException
import com.example.crypto_tracker.wallet.WalletCsv
import com.example.crypto_tracker.wallet.WalletEntry
import com.example.crypto_tracker.wallet.WalletPosition
import com.example.crypto_tracker.wallet.WalletStore
import com.example.crypto_tracker.wallet.mergeEntries
import com.example.crypto_tracker.wallet.positionOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Where the import of a file is. Nothing is saved before the user accepts a [Preview]. */
sealed interface WalletImport {
    data object Idle : WalletImport
    data object Reading : WalletImport

    /** Looking up what bitcoin was worth on each day, in currency number [current] of [total]. */
    data class Pricing(val current: Int, val total: Int) : WalletImport

    /** @property replacesTyped Whether bitcoin typed by hand in the portfolio would be replaced. */
    data class Preview(
        val entries: List<WalletEntry>,
        val newCount: Int,
        val position: WalletPosition,
        val currency: PriceCurrency,
        val replacesTyped: Boolean
    ) : WalletImport

    data class Failed(val reason: WalletImportError) : WalletImport
}

enum class WalletImportError { UNKNOWN_FORMAT, EMPTY, UNREADABLE }

/** The imported Bitcoin history. Every change goes on to the portfolio, as its amount and average price of bitcoin. */
class WalletViewModel(
    private val store: WalletStore,
    private val portfolio: PortfolioStore,
    private val dayPrices: DayPrices,
    private val currency: () -> PriceCurrency,
    private val readText: suspend (String) -> String
) : ViewModel() {
    val entries: StateFlow<List<WalletEntry>> = store.entries

    private val _import = MutableStateFlow<WalletImport>(WalletImport.Idle)
    val import: StateFlow<WalletImport> = _import.asStateFlow()

    private var reading: Job? = null

    /** @param uri Address of the file, picked by the user or shared by a wallet. */
    fun read(uri: String) {
        reading?.cancel()
        _import.value = WalletImport.Reading
        reading = viewModelScope.launch {
            _import.value = try {
                val imported = WalletCsv.parse(readText(uri))
                if (imported.isEmpty()) WalletImport.Failed(WalletImportError.EMPTY) else preview(imported)
            } catch (e: CancellationException) {
                throw e
            } catch (_: UnknownHistoryException) {
                WalletImport.Failed(WalletImportError.UNKNOWN_FORMAT)
            } catch (_: Exception) {
                WalletImport.Failed(WalletImportError.UNREADABLE)
            }
        }
    }

    private suspend fun preview(imported: List<WalletEntry>): WalletImport.Preview {
        val saved = store.entries.value
        val savedIds = saved.mapTo(HashSet()) { it.id }
        val all = dayPrices.fill(mergeEntries(saved, imported)) { current, total ->
            // Not over the end of an import that was given up.
            _import.update { if (it is WalletImport.Reading || it is WalletImport.Pricing) WalletImport.Pricing(current, total) else it }
        }
        val currency = currency()
        return WalletImport.Preview(
            entries = all,
            newCount = all.count { it.id !in savedIds },
            position = positionOf(all, currency),
            currency = currency,
            replacesTyped = saved.isEmpty() && portfolio.holdings.value.any { it.coinId == BITCOIN_ID }
        )
    }

    fun accept() {
        val preview = _import.value as? WalletImport.Preview ?: return
        _import.value = WalletImport.Idle
        change(preview.entries)
    }

    fun dismissImport() {
        reading?.cancel()
        _import.value = WalletImport.Idle
    }

    fun update(entry: WalletEntry) = change(store.entries.value.map { if (it.id == entry.id) entry else it })

    /** Forgets the history and the bitcoin it put in the portfolio. */
    fun removeAll() {
        store.set(emptyList())
        portfolio.remove(BITCOIN_ID)
    }

    /** After a change of currency in Settings the average is worked out again, with the rates of each day. */
    fun refresh() {
        if (store.entries.value.isNotEmpty()) updatePortfolio()
    }

    private fun change(entries: List<WalletEntry>) {
        store.set(entries)
        updatePortfolio()
    }

    private fun updatePortfolio() {
        val currency = currency()
        val position = positionOf(store.entries.value, currency)
        val old = portfolio.holdings.value.find { it.coinId == BITCOIN_ID }
        if (position.coins <= 0.0) {
            if (old != null) portfolio.remove(BITCOIN_ID)
            return
        }
        val new = Holding(BITCOIN_ID, "BTC", "Bitcoin", position.coins, position.averagePrice, currency, old?.imageUrl)
        if (new != old) portfolio.put(new)
    }

    companion object {
        const val BITCOIN_ID = AppConfig.Market.BITCOIN_ID

        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val currencies = CurrencyPreferences(app)
                WalletViewModel(
                    store = WalletStore.shared(app),
                    portfolio = PortfolioStore.shared(app),
                    dayPrices = BinanceDayPrices(),
                    currency = currencies::getCurrency,
                    readText = { uri -> withContext(Dispatchers.IO) { readFile(app.contentResolver, Uri.parse(uri)) } }
                )
            }
        }

        /** Only what another app offers (`content://`), and never an endless file. */
        private fun readFile(resolver: ContentResolver, uri: Uri): String {
            if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("Not a shared file")
            val limit = AppConfig.Wallet.MAX_FILE_CHARS
            val text = StringBuilder()
            val buffer = CharArray(8_192)
            val stream = resolver.openInputStream(uri) ?: throw IOException("No content")
            stream.bufferedReader().use { reader ->
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    text.append(buffer, 0, count)
                    if (text.length > limit) throw IOException("File too big")
                }
            }
            return text.toString()
        }
    }
}
