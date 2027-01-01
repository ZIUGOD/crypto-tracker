package com.example.crypto_tracker.ui

import android.content.Context
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.posting.PriceNotifier
import com.example.crypto_tracker.ui.home.HomeScreen
import com.example.crypto_tracker.ui.home.HomeViewModel
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.ui.theme.CryptotrackerTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Home while the user hides every coin but Bitcoin, over prices made up here. */
@RunWith(AndroidJUnit4::class)
class BitcoinHomeTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val bitcoin = CryptoCoin(
        "bitcoin", 1, "BTC", "Bitcoin", 50_000.0, -3.1,
        high24h = 52_000.0, low24h = 49_000.0, marketCap = 9.8e11, totalVolume = 1.4e10, priceChangePercentage30d = 4.0
    )
    private val other = CryptoCoin("test-other", 2, "OTH", "Othercoin", 10.0, 1.0)
    private var hidden by mutableStateOf(setOf(HideablePart.OTHER_COINS))

    private class Repository(private val coins: List<CryptoCoin>, private val history: List<Double>) : ICryptoRepository {
        override suspend fun fetchTopCryptos(focus: Set<String>) = Result.success(coins)
        override suspend fun fetchHistories(coins: List<CryptoCoin>) = coins.associate { it.id to history }
    }

    private object Pins : PinnedCoinsStore {
        var ids = emptySet<String>()
        override fun hasSelection() = true
        override fun getSelectedCoinIds() = ids
        override fun setSelectedCoinIds(coinIds: Set<String>) { ids = coinIds }
    }

    private object Silent : PriceNotifier {
        override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) = Unit
    }

    private fun show(coin: CryptoCoin = bitcoin, history: List<Double> = List(24) { 49_000.0 + it * 100 }) {
        Pins.ids = emptySet()
        val viewModel = HomeViewModel(Repository(listOf(coin, other), history), Pins, Silent, flowOf(true))
        compose.setContent {
            CryptotrackerTheme(ThemeMode.LIGHT, dynamicColor = false) {
                CompositionLocalProvider(LocalOverscrollFactory provides null, LocalHiddenParts provides hidden) { HomeScreen(viewModel = viewModel) }
            }
        }
    }

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)
    private fun node(id: Int) = compose.onNodeWithText(text(id))

    /** The chart is asked for a moment after the screen is drawn. */
    private fun waitFor(what: SemanticsMatcher) {
        compose.waitUntil(5_000) { compose.onAllNodes(what).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(what).assertIsDisplayed()
    }

    @Test
    fun everythingIsInSightWithNothingToOpen() {
        show()
        compose.onNodeWithText("Othercoin").assertDoesNotExist()
        compose.onNodeWithContentDescription(text(R.string.home_search)).assertDoesNotExist()
        waitFor(hasContentDescription(text(R.string.coin_chart_description, "Bitcoin", text(R.string.coin_chart_title))))
        listOf(
            R.string.coin_stat_low_24h, R.string.coin_stat_high_24h, R.string.coin_chart_title_30d, R.string.coin_stat_market_cap,
            R.string.coin_stat_volume_24h, R.string.portfolio_title, R.string.converter_title, R.string.alert_create, R.string.start_here_from_bitcoin
        ).forEach { node(it).performScrollTo().assertIsDisplayed() }
    }

    @Test
    fun aNumberTellsWhatItMeans() {
        show()
        node(R.string.coin_chart_title_30d).performScrollTo().performClick()
        node(R.string.coin_stat_change_30d_explained).assertIsDisplayed()
        node(R.string.stat_explain_close).performClick()
        node(R.string.coin_stat_change_30d_explained).assertDoesNotExist()
    }

    @Test
    fun whatIsHiddenStaysHidden() {
        hidden = hidden + setOf(HideablePart.NUMBERS, HideablePart.PORTFOLIO, HideablePart.ALERTS)
        show()
        listOf(R.string.coin_stat_low_24h, R.string.coin_stat_market_cap, R.string.portfolio_title, R.string.alert_create)
            .forEach { node(it).assertDoesNotExist() }
        node(R.string.converter_title).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theBellPinsAndUnpins() {
        show()
        val bell = compose.onNodeWithContentDescription(text(R.string.coin_pin_notification, "Bitcoin"))
        bell.assertIsOff().performClick()
        bell.assertIsOn()
        assertEquals(setOf("bitcoin"), Pins.ids)
    }

    @Test
    fun whatTheProviderDidNotSendIsLeftOut() {
        show(CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 50_000.0, 1.0), history = emptyList())
        waitFor(hasText(text(R.string.coin_chart_unavailable)))
        listOf(R.string.coin_stat_low_24h, R.string.coin_stat_market_cap, R.string.coin_stat_volume_24h).forEach { node(it).assertDoesNotExist() }
    }

    @Test
    fun theOtherCoinsComeBackToTheList() {
        show()
        hidden = emptySet()
        compose.onNodeWithText("Othercoin").assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.home_search)).assertIsDisplayed()
        hidden = setOf(HideablePart.OTHER_COINS)
        compose.onNodeWithText("Othercoin").assertDoesNotExist()
    }
}
