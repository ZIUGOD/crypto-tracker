package com.example.crypto_tracker.ui

import android.content.Context
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.portfolio.PortfolioStore
import com.example.crypto_tracker.posting.PriceNotifier
import com.example.crypto_tracker.ui.home.HomeViewModel
import com.example.crypto_tracker.ui.portfolio.PortfolioScreen
import com.example.crypto_tracker.ui.portfolio.PortfolioViewModel
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.ui.theme.CryptotrackerTheme
import com.example.crypto_tracker.ui.wallet.WalletViewModel
import com.example.crypto_tracker.wallet.DayPrices
import com.example.crypto_tracker.wallet.WalletStore
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/** The portfolio over prices and holdings made up here: those of the device are never touched. */
@RunWith(AndroidJUnit4::class)
class PortfolioScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = PortfolioStore()
    private var timesSentToHome = 0

    private class Repository(private val isOffline: Boolean) : ICryptoRepository {
        private val coins = listOf(CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 50_000.0, -3.1), CryptoCoin("test-other", 2, "OTH", "Othercoin", 10.0, 1.0))
        override suspend fun fetchTopCryptos(focus: Set<String>) = if (isOffline) Result.failure(IOException("offline")) else Result.success(coins)
        override suspend fun fetchHistories(coins: List<CryptoCoin>) = emptyMap<String, List<Double>>()
    }

    private object Pins : PinnedCoinsStore {
        override fun hasSelection() = true
        override fun getSelectedCoinIds() = emptySet<String>()
        override fun setSelectedCoinIds(coinIds: Set<String>) = Unit
    }

    private object Silent : PriceNotifier {
        override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) = Unit
    }

    private fun show(hidden: Set<HideablePart> = setOf(HideablePart.OTHER_COINS), isOffline: Boolean = false) {
        val home = HomeViewModel(Repository(isOffline), Pins, Silent, flowOf(!isOffline))
        val portfolio = PortfolioViewModel(store)
        val noPrices = DayPrices { entries, _ -> entries }
        val wallet = WalletViewModel(WalletStore(), store, noPrices, { PriceCurrency.Default }, { "" })
        compose.setContent {
            CryptotrackerTheme(ThemeMode.LIGHT, dynamicColor = false) {
                CompositionLocalProvider(LocalOverscrollFactory provides null, LocalHiddenParts provides hidden) {
                    PortfolioScreen(
                        onChooseCoin = { timesSentToHome++ },
                        homeViewModel = home,
                        viewModel = portfolio,
                        walletViewModel = wallet
                    )
                }
            }
        }
    }

    private fun node(id: Int) = compose.onNodeWithText(context.getString(id))
    private fun amountField() = compose.onNode(hasSetTextAction() and hasText(context.getString(R.string.portfolio_amount, "BTC")))

    @Test
    fun withBitcoinAlone_theAmountIsTypedRightHere() {
        show()
        node(R.string.portfolio_empty_bitcoin).assertIsDisplayed()
        node(R.string.portfolio_type).performClick()
        amountField().performTextInput("2")
        node(R.string.dialog_save).performClick()

        assertEquals("nobody is sent to choose a coin", 0, timesSentToHome)
        assertEquals(listOf("bitcoin" to 2.0), store.holdings.value.map { it.coinId to it.amount })
        compose.onNodeWithText("2 BTC").assertIsDisplayed()

        node(R.string.portfolio_change_bitcoin).performClick()
        amountField().performTextReplacement("3")
        node(R.string.dialog_save).performClick()
        assertEquals(3.0, store.holdings.value.single().amount, 0.0)

        node(R.string.portfolio_change_bitcoin).performClick()
        node(R.string.portfolio_remove).performClick()
        assertTrue(store.holdings.value.isEmpty())
        node(R.string.portfolio_empty_bitcoin).assertIsDisplayed()
    }

    @Test
    fun withoutAPrice_theAmountCanBeNotedAllTheSame() {
        show(isOffline = true)
        node(R.string.portfolio_type).performClick()
        amountField().performTextInput("2")
        node(R.string.dialog_save).performClick()
        assertEquals(2.0, store.holdings.value.single().amount, 0.0)
    }

    @Test
    fun theHiddenCoinsAreNotLost() {
        store.put(Holding("test-other", "OTH", "Othercoin", amount = 5.0))
        show()
        node(R.string.portfolio_hidden_coins).assertIsDisplayed()
        node(R.string.portfolio_type).performClick()
        amountField().performTextInput("1")
        node(R.string.dialog_save).performClick()
        assertEquals(setOf("test-other", "bitcoin"), store.holdings.value.map { it.coinId }.toSet())
    }

    @Test
    fun withEveryCoin_itStillAsksWhichOne() {
        show(hidden = emptySet())
        node(R.string.portfolio_empty).assertIsDisplayed()
        node(R.string.portfolio_type).performClick()
        assertEquals(1, timesSentToHome)
    }
}
