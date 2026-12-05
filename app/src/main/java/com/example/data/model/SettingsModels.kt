package com.example.data.model

data class AccountSettingsState(
    // Account Center
    val twoFactorEnabled: Boolean = true,
    val biometricLoginEnabled: Boolean = true,
    val adPersonalization: Boolean = false,

    // How You Use Zentro
    val savedCount: Int = 18,
    val archiveCount: Int = 42,
    val dailyTimeSpentMinutes: Int = 38,
    val dailyLimitMinutes: Int = 60,
    val pauseAllNotifications: Boolean = false,
    val quietModeEnabled: Boolean = false,

    // Who Can See Your Content
    val isAccountPrivate: Boolean = false,
    val closeFriendsCount: Int = 12,
    val crosspostToFacebook: Boolean = false,
    val crosspostToThreads: Boolean = true,
    val blockedUsersCount: Int = 0,
    val storyPrivacyMode: String = "Everyone", // Everyone, Close Friends

    // How Others Interact With You
    val allowMessageRequestsFromEveryone: Boolean = true,
    val tagMentionsPolicy: String = "Everyone",
    val commentFilterOffensive: Boolean = true,
    val hiddenWordsCustomKeywords: List<String> = listOf("spam", "fake", "scam"),
    val limitInteractionsEnabled: Boolean = false,
    val restrictedAccountsCount: Int = 0,

    // Your App and Media
    val cameraPermissionGranted: Boolean = true,
    val micPermissionGranted: Boolean = true,
    val storagePermissionGranted: Boolean = true,
    val highQualityUploads: Boolean = true, // 4K Uploads
    val dataSaverMode: Boolean = false,
    val appLanguage: String = "English (US)",
    val autoSaveToCameraRoll: Boolean = true,
    val highContrastUi: Boolean = false,
    val dualReelsEnabled: Boolean = false,
    val onlineArrivalAlertEnabled: Boolean = true,

    // Voice Reels Scroll Engine (आवाज़ से रील स्क्रॉल)
    val voiceReelsScrollEnabled: Boolean = true,
    // Voice Panic Lock Engine (आवाज़ से फोन लॉक)
    val voicePanicLockEnabled: Boolean = true,
    val isPanicLocked: Boolean = false,

    // Voice Owner Authentication & Voice Match Security (यूज़र वॉइस बायोमेट्रिक्स)
    val voiceMatchSecurityEnabled: Boolean = true,
    val isOwnerVoiceEnrolled: Boolean = true,
    val ownerVoiceConfidenceThreshold: Float = 0.85f,

    // Growth & Truecaller
    val isTruecallerConnected: Boolean = true,
    val truecallerHandle: String = "@noushadhasan247",
    val blueTickVideosWatched: Int = 0,
    val creatorCoins: Int = 500,
    val photoLightLevel: Float = 1.20f,

    // 3D Dangerous Badge & AdMob Expiry State
    val dangerousBadgeExpiryTimestamp: Long = 0L,
    val dangerousBadgeAdsWatched: Int = 0,

    // Family Center & Payments
    val familySupervisionActive: Boolean = false,
    val zentroStudioProSubscribed: Boolean = true,
    val adPaymentsBalance: String = "$150.00 Credit",
    val accountStatus: String = "Good Standing (Verified)"
)

data class AdMobState(
    val isAppOpenAdLoaded: Boolean = true,
    val isBannerAdVisible: Boolean = true,
    val isInterstitialReady: Boolean = true,
    val isRewardedAdReady: Boolean = true,
    val rewardedCoins: Int = 250,
    val lastAdEventType: String = "Sponsored 4K Network Active (100% Fill Rate)"
)
