package com.erraticgalaxy.supermikubros.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.Toast
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Safe, main-thread Google AdMob controller for Super Miku Girls.
 *
 * Uses Google's official test Ad Unit IDs out of the box so ads work safely during
 * pre-alpha testing without risking invalid-traffic penalties. Replace the constants
 * below with your live AdMob Ad Unit IDs before publishing to Google Play.
 */
object AdManager {

    // Official Google AdMob TEST Ad Unit IDs (safe for testing on phones & tablets)
    const val BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    const val REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

    const val SHOP_REWARD_DP = 75
    const val REVIVE_LIVES = 3
    const val INTERSTITIAL_EVERY_N_CLEARS = 2

    private val mainHandler = Handler(Looper.getMainLooper())
    private val initialized = AtomicBoolean(false)

    @Volatile private var sdkReady = false
    @Volatile private var rewardedAd: RewardedAd? = null
    @Volatile private var interstitialAd: InterstitialAd? = null
    @Volatile private var loadingRewarded = false
    @Volatile private var loadingInterstitial = false
    @Volatile private var stagesClearedSinceAd = 0

    @Volatile var bannerStatus: String = "WAITING"
        private set
    @Volatile var rewardedStatus: String = "WAITING"
        private set
    @Volatile var interstitialStatus: String = "WAITING"
        private set
    @Volatile var lastError: String? = null
        private set

    val isRewardedReady: Boolean
        get() = rewardedAd != null

    val isInterstitialReady: Boolean
        get() = interstitialAd != null

    fun statusSummary(): String {
        val base = "Mode: Google Test Ads\nBanner: $bannerStatus  •  Rewarded: $rewardedStatus  •  Interstitial: $interstitialStatus"
        val err = lastError
        return if (err != null) "$base\nLast error: $err" else base
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun initialize(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        runOnMain {
            try {
                MobileAds.initialize(appCtx) {
                    sdkReady = true
                    runOnMain {
                        preloadRewarded(appCtx)
                        preloadInterstitial(appCtx)
                    }
                }
            } catch (t: Throwable) {
                lastError = "Init: ${t.javaClass.simpleName}: ${t.message ?: "unavailable"}"
            }
        }
    }

    /**
     * Creates a centered Google AdMob Test Banner (320x50) ready to mount in menu/shop screens.
     * Returns null safely if ads were removed via IAP or Play Services WebView is unavailable.
     */
    fun createBannerAdView(context: Context): AdView? {
        if (com.erraticgalaxy.supermikubros.data.ShopManager(context).adsRemoved) {
            bannerStatus = "AD-FREE"
            return null
        }
        return try {
            initialize(context)
            val adView = AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = BANNER_AD_UNIT_ID
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        bannerStatus = "LOADED"
                        lastError = null
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        bannerStatus = "ERR ${error.code}"
                        lastError = "Banner (${error.code}): ${error.message}"
                    }
                }
            }
            bannerStatus = "LOADING"
            adView.loadAd(AdRequest.Builder().build())
            adView
        } catch (t: Throwable) {
            bannerStatus = "UNAVAILABLE"
            null
        }
    }

    fun preloadRewarded(context: Context, onLoaded: ((RewardedAd) -> Unit)? = null, onFailed: ((String) -> Unit)? = null) {
        initialize(context)
        runOnMain {
            val existing = rewardedAd
            if (existing != null) {
                onLoaded?.invoke(existing)
                return@runOnMain
            }
            if (loadingRewarded && onLoaded == null) return@runOnMain
            loadingRewarded = true
            rewardedStatus = "LOADING"
            val loadCtx = if (context is Activity) context else context.applicationContext
            try {
                RewardedAd.load(
                    loadCtx,
                    REWARDED_AD_UNIT_ID,
                    AdRequest.Builder().build(),
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            loadingRewarded = false
                            rewardedAd = ad
                            rewardedStatus = "READY"
                            lastError = null
                            onLoaded?.invoke(ad)
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            loadingRewarded = false
                            rewardedAd = null
                            rewardedStatus = "ERR ${error.code}"
                            val msg = "Rewarded (${error.code}): ${error.message}"
                            lastError = msg
                            onFailed?.invoke(msg)
                        }
                    }
                )
            } catch (t: Throwable) {
                loadingRewarded = false
                rewardedStatus = "ERR"
                val msg = "${t.javaClass.simpleName}: ${t.message ?: "failed"}"
                lastError = msg
                onFailed?.invoke(msg)
            }
        }
    }

    fun preloadInterstitial(context: Context, onLoaded: ((InterstitialAd) -> Unit)? = null, onFailed: ((String) -> Unit)? = null) {
        initialize(context)
        runOnMain {
            val existing = interstitialAd
            if (existing != null) {
                onLoaded?.invoke(existing)
                return@runOnMain
            }
            if (loadingInterstitial && onLoaded == null) return@runOnMain
            loadingInterstitial = true
            interstitialStatus = "LOADING"
            val loadCtx = if (context is Activity) context else context.applicationContext
            try {
                InterstitialAd.load(
                    loadCtx,
                    INTERSTITIAL_AD_UNIT_ID,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            loadingInterstitial = false
                            interstitialAd = ad
                            interstitialStatus = "READY"
                            lastError = null
                            onLoaded?.invoke(ad)
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            loadingInterstitial = false
                            interstitialAd = null
                            interstitialStatus = "ERR ${error.code}"
                            val msg = "Interstitial (${error.code}): ${error.message}"
                            lastError = msg
                            onFailed?.invoke(msg)
                        }
                    }
                )
            } catch (t: Throwable) {
                loadingInterstitial = false
                interstitialStatus = "ERR"
                val msg = "${t.javaClass.simpleName}: ${t.message ?: "failed"}"
                lastError = msg
                onFailed?.invoke(msg)
            }
        }
    }

    /**
     * Shows a Rewarded Video Ad (loading immediately on demand if not yet preloaded) and
     * invokes [onRewardEarned] only when the user completes the reward condition.
     */
    fun showRewarded(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onUnavailable: (() -> Unit)? = null
    ) {
        runOnMain {
            val ad = rewardedAd
            if (ad != null) {
                presentRewarded(activity, ad, onRewardEarned)
                return@runOnMain
            }

            Toast.makeText(activity, "Loading test reward ad...", Toast.LENGTH_SHORT).show()
            preloadRewarded(
                context = activity,
                onLoaded = { loaded ->
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        presentRewarded(activity, loaded, onRewardEarned)
                    }
                },
                onFailed = { errMsg ->
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        if (onUnavailable != null) {
                            onUnavailable()
                        } else {
                            Toast.makeText(
                                activity,
                                "Ad unavailable ($errMsg). Check internet / disable ad-blocker.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
        }
    }

    private fun presentRewarded(activity: Activity, ad: RewardedAd, onRewardEarned: () -> Unit) {
        rewardedAd = null
        rewardedStatus = "SHOWING"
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
                lastError = "Show rewarded (${adError.code}): ${adError.message}"
                preloadRewarded(activity)
                Toast.makeText(activity, "Ad failed to show: ${adError.message}", Toast.LENGTH_SHORT).show()
            }
        }
        try {
            ad.show(activity) {
                earned = true
            }
        } catch (t: Throwable) {
            ChiptuneEngine.setPaused(false)
            lastError = "Show rewarded: ${t.message}"
            preloadRewarded(activity)
        }
    }

    /**
     * Immediately loads (if needed) and shows a test Interstitial Ad — handy for Settings test button.
     */
    fun showInterstitialNow(activity: Activity, onComplete: (() -> Unit)? = null) {
        runOnMain {
            val ad = interstitialAd
            if (ad != null) {
                presentInterstitial(activity, ad) { onComplete?.invoke() }
                return@runOnMain
            }
            Toast.makeText(activity, "Loading test interstitial ad...", Toast.LENGTH_SHORT).show()
            preloadInterstitial(
                context = activity,
                onLoaded = { loaded ->
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        presentInterstitial(activity, loaded) { onComplete?.invoke() }
                    }
                },
                onFailed = { errMsg ->
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        Toast.makeText(
                            activity,
                            "Interstitial unavailable ($errMsg). Check internet / disable ad-blocker.",
                            Toast.LENGTH_LONG
                        ).show()
                        onComplete?.invoke()
                    }
                }
            )
        }
    }

    /**
     * Records a stage clear and shows an Interstitial Ad every [INTERSTITIAL_EVERY_N_CLEARS]
     * clears, then runs [onComplete] so navigation continues smoothly whether an ad shows or not.
     */
    fun maybeShowInterstitialAfterStageClear(activity: Activity, onComplete: () -> Unit) {
        if (com.erraticgalaxy.supermikubros.data.ShopManager(activity).adsRemoved) {
            interstitialStatus = "AD-FREE"
            onComplete()
            return
        }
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
        runOnMain {
            presentInterstitial(activity, ad, onComplete)
        }
    }

    private fun presentInterstitial(activity: Activity, ad: InterstitialAd, onComplete: () -> Unit) {
        interstitialAd = null
        interstitialStatus = "SHOWING"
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
                lastError = "Show interstitial (${adError.code}): ${adError.message}"
                preloadInterstitial(activity)
                if (!activity.isFinishing && !activity.isDestroyed) onComplete()
            }
        }
        try {
            ad.show(activity)
        } catch (t: Throwable) {
            ChiptuneEngine.setPaused(false)
            lastError = "Show interstitial: ${t.message}"
            preloadInterstitial(activity)
            onComplete()
        }
    }
}
