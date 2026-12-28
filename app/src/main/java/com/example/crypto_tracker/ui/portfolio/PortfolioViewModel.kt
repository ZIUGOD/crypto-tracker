package com.example.crypto_tracker.ui.portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.portfolio.PortfolioStore
import kotlinx.coroutines.flow.StateFlow

/** The user's holdings, for the Portfolio tab and the coin cards. The prices are those of the Home screen. */
class PortfolioViewModel(private val store: PortfolioStore) : ViewModel() {
    val holdings: StateFlow<List<Holding>> = store.holdings

    fun save(holding: Holding) = store.put(holding)

    fun remove(coinId: String) = store.remove(coinId)

    companion object {
        val Factory = viewModelFactory {
            initializer { PortfolioViewModel(PortfolioStore.shared(checkNotNull(this[APPLICATION_KEY]))) }
        }
    }
}
