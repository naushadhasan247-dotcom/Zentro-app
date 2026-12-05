package com.example.data.remote

import com.example.config.AppConfig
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
        return execute(req).mapCatching { session ->
            val json = JSONObject(session)
            setSession(json.optString("access_token").ifBlank { null })
            json
        }
    }

    suspend fun sendEmailOtp(email: String): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val body = JSONObject().put("email", email).put("shouldCreateUser", true)
        val req = authBuilder("otp").post(body.toString().toRequestBody(jsonType)).build()
        return execute(req).mapCatching { JSONObject().put("ok", it.isNotBlank()) }
    }

    suspend fun verifyEmailOtp(email: String, token: String): Result<JSONObject> {
        if (!isConfigured) return Result.failure(IllegalStateException("Supabase not configured"))
        val body = JSONObject().put("email", email).put("token", token).put("type", "email")
        val req = authBuilder("verify").post(body.toString().toRequestBody(jsonType)).build()
        return execute(req).mapCatching { session ->
            val json = JSONObject(session)
            setSession(json.optString("access_token").ifBlank { null })
            json
        }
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
