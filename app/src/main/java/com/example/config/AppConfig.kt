package com.example.config

import com.example.BuildConfig

object AppConfig {
    private const val SUPABASE_URL = ""
    private const val SUPABASE_ANON_KEY = ""

    private const val CLOUDINARY_CLOUD_NAME = ""
    private const val CLOUDINARY_UPLOAD_PRESET = ""

    private const val R2_ACCOUNT_ID = ""
    private const val R2_BUCKET = ""
    private const val R2_PUBLIC_BASE_URL = ""
    private const val R2_UPLOAD_ENDPOINT = ""

    private const val ONESIGNAL_APP_ID = ""

    const val ADMIN_EMAIL = "noshadalam5507@gmail.com"
    val ADMIN_EMAILS = setOf(
        "noshadalam5507@gmail.com",
        "naushadalam5507@gmail.com",
        "noushadalam5507@gmail.com"
    )

    fun isAdminEmail(email: String?): Boolean {
        val clean = email?.trim()?.lowercase() ?: return false
        return clean in ADMIN_EMAILS
    }

    val supabaseUrl get() = SUPABASE_URL.ifBlank { BuildConfig.SUPABASE_URL }
    val supabaseAnonKey get() = SUPABASE_ANON_KEY.ifBlank { BuildConfig.SUPABASE_ANON_KEY }
    val cloudinaryCloudName get() = CLOUDINARY_CLOUD_NAME.ifBlank { BuildConfig.CLOUDINARY_CLOUD_NAME }
    val cloudinaryUploadPreset get() = CLOUDINARY_UPLOAD_PRESET.ifBlank { BuildConfig.CLOUDINARY_UPLOAD_PRESET }
    val r2AccountId get() = R2_ACCOUNT_ID.ifBlank { BuildConfig.R2_ACCOUNT_ID }
    val r2Bucket get() = R2_BUCKET.ifBlank { BuildConfig.R2_BUCKET }
    val r2PublicBaseUrl get() = R2_PUBLIC_BASE_URL.ifBlank { BuildConfig.R2_PUBLIC_BASE_URL }
    val r2UploadEndpoint get() = R2_UPLOAD_ENDPOINT.ifBlank { BuildConfig.R2_UPLOAD_ENDPOINT }
    val oneSignalAppId get() = ONESIGNAL_APP_ID.ifBlank { BuildConfig.ONESIGNAL_APP_ID }
    val unityGameId get() = BuildConfig.UNITY_GAME_ID
    val unityRewardedPlacement get() = BuildConfig.UNITY_REWARDED_PLACEMENT
    val unityInterstitialPlacement get() = BuildConfig.UNITY_INTERSTITIAL_PLACEMENT
    val startIoAppId get() = BuildConfig.STARTIO_APP_ID
    val admobAppId get() = BuildConfig.ADMOB_APP_ID
    val admobRewardedUnitId get() = BuildConfig.ADMOB_REWARDED_UNIT_ID
    val admobInterstitialUnitId get() = BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID

    val isSupabaseConfigured get() = supabaseUrl.isNotBlank() && supabaseAnonKey.isNotBlank()
    val isCloudinaryConfigured get() = cloudinaryCloudName.isNotBlank() && cloudinaryUploadPreset.isNotBlank()
    val isR2Configured get() = r2UploadEndpoint.isNotBlank() && r2PublicBaseUrl.isNotBlank()
    val isOneSignalConfigured get() = oneSignalAppId.isNotBlank()
    val isUnityConfigured get() = unityGameId.isNotBlank()
    val isStartIoConfigured get() = startIoAppId.isNotBlank()
}
