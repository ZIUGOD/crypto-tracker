package com.example.crypto_tracker.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.notification.PriceNotifier
import com.example.crypto_tracker.ui.home.HomeScreen
import com.example.crypto_tracker.ui.home.HomeViewModel
import com.example.crypto_tracker.ui.theme.CryptotrackerTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/** The Home screen with its real ViewModel over prices made up here, so it needs no network and changes nothing saved. */
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val coins = listOf("Alphacoin", "Betacoin", "Gammacoin").mapIndexed { index, name ->
        CryptoCoin("test-${name.lowercase()}", index + 1, name.take(3).uppercase(), name, 100.0 - index, 1.0)
    }

    private class Repository(var answer: Result<List<CryptoCoin>>) : ICryptoRepository {
        override suspend fun fetchTopCryptos(focus: Set<String>) = answer
        override suspend fun fetchHistories(coins: List<CryptoCoin>) = coins.associate { it.id to List(24) { hour -> 90.0 + hour } }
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

    private fun show(repository: Repository = Repository(Result.success(coins))) {
        Pins.ids = emptySet()
        val viewModel = HomeViewModel(repository, Pins, Silent, flowOf(true))
        compose.setContent { CryptotrackerTheme(ThemeMode.LIGHT, dynamicColor = false) { HomeScreen(viewModel = viewModel) } }
    }

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    @Test
    fun aCoinOpensWithItsDetailsAndCloses() {
        show()
        compose.onNodeWithText(text(R.string.share_coin)).assertDoesNotExist()
        compose.onNodeWithText("Betacoin").performClick()
        compose.onNodeWithText(text(R.string.share_coin)).assertIsDisplayed()
        compose.onNodeWithText("Betacoin").performClick()
        compose.onNodeWithText(text(R.string.share_coin)).assertDoesNotExist()
    }

    @Test
    fun theBellPinsAndUnpins() {
        show()
        val bell = compose.onNodeWithContentDescription(text(R.string.coin_pin_notification, "Alphacoin"))
        bell.assertIsOff().performClick()
        bell.assertIsOn()
        assertEquals(setOf(coins[0].id), Pins.ids)
        bell.performClick()
        bell.assertIsOff()
    }

    @Test
    fun theSearchLeavesOnlyWhatMatches() {
        show()
        compose.onNodeWithContentDescription(text(R.string.home_search)).performTextInput("gam")
        compose.onNodeWithText("Gammacoin").assertIsDisplayed()
        compose.onNodeWithText("Alphacoin").assertDoesNotExist()
    }

    @Test
    fun afterAFailureTryingAgainBringsTheList() {
        val repository = Repository(Result.failure(IOException()))
        show(repository)
        repository.answer = Result.success(coins)
        compose.onNodeWithText(text(R.string.home_try_again)).performClick()
        compose.onNodeWithText("Alphacoin").assertIsDisplayed()
    }
}
