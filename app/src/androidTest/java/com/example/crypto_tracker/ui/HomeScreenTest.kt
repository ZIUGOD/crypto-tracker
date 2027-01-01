package com.example.crypto_tracker.ui

import android.content.Context
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.notification.PinnedCoinsStore
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.notification.PriceNotifier
import com.example.crypto_tracker.ui.home.HomeScreen
import com.example.crypto_tracker.ui.home.HomeViewModel
import com.example.crypto_tracker.ui.theme.CryptotrackerTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import kotlin.math.abs
import kotlin.random.Random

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

    private fun show(repository: Repository = Repository(Result.success(coins)), modifier: Modifier = Modifier) {
        Pins.ids = emptySet()
        val viewModel = HomeViewModel(repository, Pins, Silent, flowOf(true))
        compose.setContent { CryptotrackerTheme(ThemeMode.LIGHT, dynamicColor = false) {
            // A list still stretched at its end swallows the next tap, and the test does not wait for it to settle.
            CompositionLocalProvider(LocalOverscrollFactory provides null) { Box(modifier) { HomeScreen(viewModel = viewModel) } }
        } }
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
    fun closingACoinFromItsEndBringsTheSearchBack() {
        // Too low for the open card, but with room to spare for the closed one.
        show(Repository(Result.success(coins.take(1))), Modifier.height(400.dp))
        compose.onNodeWithText("Alphacoin").performClick()
        compose.waitForIdle()
        compose.onRoot().performTouchInput { swipeUp() }
        compose.onNodeWithContentDescription(text(R.string.home_search)).assertIsNotDisplayed()
        compose.onNodeWithContentDescription(text(R.string.coin_collapse_details)).performClick()
        compose.onNodeWithContentDescription(text(R.string.home_search)).assertIsDisplayed()
    }

    @Test
    fun theTopIsWithinReachWithOneCoin() = wander(coins.take(1))

    @Test
    fun theTopIsWithinReachWithAFewCoins() = wander(coins)

    @Test
    fun theTopIsWithinReachWithManyCoins() =
        wander(coins + List(12) { CryptoCoin("test-$it", it + 4, "T$it", "Testcoin $it", 50.0 - it, 1.0) })

    /**
     * Opens, closes, scrolls and filters at random, but the same way on every run. Whatever was done, scrolling back must
     * bring the search to where it was, with the first coin under it: nobody may be left before an empty space.
     */
    private fun wander(shown: List<CryptoCoin>) {
        show(Repository(Result.success(shown)), Modifier.height(400.dp))
        val search = compose.onNodeWithContentDescription(text(R.string.home_search))
        val bell = compose.onNodeWithContentDescription(text(R.string.coin_pin_notification, "Alphacoin"))
        bell.performClick() // The filter of the bells is only there with one of them on.
        val top = search.getUnclippedBoundsInRoot().top
        val screen = compose.onRoot()
        val random = Random(shown.size)
        val first = compose.onNodeWithText("Alphacoin")
        fun isBack() = first.isDisplayed() && search.isDisplayed() && abs((search.getUnclippedBoundsInRoot().top - top).value) < 1f
        fun tap(node: SemanticsNodeInteraction) = if (node.isDisplayed()) node.performClick().let { true } else false

        repeat(18) { round ->
            val done = List(random.nextInt(2, 6)) {
                when (random.nextInt(5)) {
                    0 -> shown.random(random).name.let { "coin $it: ${tap(compose.onNodeWithText(it))}" }
                    1 -> "arrow: ${tap(compose.onNodeWithContentDescription(text(R.string.coin_collapse_details)))}"
                    2 -> "filter: ${tap(compose.onNodeWithContentDescription(text(R.string.home_only_pinned)))}"
                    3 -> "down".also { screen.performTouchInput { swipeUp(startY = height * 0.9f, endY = height * 0.5f) } }
                    else -> "far down".also { screen.performTouchInput { swipeUp() } }
                }
            }
            var swipes = 0
            while (swipes++ < 12 && !isBack()) screen.performTouchInput { swipeDown() }
            val message = "Round $round, after $done"
            assertEquals(message, top.value, search.getUnclippedBoundsInRoot().top.value, 1f)
            assertTrue(message, first.isDisplayed())
        }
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
