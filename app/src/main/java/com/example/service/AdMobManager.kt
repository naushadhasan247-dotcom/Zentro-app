package com.example.service

import android.app.Activity
import android.app.Application
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AdMobState
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdDisplayListener
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Real ad waterfall: AdMob -> Start.io -> Unity Ads.
 * A reward is paid out ONLY when one of the networks reports that the video was actually completed.
 * If every network fails (no fill / no internet / id not configured) nothing is rewarded.
 *
 * All ids come from BuildConfig (GitHub secrets / .env). A network with an empty id is skipped.
 */
class AdMobManager(private val app: Application) {

    private val tag = "ZentroAds"

    val admobAppId: String = BuildConfig.ADMOB_APP_ID
    val rewardedUnitId: String = BuildConfig.ADMOB_REWARDED_UNIT_ID

    private val _adState = MutableStateFlow(AdMobState(rewardedCoins = 0, lastAdEventType = "Ads not started yet"))
    val adState: StateFlow<AdMobState> = _adState.asStateFlow()

    /** The ViewModel hooks this to its snackbar so the user sees why an ad did not play. */
    var onMessage: ((String) -> Unit)? = null

    private var activityRef: WeakReference<Activity>? = null
    private var initialized = false
    private var unityReady = false
    private var startIoReady = false

    fun attachActivity(activity: Activity?) {
        activityRef = activity?.let { WeakReference(it) }
    }

    private val activity: Activity? get() = activityRef?.get()

    /** Call once from MainActivity.onCreate. Safe to call again. */
    fun initialize(activity: Activity) {
        attachActivity(activity)
        if (initialized) return
        initialized = true

        try {
            MobileAds.initialize(app) { Log.d(tag, "AdMob initialised") }
        } catch (e: Throwable) {
            Log.e(tag, "AdMob init failed", e)
        }

        if (BuildConfig.STARTIO_APP_ID.isNotBlank()) {
            try {
                StartAppSDK.init(app, BuildConfig.STARTIO_APP_ID, false)
                StartAppSDK.setTestAdsEnabled(BuildConfig.ADS_TEST_MODE)
                startIoReady = true
            } catch (e: Throwable) {
                Log.e(tag, "Start.io init failed", e)
            }
        }

        if (BuildConfig.UNITY_GAME_ID.isNotBlank()) {
            try {
                UnityAds.initialize(app, BuildConfig.UNITY_GAME_ID, BuildConfig.ADS_TEST_MODE, object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        unityReady = true
                        Log.d(tag, "Unity Ads initialised")
                    }

                    override fun onInitializationFailed(error: UnityAds.UnityAdsInitializationError?, message: String?) {
                        Log.e(tag, "Unity Ads init failed: $error $message")
                    }
                })
            } catch (e: Throwable) {
                Log.e(tag, "Unity init failed", e)
            }
        }
    }

    // ------------------------------------------------------------------ rewarded

    fun showRewardedVideoAd(onRewardEarned: (Int) -> Unit) {
        val act = activity
        if (act == null) {
            say("Ad could not start (screen not ready). Try again.")
            return
        }
        val reward = 50
        val steps = listOf<(Activity, () -> Unit, (String) -> Unit) -> Unit>(
            { a, ok, fail -> rewardedAdMob(a, ok, fail) },
            { a, ok, fail -> rewardedStartIo(a, ok, fail) },
            { a, ok, fail -> rewardedUnity(a, ok, fail) }
        )
        val names = listOf("AdMob", "Start.io", "Unity Ads")

        fun run(index: Int) {
            if (index >= steps.size) {
                say("No ad available right now. Please try again in a moment.")
                return
            }
            steps[index](
                act,
                {
                    _adState.value = _adState.value.let {
                        it.copy(
                            rewardedCoins = it.rewardedCoins + reward,
                            lastAdEventType = "${names[index]} rewarded video completed: +$reward Render Coins"
                        )
                    }
                    onRewardEarned(reward)
                },
                { reason ->
                    Log.w(tag, "${names[index]} rewarded failed: $reason")
                    run(index + 1)
                }
            )
        }
        run(0)
    }

    private fun rewardedAdMob(a: Activity, ok: () -> Unit, fail: (String) -> Unit) {
        if (BuildConfig.ADMOB_REWARDED_UNIT_ID.isBlank()) { fail("no id"); return }
        RewardedAd.load(a, BuildConfig.ADMOB_REWARDED_UNIT_ID, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                var earned = false
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        if (earned) ok() else say("Watch the full video to get the reward.")
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        fail(error.message)
                    }
                }
                ad.show(a) { earned = true }
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                fail(error.message)
            }
        })
    }

    private fun rewardedStartIo(a: Activity, ok: () -> Unit, fail: (String) -> Unit) {
        if (!startIoReady) { fail("not configured"); return }
        val ad = StartAppAd(a)
        var completed = false
        ad.setVideoListener { completed = true }
        ad.loadAd(StartAppAd.AdMode.REWARDED_VIDEO, object : AdEventListener {
            override fun onReceiveAd(p0: Ad) {
                ad.showAd(object : AdDisplayListener {
                    override fun adHidden(p0: Ad?) {
                        if (completed) ok() else say("Watch the full video to get the reward.")
                    }

                    override fun adDisplayed(p0: Ad?) {}
                    override fun adClicked(p0: Ad?) {}
                    override fun adNotDisplayed(p0: Ad?) { fail("not displayed") }
                })
            }

            override fun onFailedToReceiveAd(p0: Ad?) {
                fail("no fill")
            }
        })
    }

    private fun rewardedUnity(a: Activity, ok: () -> Unit, fail: (String) -> Unit) {
        if (!unityReady) { fail("not configured"); return }
        val placement = BuildConfig.UNITY_REWARDED_PLACEMENT
        UnityAds.load(placement, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String?) {
                UnityAds.show(a, placement, UnityAdsShowOptions(), object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(placementId: String?, error: UnityAds.UnityAdsShowError?, message: String?) {
                        fail("$error $message")
                    }

                    override fun onUnityAdsShowStart(placementId: String?) {}
                    override fun onUnityAdsShowClick(placementId: String?) {}
                    override fun onUnityAdsShowComplete(placementId: String?, state: UnityAds.UnityAdsShowCompletionState?) {
                        if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) ok()
                        else say("Watch the full video to get the reward.")
                    }
                })
            }

            override fun onUnityAdsFailedToLoad(placementId: String?, error: UnityAds.UnityAdsLoadError?, message: String?) {
                fail("$error $message")
            }
        })
    }

    // -------------------------------------------------------------- interstitial

    /** Shows an interstitial from the first network that has one; [onDismiss] always runs afterwards. */
    fun showInterstitialAd(onDismiss: () -> Unit) {
        val act = activity
        if (act == null) { onDismiss(); return }

        fun viaUnity() {
            if (!unityReady) { onDismiss(); return }
            val placement = BuildConfig.UNITY_INTERSTITIAL_PLACEMENT
            UnityAds.load(placement, object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(placementId: String?) {
                    UnityAds.show(act, placement, UnityAdsShowOptions(), object : IUnityAdsShowListener {
                        override fun onUnityAdsShowFailure(placementId: String?, error: UnityAds.UnityAdsShowError?, message: String?) = onDismiss()
                        override fun onUnityAdsShowStart(placementId: String?) {}
                        override fun onUnityAdsShowClick(placementId: String?) {}
                        override fun onUnityAdsShowComplete(placementId: String?, state: UnityAds.UnityAdsShowCompletionState?) = onDismiss()
                    })
                }

                override fun onUnityAdsFailedToLoad(placementId: String?, error: UnityAds.UnityAdsLoadError?, message: String?) = onDismiss()
            })
        }

        fun viaStartIo() {
            if (!startIoReady) { viaUnity(); return }
            val ad = StartAppAd(act)
            ad.loadAd(StartAppAd.AdMode.AUTOMATIC, object : AdEventListener {
                override fun onReceiveAd(p0: Ad) {
                    ad.showAd(object : AdDisplayListener {
                        override fun adHidden(p0: Ad?) = onDismiss()
                        override fun adDisplayed(p0: Ad?) {}
                        override fun adClicked(p0: Ad?) {}
                        override fun adNotDisplayed(p0: Ad?) = onDismiss()
                    })
                }

                override fun onFailedToReceiveAd(p0: Ad?) = viaUnity()
            })
        }

        if (BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID.isBlank()) { viaStartIo(); return }
        InterstitialAd.load(act, BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() = onDismiss()
                    override fun onAdFailedToShowFullScreenContent(error: AdError) = onDismiss()
                }
                ad.show(act)
            }

            override fun onAdFailedToLoad(error: LoadAdError) = viaStartIo()
        })
    }

    fun dismissBanner() {
        _adState.value = _adState.value.copy(isBannerAdVisible = false)
    }

    fun restoreBanner() {
        _adState.value = _adState.value.copy(isBannerAdVisible = true)
    }

    private fun say(message: String) {
        _adState.value = _adState.value.copy(lastAdEventType = message)
        onMessage?.invoke(message)
    }
}
