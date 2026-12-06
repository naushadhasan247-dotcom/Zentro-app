package com.example.service

enum class AdScreen {
    REELS,
    PROFILE,
    AUTH,
    ONBOARDING,
    CALL,
    CHAT,
    PAYMENT,
    SETTINGS,
    OTHER
}

enum class AdFormat {
    INTERSTITIAL,
    REWARDED
}

data class AdRequestContext(
    val screen: AdScreen,
    val format: AdFormat,
    val callActive: Boolean = false,
    val chatTyping: Boolean = false,
    val paymentInProgress: Boolean = false
)

object AdPlacementPolicy {
    const val MIN_AD_INTERVAL_MS = 75_000L
    const val MAX_INTERSTITIALS_PER_SESSION = 3
    const val REELS_PER_INTERSTITIAL = 4

    fun shouldAttemptReelInterstitial(reelsAdvanced: Int): Boolean =
        reelsAdvanced >= REELS_PER_INTERSTITIAL

    fun canShow(
        context: AdRequestContext,
        firstLaunchComplete: Boolean,
        sessionActive: Boolean,
        nowMs: Long,
        lastAdShownAtMs: Long,
        interstitialsThisSession: Int
    ): Boolean {
        if (!firstLaunchComplete || !sessionActive) return false
        if (context.callActive || context.chatTyping || context.paymentInProgress) return false
        if (lastAdShownAtMs > 0 && nowMs - lastAdShownAtMs < MIN_AD_INTERVAL_MS) return false
        if (context.format == AdFormat.INTERSTITIAL &&
            interstitialsThisSession >= MAX_INTERSTITIALS_PER_SESSION
        ) return false

        return when (context.format) {
            AdFormat.INTERSTITIAL -> context.screen == AdScreen.REELS
            AdFormat.REWARDED -> context.screen == AdScreen.PROFILE
        }
    }
}
