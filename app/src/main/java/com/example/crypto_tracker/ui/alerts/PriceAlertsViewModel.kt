package com.example.crypto_tracker.ui.alerts

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.alerts.PriceAlert
import com.example.crypto_tracker.alerts.PriceAlertStore
import com.example.crypto_tracker.alerts.PriceAlertSync
import com.example.crypto_tracker.alerts.WorkManagerPriceAlertSync
import com.example.crypto_tracker.data.model.CryptoCoin
import kotlinx.coroutines.flow.StateFlow

/** The user's price alerts, for the coin cards and for Settings. Every change re-times the background check. */
class PriceAlertsViewModel(
    private val store: PriceAlertStore,
    private val sync: PriceAlertSync
) : ViewModel() {
    val alerts: StateFlow<List<PriceAlert>> = store.alerts

    /** @param isPriceRecent False when [coin] is shown from saved data (see [PriceAlert.of]). */
    fun create(coin: CryptoCoin, target: Double, isPriceRecent: Boolean) {
        if (store.add(PriceAlert.of(coin, target, isPriceRecent))) sync.update()
    }

    fun setActive(alert: PriceAlert, active: Boolean) {
        store.setActive(alert.id, active)
        sync.update()
    }

    fun delete(alert: PriceAlert) {
        store.remove(alert.id)
        sync.update()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                PriceAlertsViewModel(PriceAlertStore.shared(app), WorkManagerPriceAlertSync(app))
            }
        }
    }
}
