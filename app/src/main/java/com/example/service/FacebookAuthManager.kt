package com.example.service

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FacebookAuthState(
    val isConnected: Boolean = false,
    val facebookAppId: String = BuildConfig.FACEBOOK_APP_ID,
    val facebookClientToken: String = BuildConfig.FACEBOOK_CLIENT_TOKEN,
    val userFacebookId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val profilePictureUrl: String = "",
    val statusMessage: String = "Meta SDK Ready"
)

/**
 * Facebook Authentication & Meta Graph API Integration Manager
 * Connects Facebook credentials from BuildConfig/Secrets to session management.
 */
class FacebookAuthManager {

    private val _facebookState = MutableStateFlow(FacebookAuthState())
    val facebookState: StateFlow<FacebookAuthState> = _facebookState.asStateFlow()

    init {
        val appId = BuildConfig.FACEBOOK_APP_ID
        val token = BuildConfig.FACEBOOK_CLIENT_TOKEN
        Log.d("FacebookAuthManager", "Initialized with Meta App ID: $appId, Client Token present: ${token.isNotEmpty()}")
    }

    fun getAppId(): String = BuildConfig.FACEBOOK_APP_ID

    fun getClientToken(): String = BuildConfig.FACEBOOK_CLIENT_TOKEN

    fun markConnected(userId: String, name: String, email: String) {
        _facebookState.value = _facebookState.value.copy(
            isConnected = true,
            userFacebookId = userId,
            userName = name,
            userEmail = email,
            statusMessage = "Authenticated via Meta Graph API"
        )
    }

    fun logout() {
        _facebookState.value = FacebookAuthState()
    }
}
