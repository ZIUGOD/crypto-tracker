package com.example.crypto_tracker.ui

import android.content.Context
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.crypto_tracker.AppDestinations
import com.example.crypto_tracker.CryptotrackerApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole app with what is saved on the device, without the welcome and without ads. */
@RunWith(AndroidJUnit4::class)
class TabsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyTabOpens() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.mainClock.autoAdvance = false // Snow and the like never rest, and the test would wait for them forever.
        compose.setContent { CryptotrackerApp() }
        for (tab in AppDestinations.entries.filter { it.part == null } + AppDestinations.HOME) {
            val button = compose.onNodeWithContentDescription(context.getString(tab.labelRes))
            button.performClick()
            compose.mainClock.advanceTimeBy(1_000)
            button.assertIsSelected()
        }
    }
}
