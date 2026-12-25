package com.erraticgalaxy.supermikubros.ads

import android.app.Activity
import android.content.Context
import android.widget.Toast
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Safe, non-blocking Google AdMob controller for Super Miku Girls.
 *
 * Uses Google's official test Ad Unit IDs out of the box so ads work safely during
 * pre-alpha testing without risking invalid-traffic penalties. Replace the constants
 * below with your live AdMob Ad Unit IDs before publishing to Google Play.
 */
object AdManager {

    // Official Google AdMob TEST Ad Unit IDs (safe for testing on phones & tablets)
    const val REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

    const val SHOP_REWARD_DP = 150
    const val REVIVE_LIVES = 3
    const val INTERSTITIAL_EVERY_N_CLEARS = 2

    private val initialized = AtomicBoolean(false)
    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var loadingRewarded = false
    private var loadingInterstitial = false
    private var stagesClearedSinceAd = 0

    val isRewardedReady: Boolean
        get() = rewardedAd != null

    val isInterstitialReady: Boolean
        get() = interstitialAd != null

    fun initialize(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        try {
            MobileAds.initialize(appCtx) {
                preloadRewarded(appCtx)
                preloadInterstitial(appCtx)
            }
        } catch (_: Throwable) {
            // Safe fallback in unit tests or devices without Google Play Services
        }
    }

    fun preloadRewarded(context: Context) {
        if (rewardedAd != null || loadingRewarded) return
        loadingRewarded = true
        val appCtx = context.applicationContext
        try {
            RewardedAd.load(
                appCtx,
                REWARDED_AD_UNIT_ID,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        loadingRewarded = false
                        rewardedAd = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        loadingRewarded = false
                        rewardedAd = null
                    }
                }
            )
        } catch (_: Throwable) {
            loadingRewarded = false
        }
    }

    fun preloadInterstitial(context: Context) {
        if (interstitialAd != null || loadingInterstitial) return
        loadingInterstitial = true
        val appCtx = context.applicationContext
        try {
            InterstitialAd.load(
                appCtx,
                INTERSTITIAL_AD_UNIT_ID,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        loadingInterstitial = false
                        interstitialAd = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        loadingInterstitial = false
                        interstitialAd = null
                    }
                }
            )
        } catch (_: Throwable) {
            loadingInterstitial = false
        }
    }

    /**
     * Shows a preloaded Rewarded Video Ad and invokes [onRewardEarned] only when the user
     * completes the reward condition. Always silences chiptune audio while the ad plays.
     */
    fun showRewarded(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onUnavailable: (() -> Unit)? = null
    ) {
        val ad = rewardedAd
        if (ad == null) {
            preloadRewarded(activity)
            if (onUnavailable != null) {
                onUnavailable()
            } else {
                Toast.makeText(activity, "Loading reward ad — tap again in a few seconds!", Toast.LENGTH_SHORT).show()
            }
            return
        }

        rewardedAd = null
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                ChiptuneEngine.setPaused(true)
            }

            override fun onAdDismissedFullScreenContent() {
                ChiptuneEngine.setPaused(false)
                preloadRewarded(activity)
                if (earned && !activity.isFinishing && !activity.isDestroyed) {
                    onRewardEarned()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                ChiptuneEngine.setPaused(false)
                preloadRewarded(activity)
                Toast.makeText(activity, "Ad could not play right now — try again shortly.", Toast.LENGTH_SHORT).show()
            }
        }
        try {
            ad.show(activity) {
                earned = true
            }
        } catch (_: Throwable) {
            ChiptuneEngine.setPaused(false)
            preloadRewarded(activity)
        }
    }

    /**
     * Records a stage clear and shows an Interstitial Ad every [INTERSTITIAL_EVERY_N_CLEARS]
     * clears, then runs [onComplete] so navigation continues smoothly whether an ad shows or not.
     */
    fun maybeShowInterstitialAfterStageClear(activity: Activity, onComplete: () -> Unit) {
        stagesClearedSinceAd++
        if (stagesClearedSinceAd < INTERSTITIAL_EVERY_N_CLEARS) {
            preloadInterstitial(activity)
            onComplete()
            return
        }
        val ad = interstitialAd
        if (ad == null) {
            preloadInterstitial(activity)
            onComplete()
            return
        }
        stagesClearedSinceAd = 0
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                ChiptuneEngine.setPaused(true)
            }

            override fun onAdDismissedFullScreenContent() {
                ChiptuneEngine.setPaused(false)
                preloadInterstitial(activity)
                if (!activity.isFinishing && !activity.isDestroyed) onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                ChiptuneEngine.setPaused(false)
                preloadInterstitial(activity)
                if (!activity.isFinishing && !activity.isDestroyed) onComplete()
            }
        }
        try {
            ad.show(activity)
        } catch (_: Throwable) {
            ChiptuneEngine.setPaused(false)
            onComplete()
        }
    }
}
