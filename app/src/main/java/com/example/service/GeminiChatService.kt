package com.example.service

import android.util.Log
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

class GeminiChatService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    /**
     * Calls the authenticated Supabase Edge Function; provider credentials remain server-side.
     */
    suspend fun generateChatResponse(
        userPrompt: String,
        chatHistory: List<Pair<String, Boolean>> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = AppConfig.supabaseUrl.trimEnd('/')
        val anonKey = AppConfig.supabaseAnonKey
        val accessToken = com.example.data.remote.SupabaseClient.currentAccessToken
        if (baseUrl.isBlank() || anonKey.isBlank() || accessToken.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("AI सेवा के लिए Supabase में साइन-इन आवश्यक है।"))
        }

        try {
            val contentsArray = JSONArray().apply {
                chatHistory.takeLast(6).forEach { (text, isUser) ->
                    put(JSONObject().put("text", text).put("is_user", isUser))
                }
            }
            val payload = JSONObject()
                .put("prompt", userPrompt)
                .put("history", contentsArray)

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val body = payload.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url("$baseUrl/functions/v1/gemini-chat")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                Log.e("GeminiService", "Gemini API error ${response.code}: $responseBody")
                return@withContext Result.failure(Exception("Gemini API error (${response.code})"))
            }

            val text = JSONObject(responseBody).optString("text").trim()
            if (text.isBlank()) Result.failure(IllegalStateException("AI सेवा ने खाली जवाब लौटाया।"))
            else Result.success(text)
        } catch (e: Exception) {
            Log.e("GeminiService", "Gemini request exception", e)
            Result.failure(e)
        }
    }
}
