package com.example.crypto_tracker.ads

import android.app.Activity
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.crypto_tracker.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * One video in exchange for [AdFreePass]. AdMob's rules: the user asks for each video, knowing the reward before it
 * starts, and gets it only by watching to the end. The video is requested only then, never in advance.
 *
 * Belongs to one [activity], which the video is shown over. Its state is read by the screens.
 */
class AdFreeOffer(private val activity: Activity, private val pass: AdFreePass = AdFreePass(activity)) {
    enum class State { IDLE, LOADING, FAILED }

    var state by mutableStateOf(State.IDLE)
        private set

    /** Time left without ads, as of the last [refresh]. */
    var remainingMs by mutableLongStateOf(pass.remainingMs())
        private set

    val isAdFree: Boolean get() = remainingMs > 0

    /** Without a unit of its own in AdMob there is nothing to offer. */
    val isAvailable: Boolean = BuildConfig.ADMOB_REWARDED_UNIT.isNotBlank()

    private var isWanted = false

    fun refresh() {
        remainingMs = pass.remainingMs()
    }

    fun watch() {
        if (state == State.LOADING || !isAvailable) return
        state = State.LOADING
        isWanted = true
        RewardedAd.load(activity, BuildConfig.ADMOB_REWARDED_UNIT, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                state = State.IDLE
                // Gave up meanwhile: a video nobody is waiting for must not jump onto the screen.
                if (!isWanted || activity.isFinishing || activity.isDestroyed) return
                isWanted = false
                ad.show(activity) {
                    pass.start()
                    refresh()
                }
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.w("AdFreeOffer", "Video failed to load: ${error.message}")
                state = if (isWanted) State.FAILED else State.IDLE
            }
        })
    }

    fun cancel() {
        isWanted = false
        if (state == State.FAILED) state = State.IDLE
    }
}
