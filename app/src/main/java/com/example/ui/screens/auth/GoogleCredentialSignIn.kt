package com.example.ui.screens.auth

import android.content.Context
import android.content.pm.PackageManager
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

internal data class GoogleIdentity(val idToken: String, val email: String?, val displayName: String?)

internal object GoogleCredentialSignIn {
    private const val WEB_CLIENT_ID_METADATA = "com.example.auth.GOOGLE_WEB_CLIENT_ID"

    suspend fun getGoogleIdToken(context: Context): GoogleIdentity {
        val metadata = context.packageManager.getApplicationInfo(
            context.packageName,
            PackageManager.GET_META_DATA
        ).metaData
        val webClientId = metadata?.getString(WEB_CLIENT_ID_METADATA)?.trim().orEmpty()
        require(webClientId.isNotBlank()) {
            "Google sign-in is not configured. Add the Google Web OAuth client ID to application metadata."
        }

        val option = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        val credential = CredentialManager.create(context).getCredential(context, request).credential
        require(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) { "Google did not return an ID token credential." }
        val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
        require(googleCredential.idToken.isNotBlank()) { "Google returned an empty ID token." }
        return GoogleIdentity(
            idToken = googleCredential.idToken,
            email = googleCredential.id,
            displayName = googleCredential.displayName
        )
    }
}
