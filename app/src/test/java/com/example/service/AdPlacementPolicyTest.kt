package com.example.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdPlacementPolicyTest {
    private val now = 200_000L

    private fun canShow(
        context: AdRequestContext = AdRequestContext(AdScreen.REELS, AdFormat.INTERSTITIAL),
        firstLaunchComplete: Boolean = true,
        sessionActive: Boolean = true,
        lastAdShownAtMs: Long = 0L,
        interstitialsThisSession: Int = 0
    ) = AdPlacementPolicy.canShow(
        context,
        firstLaunchComplete,
        sessionActive,
        now,
        lastAdShownAtMs,
        interstitialsThisSession
    )

    @Test
    fun blocksFirstLaunchAndInactiveSessions() {
        assertFalse(canShow(firstLaunchComplete = false))
        assertFalse(canShow(sessionActive = false))
    }

    @Test
    fun enforcesCooldownAndInterstitialCap() {
        assertFalse(canShow(lastAdShownAtMs = now - 74_999))
        assertTrue(canShow(lastAdShownAtMs = now - AdPlacementPolicy.MIN_AD_INTERVAL_MS))
        assertFalse(canShow(interstitialsThisSession = AdPlacementPolicy.MAX_INTERSTITIALS_PER_SESSION))
    }

    @Test
    fun blocksRestrictedAndMismatchedPlacements() {
        assertFalse(canShow(AdRequestContext(AdScreen.REELS, AdFormat.INTERSTITIAL, callActive = true)))
        assertFalse(canShow(AdRequestContext(AdScreen.CHAT, AdFormat.INTERSTITIAL, chatTyping = true)))
        assertFalse(canShow(AdRequestContext(AdScreen.PAYMENT, AdFormat.INTERSTITIAL, paymentInProgress = true)))
        assertFalse(canShow(AdRequestContext(AdScreen.SETTINGS, AdFormat.INTERSTITIAL)))
        assertFalse(canShow(AdRequestContext(AdScreen.REELS, AdFormat.REWARDED)))
    }

    @Test
    fun allowsOnlyConfiguredPlacements() {
        assertTrue(canShow())
        assertTrue(canShow(AdRequestContext(AdScreen.PROFILE, AdFormat.REWARDED)))
    }

    @Test
    fun requestsReelInterstitialAfterEveryFourAdvances() {
        assertFalse(AdPlacementPolicy.shouldAttemptReelInterstitial(1))
        assertFalse(AdPlacementPolicy.shouldAttemptReelInterstitial(3))
        assertTrue(AdPlacementPolicy.shouldAttemptReelInterstitial(4))
    }
}
