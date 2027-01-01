package com.example.crypto_tracker.ui

import android.content.Context
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.preferences.SimpleModePreferences
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.ui.onboarding.WelcomeScreen
import com.example.crypto_tracker.ui.simple.SimpleModeState
import com.example.crypto_tracker.ui.theme.CryptotrackerTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The question of the first start, saved in a file of its own: the choices of the device are never touched. */
@RunWith(AndroidJUnit4::class)
class WelcomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = SimpleModePreferences(context.getSharedPreferences(FILE, Context.MODE_PRIVATE))

    @After
    fun forget() {
        context.deleteSharedPreferences(FILE)
    }

    private val state = SimpleModeState(prefs)

    private fun show(firstTime: Boolean) = compose.setContent {
        CryptotrackerTheme(ThemeMode.LIGHT, dynamicColor = false) {
            CompositionLocalProvider(LocalOverscrollFactory provides null) {
                WelcomeScreen(firstTime, state, onTour = {}, onDone = {})
            }
        }
    }

    private fun node(id: Int) = compose.onNodeWithText(context.getString(id))

    @Test
    fun theFirstStartAsksWhichCoins_andEveryCoinIsTheAnswerUntilAnother() {
        show(firstTime = true)
        node(R.string.welcome_coins_all).assertIsSelected()
        assertEquals(false, prefs.onlyBitcoin)

        node(R.string.welcome_coins_bitcoin).performClick().assertIsSelected()
        assertEquals(true, prefs.onlyBitcoin)
        assertEquals("the market numbers stay", false, prefs.isOn)
        node(R.string.welcome_notifications_text_bitcoin).performScrollTo().assertIsDisplayed()

        node(R.string.welcome_coins_all).performScrollTo().performClick().assertIsSelected()
        assertEquals(false, prefs.onlyBitcoin)
    }

    @Test
    fun openedAgain_itAsksNothing() {
        show(firstTime = false)
        node(R.string.welcome_coins_title).assertDoesNotExist()
    }

    private companion object {
        const val FILE = "welcome_screen_test"
    }
}
