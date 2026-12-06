package com.example.data.remote

import com.example.config.AppConfig
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Tiny PostgREST client (no extra SDK). Reads use tables with RLS; every write goes through an RPC function. */
object SupabaseClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    val isConfigured: Boolean get() = AppConfig.isSupabaseConfigured

    @Volatile private var accessToken: String? = null
    val currentAccessToken: String? get() = accessToken
    val currentUserId: String?
        get() = accessToken?.split('.')?.getOrNull(1)?.let { payload ->
            try {
                val decoded = java.util.Base64.getUrlDecoder().decode(payload)
                JSONObject(String(decoded, Charsets.UTF_8)).optString("sub").ifBlank { null }
            } catch (_: Throwable) {
                null
            }
        }

    fun setSession(accessToken: String?, refreshToken: String? = null) {
        this.accessToken = accessToken?.ifBlank { null }
    }

    fun clearSession() {
        accessToken = null
    }

    private fun builder(path: String): Request.Builder {
        val key = AppConfig.supabaseAnonKey
        val bearer = accessToken ?: key
        return Request.Builder()
            .url(AppConfig.supabaseUrl.trimEnd('/') + "/rest/v1/" + path)
            .header("apikey", key)
            .header("Authorization", "Bearer $bearer")
            .header("Content-Type", "application/json")
    }

    private fun authBuilder(path: String): Request.Builder =
        Request.Builder()
            .url(AppConfig.supabaseUrl.trimEnd('/') + "/auth/v1/" + path)
            .header("apikey", AppConfig.supabaseAnonKey)
            .header("Authorization", "Bearer ${AppConfig.supabaseAnonKey}")
            .header("Content-Type", "application/json")

    private fun authUrl(path: String, redirectTo: String? = null): String {
        val base = "${AppConfig.supabaseUrl.trimEnd('/')}/auth/v1/$path"
        return if (redirectTo.isNullOrBlank()) base
        else "$base?redirect_to=${java.net.URLEncoder.encode(redirectTo, Charsets.UTF_8.name())}"
    }

    private suspend fun execute(req: Request): Result<String> = withContext(Dispatchers.IO) {
        try {
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) Result.success(body)
                else {
                    val msg = try { JSONObject(body).optString("message", body) } catch (_: Exception) { body }
                    Result.failure(Exception(msg.ifBlank { "HTTP ${resp.code}" }))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** GET /rest/v1/<table>?<query> -> JSON array */
    suspend fun select(table: String, query: String): Result<JSONArray> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        return execute(builder("$table?$query").get().build()).mapCatching { JSONArray(it) }
    }

    /** POST /rest/v1/rpc/<fn> -> raw body (JSON object / array / scalar) */
    suspend fun rpc(fn: String, args: JSONObject = JSONObject()): Result<String> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val req = builder("rpc/$fn").post(args.toString().toRequestBody(jsonType)).build()
        return execute(req)
    }

    suspend fun rpcObject(fn: String, args: JSONObject = JSONObject()): Result<JSONObject> =
        rpc(fn, args).mapCatching { JSONObject(it) }

    suspend fun rpcArray(fn: String, args: JSONObject = JSONObject()): Result<JSONArray> =
        rpc(fn, args).mapCatching { JSONArray(it) }

    suspend fun signInWithPassword(email: String, password: String): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val body = JSONObject().put("email", email).put("password", password)
        val req = authBuilder("token?grant_type=password").post(body.toString().toRequestBody(jsonType)).build()
        return execute(req).mapCatching(::storeSession)
    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        if (idToken.isBlank()) return Result.failure(IllegalArgumentException("Google returned an empty ID token"))
        val body = JSONObject().put("provider", "google").put("id_token", idToken)
        val req = authBuilder("token?grant_type=id_token").post(body.toString().toRequestBody(jsonType)).build()
        return execute(req).mapCatching(::storeSession)
    }

    suspend fun sendEmailOtp(
        email: String,
        shouldCreateUser: Boolean = true,
        redirectTo: String? = null
    ): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val body = JSONObject().put("email", email).put("create_user", shouldCreateUser)
        val req = Request.Builder()
            .url(authUrl("otp", redirectTo))
            .header("apikey", AppConfig.supabaseAnonKey)
            .header("Authorization", "Bearer ${AppConfig.supabaseAnonKey}")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        return execute(req).mapCatching { response ->
            if (response.isNotBlank()) JSONObject(response) else JSONObject().put("ok", true)
        }
    }

    suspend fun sendPasswordRecovery(email: String, redirectTo: String): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val body = JSONObject().put("email", email)
        val req = Request.Builder()
            .url(authUrl("recover", redirectTo))
            .header("apikey", AppConfig.supabaseAnonKey)
            .header("Authorization", "Bearer ${AppConfig.supabaseAnonKey}")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        return execute(req).mapCatching { response ->
            if (response.isNotBlank()) JSONObject(response) else JSONObject().put("ok", true)
        }
    }

    suspend fun verifyEmailOtp(email: String, token: String, type: String = "signup"): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        if (type !in setOf("signup", "email", "recovery")) {
            return Result.failure(IllegalArgumentException("Unsupported email verification type"))
        }
        val body = JSONObject().put("email", email).put("token", token).put("type", type)
        val req = authBuilder("verify").post(body.toString().toRequestBody(jsonType)).build()
        return execute(req).mapCatching(::storeSession)
    }

    suspend fun verifyEmailLink(tokenHash: String, type: String): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        if (tokenHash.isBlank() || type !in setOf("signup", "email", "recovery", "invite", "magiclink", "email_change")) {
            return Result.failure(IllegalArgumentException("Invalid email verification link"))
        }
        val body = JSONObject().put("token_hash", tokenHash).put("type", type)
        val req = authBuilder("verify").post(body.toString().toRequestBody(jsonType)).build()
        return execute(req).mapCatching(::storeSession)
    }

    suspend fun updatePassword(password: String): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val token = accessToken ?: return Result.failure(
            IllegalStateException("Verify your email link or code before setting a password")
        )
        val req = Request.Builder()
            .url("${AppConfig.supabaseUrl.trimEnd('/')}/auth/v1/user")
            .header("apikey", AppConfig.supabaseAnonKey)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .put(JSONObject().put("password", password).toString().toRequestBody(jsonType))
            .build()
        return execute(req).mapCatching { JSONObject(it) }
    }

    data class AuthLinkResult(val type: String, val email: String?)

    suspend fun verifyAuthCallback(uri: Uri): Result<AuthLinkResult> {
        if (uri.scheme != "com.example" || uri.host != "auth" || uri.path != "/callback") {
            return Result.failure(IllegalArgumentException("Unrecognized authentication link"))
        }
        val fragment = uri.fragment?.let { Uri.parse("https://auth-callback.invalid/?$it") }
        val type = uri.getQueryParameter("type")
            ?: fragment?.getQueryParameter("type")
            ?: return Result.failure(IllegalArgumentException("Authentication link is missing its type"))
        val error = uri.getQueryParameter("error_description")
            ?: fragment?.getQueryParameter("error_description")
        if (!error.isNullOrBlank()) return Result.failure(IllegalStateException(error))

        val tokenHash = uri.getQueryParameter("token_hash")
            ?: fragment?.getQueryParameter("token_hash")
        val verification = if (!tokenHash.isNullOrBlank()) {
            verifyEmailLink(tokenHash, type)
        } else {
            val access = fragment?.getQueryParameter("access_token")
                ?: uri.getQueryParameter("access_token")
                ?: return Result.failure(IllegalArgumentException("Authentication link is missing its verification token"))
            setSession(access, fragment?.getQueryParameter("refresh_token") ?: uri.getQueryParameter("refresh_token"))
            Result.success(JSONObject())
        }
        return verification.map { session ->
            val email = session.optJSONObject("user")?.optString("email")
                ?.ifBlank { null } ?: currentUserEmail()
            AuthLinkResult(type, email)
        }
    }

    private fun storeSession(response: String): JSONObject {
        val json = JSONObject(response)
        val token = json.optString("access_token").ifBlank { null }
            ?: throw IllegalStateException("Authentication succeeded without a session token")
        setSession(token, json.optString("refresh_token"))
        return json
    }

    private fun currentUserEmail(): String? {
        val payload = accessToken?.split('.')?.getOrNull(1) ?: return null
        return runCatching {
            val decoded = java.util.Base64.getUrlDecoder().decode(payload)
            JSONObject(String(decoded, Charsets.UTF_8)).optString("email").ifBlank { null }
        }.getOrNull()
    }

    fun oauthUrl(provider: String, redirectTo: String): String? {
        if (!isConfigured) return null
        val encodedRedirect = java.net.URLEncoder.encode(redirectTo, Charsets.UTF_8.name())
        return "${AppConfig.supabaseUrl.trimEnd('/')}/auth/v1/authorize?provider=$provider&redirect_to=$encodedRedirect"
    }

    suspend fun insert(table: String, json: JSONObject): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val req = builder("$table").header("Prefer", "return=representation")
            .post(json.toString().toRequestBody(jsonType)).build()
        return execute(req).mapCatching { JSONArray(it).optJSONObject(0) ?: JSONObject() }
    }

    suspend fun update(table: String, query: String, json: JSONObject): Result<String> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val req = builder("$table?$query").header("Prefer", "return=minimal")
            .patch(json.toString().toRequestBody(jsonType)).build()
        return execute(req)
    }
}
