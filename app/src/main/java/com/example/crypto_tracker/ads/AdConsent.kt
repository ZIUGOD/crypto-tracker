package com.example.crypto_tracker.ads

import android.app.Activity
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.crypto_tracker.BuildConfig
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Asks for consent to ads where the law requires it (Europe, the United Kingdom, Switzerland), with Google's own form.
 * The texts and the countries come from the message published in AdMob > Privacy & messaging; without a message
 * there, nobody is asked. No ad is requested, and the ads SDK is not even started, before [canShowAds] is true.
 *
 * Belongs to one [activity], which the form is shown over. Its state is read by the screens.
 */
class AdConsent(private val activity: Activity) {

    private val information = UserMessagingPlatform.getConsentInformation(activity)
    private var gathering = false

    var canShowAds by mutableStateOf(false)
        private set

    /** The user's region gives them the right to change the answer later, so Settings has to offer it. */
    var canChangeChoice by mutableStateOf(false)
        private set

    /** Checks what applies to this user and shows the form if it is still unanswered. Needed on every start. */
    fun gather() {
        if (gathering) return
        gathering = true
        information.requestConsentInfoUpdate(
            activity,
            parameters(),
            { if (isActivityAlive) showFormIfRequired() },
            { error ->
                Log.w(TAG, "Consent update failed: ${error.message}")
                refresh()
            }
        )
        refresh() // The answer of an earlier start is valid while the update runs.
    }

    /** Opens Google's form again, from Settings. */
    fun changeChoice() {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) {
                Log.w(TAG, "Privacy options failed: ${error.message}")
                if (isActivityAlive) Toast.makeText(activity, R.string.ad_choices_failed, Toast.LENGTH_LONG).show()
            }
            refresh()
        }
    }

    private fun showFormIfRequired() {
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
            if (error != null) Log.w(TAG, "Consent form failed: ${error.message}")
            refresh()
        }
    }

    private fun refresh() {
        if (!isActivityAlive) return
        canChangeChoice = information.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        val allowed = information.canRequestAds()
        if (allowed && !canShowAds) MobileAds.initialize(activity) {}
        canShowAds = allowed
    }

    private val isActivityAlive: Boolean get() = !activity.isFinishing && !activity.isDestroyed

    private fun parameters(): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder()
        if (BuildConfig.DEBUG && AppConfig.Ads.DEBUG_CONSENT_AS_IN_EUROPE) {
            builder.setConsentDebugSettings(
                ConsentDebugSettings.Builder(activity)
                    .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                    .build()
            )
        }
        return builder.build()
    }

    private companion object {
        const val TAG = "AdConsent"
    }
}
