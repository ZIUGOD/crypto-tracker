package com.example.crypto_tracker.ui.network

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.BitcoinNetwork
import com.example.crypto_tracker.data.preferences.BitcoinNetworkPreferences
import com.example.crypto_tracker.data.repository.BitcoinNetworkRepository
import com.example.crypto_tracker.data.repository.connectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update

/**
 * @param nowMillis When it was last looked at, which ages are counted from.
 * @param summaryFailed Whether the blocks were asked for and are still missing, and [detailsFailed] the rest.
 */
data class NetworkUiState(
    val network: BitcoinNetwork,
    val nowMillis: Long,
    val summaryFailed: Boolean = false,
    val detailsFailed: Boolean = false
) {
    /** When what is on screen was confirmed, if that was too long ago to be called live. */
    fun staleSince(withDetails: Boolean): Long? =
        listOfNotNull(network.summaryAtMillis, network.detailsAtMillis.takeIf { withDetails }).minOrNull()
            ?.takeIf { nowMillis - it !in 0 until AppConfig.BitcoinNetwork.RECENT_FOR_MS }
}

/** The network section of the Bitcoin Home and its full screen. It asks for nothing by itself: see [keepFresh]. */
class BitcoinNetworkViewModel(
    private val repository: BitcoinNetworkRepository,
    private val preferences: BitcoinNetworkPreferences,
    private val connected: Flow<Boolean>,
    private val now: () -> Long = System::currentTimeMillis
) : ViewModel() {
    private val _isOpen = MutableStateFlow(preferences.isOpen)
    val isOpen = _isOpen.asStateFlow()

    private val _state = MutableStateFlow(NetworkUiState(repository.saved(), now()))
    val state = _state.asStateFlow()

    /** Call when the section is shown: the same choice is in Settings. */
    fun readChoice() {
        _isOpen.value = preferences.isOpen
    }

    fun setOpen(open: Boolean) {
        preferences.isOpen = open
        _isOpen.value = open
    }

    /** Asks now, every minute and as soon as the connection is back, for as long as the caller lives: what needs it on screen. */
    suspend fun keepFresh(withDetails: Boolean) {
        connected.collectLatest {
            while (true) {
                val network = repository.refresh(withDetails)
                _state.update {
                    NetworkUiState(
                        network = network,
                        nowMillis = now(),
                        summaryFailed = network.blocks.isEmpty(),
                        detailsFailed = if (withDetails) network.detailsAtMillis == null else it.detailsFailed
                    )
                }
                delay(AppConfig.BitcoinNetwork.POLL_INTERVAL_MS)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                BitcoinNetworkViewModel(BitcoinNetworkRepository(app), BitcoinNetworkPreferences(app), connectionState(app))
            }
        }
    }
}
