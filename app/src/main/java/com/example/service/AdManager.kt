package com.example.service

import android.app.Activity
import android.app.Application
import android.content.SharedPreferences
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
import java.util.concurrent.atomic.AtomicBoolean

class AdManager(private val app: Application) {
    private val tag = "ZentroAds"
    private val preferences: SharedPreferences =
        app.getSharedPreferences("ad_placement_policy", Application.MODE_PRIVATE)
    private val adInFlight = AtomicBoolean(false)
    private val sessionLock = Any()

    private val _adState = MutableStateFlow(AdMobState(lastAdEventType = "Ads not started"))
    val adState: StateFlow<AdMobState> = _adState.asStateFlow()
    var onMessage: ((String) -> Unit)? = null

    private var activityRef: WeakReference<Activity>? = null
    private var initialized = false
    private var unityReady = false
    private var startIoReady = false
    private var sessionActive = false

    fun attachActivity(activity: Activity?) {
        activityRef = activity?.let { WeakReference(it) }
    }

    private val activity: Activity? get() = activityRef?.get()

    fun initialize(activity: Activity) {
        attachActivity(activity)
        if (initialized) return
        initialized = true

        if (BuildConfig.ADMOB_APP_ID.isNotBlank()) {
            try {
                MobileAds.initialize(app) { Log.d(tag, "AdMob initialized") }
            } catch (e: Exception) {
                Log.e(tag, "AdMob initialization failed")
            }
        }

        if (BuildConfig.STARTIO_APP_ID.isNotBlank()) {
            try {
                StartAppSDK.init(app, BuildConfig.STARTIO_APP_ID, false)
                StartAppAd.disableSplash()
                StartAppSDK.setTestAdsEnabled(BuildConfig.ADS_TEST_MODE)
                startIoReady = true
            } catch (e: Exception) {
                Log.e(tag, "Start.io initialization failed")
            }
        }

        if (BuildConfig.UNITY_GAME_ID.isNotBlank()) {
            try {
                UnityAds.initialize(
                    app,
                    BuildConfig.UNITY_GAME_ID,
                    BuildConfig.ADS_TEST_MODE,
                    object : IUnityAdsInitializationListener {
                        override fun onInitializationComplete() {
                            unityReady = true
                        }

                        override fun onInitializationFailed(
                            error: UnityAds.UnityAdsInitializationError?,
                            message: String?
                        ) {
                            Log.e(tag, "Unity Ads initialization failed: $error")
                        }
                    }
                )
            } catch (e: Exception) {
                Log.e(tag, "Unity Ads initialization failed")
            }
        }
    }

    fun onAppSessionStarted() {
        synchronized(sessionLock) {
            if (sessionActive) return
            val now = System.currentTimeMillis()
            val lastSessionEnd = preferences.getLong(KEY_LAST_SESSION_END, 0L)
            if (lastSessionEnd == 0L || now - lastSessionEnd >= SESSION_RESET_AFTER_MS) {
                preferences.edit().putInt(KEY_INTERSTITIALS_THIS_SESSION, 0).apply()
            }
            sessionActive = true
        }
    }

    fun onAppSessionEnded() {
        synchronized(sessionLock) {
            if (!sessionActive) return
            sessionActive = false
            preferences.edit()
                .putBoolean(KEY_FIRST_LAUNCH_COMPLETE, true)
                .putLong(KEY_LAST_SESSION_END, System.currentTimeMillis())
                .apply()
        }
    }

    fun onReelAdvanced(currentScreen: String, callActive: Boolean) {
        if (currentScreen != "reels") return
        val advanced = preferences.getInt(KEY_REELS_SINCE_AD, 0) + 1
        if (!AdPlacementPolicy.shouldAttemptReelInterstitial(advanced)) {
            preferences.edit().putInt(KEY_REELS_SINCE_AD, advanced).apply()
            return
        }
        preferences.edit().putInt(KEY_REELS_SINCE_AD, 0).apply()
        showInterstitial(AdRequestContext(AdScreen.REELS, AdFormat.INTERSTITIAL, callActive))
    }

    fun showBlueTickProgressAd(userId: String, callActive: Boolean, onProgressUpdated: (Int) -> Unit) {
        val context = AdRequestContext(AdScreen.PROFILE, AdFormat.REWARDED, callActive)
        showRewarded(context) {
            val key = "$KEY_BLUE_TICK_PROGRESS_PREFIX$userId"
            val progress = preferences.getInt(key, 0) + 1
            preferences.edit().putInt(key, progress).apply()
            _adState.value = _adState.value.copy(lastAdEventType = "Completed rewarded video: blue tick progress +1")
            onProgressUpdated(progress)
        }
    }

    fun blueTickAdProgress(userId: String): Int =
        preferences.getInt("$KEY_BLUE_TICK_PROGRESS_PREFIX$userId", 0)

    private fun showRewarded(context: AdRequestContext, onReward: () -> Unit) {
        val act = activity ?: run {
            say("Ad could not start because the screen is not ready.")
            return
        }
        if (!canShow(context)) {
            say("Ads are unavailable for this screen or frequency limit.")
            return
        }
        if (!adInFlight.compareAndSet(false, true)) return

        val providers = listOf<(Activity, () -> Unit, (String) -> Unit) -> Unit>(
            { a, reward, fail -> rewardedAdMob(a, reward, fail) },
            { a, reward, fail -> rewardedStartIo(a, reward, fail) },
            { a, reward, fail -> rewardedUnity(a, reward, fail) }
        )
        runWaterfall(act, providers, 0, onReward)
    }

    private fun showInterstitial(context: AdRequestContext) {
        val act = activity ?: return
        if (!canShow(context) || !adInFlight.compareAndSet(false, true)) return

        val providers = listOf<(Activity, () -> Unit, (String) -> Unit) -> Unit>(
            { a, shown, fail -> interstitialAdMob(a, shown, fail) },
            { a, shown, fail -> interstitialStartIo(a, shown, fail) },
            { a, shown, fail -> interstitialUnity(a, shown, fail) }
        )
        runWaterfall(act, providers, 0, onCompleted = {})
    }

    private fun canShow(context: AdRequestContext): Boolean {
        val now = System.currentTimeMillis()
        return AdPlacementPolicy.canShow(
            context = context,
            firstLaunchComplete = preferences.getBoolean(KEY_FIRST_LAUNCH_COMPLETE, false),
            sessionActive = synchronized(sessionLock) { sessionActive },
            nowMs = now,
            lastAdShownAtMs = preferences.getLong(KEY_LAST_AD_SHOWN, 0L),
            interstitialsThisSession = preferences.getInt(KEY_INTERSTITIALS_THIS_SESSION, 0)
        )
    }

    private fun recordDisplayed(format: AdFormat) {
        preferences.edit().apply {
            putLong(KEY_LAST_AD_SHOWN, System.currentTimeMillis())
            if (format == AdFormat.INTERSTITIAL) {
                putInt(
                    KEY_INTERSTITIALS_THIS_SESSION,
                    preferences.getInt(KEY_INTERSTITIALS_THIS_SESSION, 0) + 1
                )
            }
        }.apply()
        _adState.value = _adState.value.copy(
            lastAdEventType = if (format == AdFormat.INTERSTITIAL) "Interstitial displayed" else "Rewarded ad displayed"
        )
    }

    private fun runWaterfall(
        activity: Activity,
        providers: List<(Activity, () -> Unit, (String) -> Unit) -> Unit>,
        index: Int,
        onCompleted: () -> Unit
    ) {
        if (index >= providers.size || activity.isFinishing || activity.isDestroyed) {
            adInFlight.set(false)
            say("No ad is available right now.")
            return
        }
        val providerFailed = AtomicBoolean(false)
        val fail: (String) -> Unit = {
            if (providerFailed.compareAndSet(false, true)) {
                Log.w(tag, "Ad provider ${index + 1} could not show an ad")
                runWaterfall(activity, providers, index + 1, onCompleted)
            }
        }
        try {
            providers[index](
                activity,
                { onCompleted() },
                fail
            )
        } catch (_: Exception) {
            fail("provider error")
        }
    }

    private fun rewardedAdMob(a: Activity, onReward: () -> Unit, fail: (String) -> Unit) {
        if (BuildConfig.ADMOB_REWARDED_UNIT_ID.isBlank()) {
            fail("not configured")
            return
        }
        RewardedAd.load(a, BuildConfig.ADMOB_REWARDED_UNIT_ID, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                var displayed = false
                var earned = false
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdShowedFullScreenContent() {
                        displayed = true
                        recordDisplayed(AdFormat.REWARDED)
                    }

                    override fun onAdDismissedFullScreenContent() {
                        adInFlight.set(false)
                        if (earned) onReward() else say("Complete the video to record progress.")
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        if (displayed) adInFlight.set(false) else fail(error.message)
                    }
                }
                ad.show(a) { earned = true }
            }

            override fun onAdFailedToLoad(error: LoadAdError) = fail(error.message)
        })
    }

    private fun rewardedStartIo(a: Activity, onReward: () -> Unit, fail: (String) -> Unit) {
        if (!startIoReady) {
            fail("not configured")
            return
        }
        val ad = StartAppAd(a)
        var completed = false
        ad.setVideoListener { completed = true }
        ad.loadAd(StartAppAd.AdMode.REWARDED_VIDEO, object : AdEventListener {
            override fun onReceiveAd(received: Ad) {
                val accepted = ad.showAd(object : AdDisplayListener {
                    override fun adDisplayed(displayed: Ad?) = recordDisplayed(AdFormat.REWARDED)
                    override fun adClicked(clicked: Ad?) = Unit
                    override fun adHidden(hidden: Ad?) {
                        adInFlight.set(false)
                        if (completed) onReward() else say("Complete the video to record progress.")
                    }

                    override fun adNotDisplayed(notDisplayed: Ad?) = fail("not displayed")
                })
                if (!accepted) fail("not displayed")
            }

            override fun onFailedToReceiveAd(ad: Ad?) = fail("no fill")
        })
    }

    private fun rewardedUnity(a: Activity, onReward: () -> Unit, fail: (String) -> Unit) {
        val placement = BuildConfig.UNITY_REWARDED_PLACEMENT
        if (!unityReady || placement.isBlank()) {
            fail("not configured")
            return
        }
        UnityAds.load(placement, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String?) {
                UnityAds.show(a, placement, UnityAdsShowOptions(), object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        placementId: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?
                    ) = fail("$error $message")

                    override fun onUnityAdsShowStart(placementId: String?) = recordDisplayed(AdFormat.REWARDED)
                    override fun onUnityAdsShowClick(placementId: String?) = Unit

                    override fun onUnityAdsShowComplete(
                        placementId: String?,
                        state: UnityAds.UnityAdsShowCompletionState?
                    ) {
                        adInFlight.set(false)
                        if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) onReward()
                        else say("Complete the video to record progress.")
                    }
                })
            }

            override fun onUnityAdsFailedToLoad(
                placementId: String?,
                error: UnityAds.UnityAdsLoadError?,
                message: String?
            ) = fail("$error $message")
        })
    }

    private fun interstitialAdMob(a: Activity, shown: () -> Unit, fail: (String) -> Unit) {
        if (BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID.isBlank()) {
            fail("not configured")
            return
        }
        InterstitialAd.load(
            a,
            BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    var displayed = false
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdShowedFullScreenContent() {
                            displayed = true
                            recordDisplayed(AdFormat.INTERSTITIAL)
                        }

                        override fun onAdDismissedFullScreenContent() {
                            adInFlight.set(false)
                        }

                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                            if (displayed) adInFlight.set(false) else fail(error.message)
                        }
                    }
                    ad.show(a)
                    shown()
                }

                override fun onAdFailedToLoad(error: LoadAdError) = fail(error.message)
            }
        )
    }

    private fun interstitialStartIo(a: Activity, shown: () -> Unit, fail: (String) -> Unit) {
        if (!startIoReady) {
            fail("not configured")
            return
        }
        val ad = StartAppAd(a)
        ad.loadAd(StartAppAd.AdMode.FULLPAGE, object : AdEventListener {
            override fun onReceiveAd(received: Ad) {
                var displayed = false
                val accepted = ad.showAd(object : AdDisplayListener {
                    override fun adDisplayed(displayedAd: Ad?) {
                        displayed = true
                        recordDisplayed(AdFormat.INTERSTITIAL)
                        shown()
                    }

                    override fun adClicked(clicked: Ad?) = Unit
                    override fun adHidden(hidden: Ad?) = adInFlight.set(false)
                    override fun adNotDisplayed(notDisplayed: Ad?) {
                        if (displayed) adInFlight.set(false) else fail("not displayed")
                    }
                })
                if (!accepted) fail("not displayed")
            }

            override fun onFailedToReceiveAd(ad: Ad?) = fail("no fill")
        })
    }

    private fun interstitialUnity(a: Activity, shown: () -> Unit, fail: (String) -> Unit) {
        val placement = BuildConfig.UNITY_INTERSTITIAL_PLACEMENT
        if (!unityReady || placement.isBlank()) {
            fail("not configured")
            return
        }
        UnityAds.load(placement, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String?) {
                UnityAds.show(a, placement, UnityAdsShowOptions(), object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        placementId: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?
                    ) = fail("$error $message")

                    override fun onUnityAdsShowStart(placementId: String?) {
                        recordDisplayed(AdFormat.INTERSTITIAL)
                        shown()
                    }

                    override fun onUnityAdsShowClick(placementId: String?) = Unit
                    override fun onUnityAdsShowComplete(
                        placementId: String?,
                        state: UnityAds.UnityAdsShowCompletionState?
                    ) {
                        adInFlight.set(false)
                    }
                })
            }

            override fun onUnityAdsFailedToLoad(
                placementId: String?,
                error: UnityAds.UnityAdsLoadError?,
                message: String?
            ) = fail("$error $message")
        })
    }

    private fun say(message: String) {
        _adState.value = _adState.value.copy(lastAdEventType = message)
        onMessage?.invoke(message)
    }

    private companion object {
        const val KEY_FIRST_LAUNCH_COMPLETE = "first_launch_done"
        const val KEY_LAST_SESSION_END = "last_session_end_ms"
        const val KEY_LAST_AD_SHOWN = "last_ad_shown_ms"
        const val KEY_INTERSTITIALS_THIS_SESSION = "interstitials_this_session"
        const val KEY_REELS_SINCE_AD = "reels_since_interstitial"
        const val KEY_BLUE_TICK_PROGRESS_PREFIX = "blue_tick_ad_progress_"
        const val SESSION_RESET_AFTER_MS = 30 * 60 * 1000L
    }
}
