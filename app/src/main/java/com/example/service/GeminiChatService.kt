package com.example.service

import android.util.Log
import com.example.BuildConfig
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

    val apiKey: String
        get() = BuildConfig.GEMINI_API_KEY

    val isKeyConfigured: Boolean
        get() = apiKey.isNotBlank() && apiKey != "MY_GEMINI_API_KEY" && !apiKey.startsWith("MY_")

    /**
     * Calls Google's Gemini 3.5 Flash model directly via REST API.
     * Complies with Google AI Studio guidelines (gemini-3.5-flash for chat & text tasks).
     */
    suspend fun generateChatResponse(
        userPrompt: String,
        chatHistory: List<Pair<String, Boolean>> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!isKeyConfigured) {
            return@withContext Result.success(
                "अभी AI जवाब नहीं दे पा रहा है। कृपया थोड़ी देर बाद फिर कोशिश करें।"
            )
        }

        try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

            val contentsArray = JSONArray()

            // Append previous chat turns if available
            chatHistory.takeLast(6).forEach { (text, isUser) ->
                val role = if (isUser) "user" else "model"
                val partObj = JSONObject().put("text", text)
                val contentObj = JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(partObj))
                contentsArray.put(contentObj)
            }

            // Current prompt
            val currentPart = JSONObject().put("text", userPrompt)
            val currentContent = JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(currentPart))
            contentsArray.put(currentContent)

            val systemInstructionObj = JSONObject()
                .put("parts", JSONArray().put(JSONObject().put("text",
                    "You are Gemini AI Studio Assistant inside Zentro (Instagrand), an ultra-modern social 4K video, reels, and chat mobile application. Be helpful, concise, friendly, and responsive in the user's language (Hindi or English).")))

            val payload = JSONObject()
                .put("contents", contentsArray)
                .put("systemInstruction", systemInstructionObj)
                .put("generationConfig", JSONObject()
                    .put("temperature", 0.7)
                    .put("maxOutputTokens", 600)
                )

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val body = payload.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url(endpoint)
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                Log.e("GeminiService", "Gemini API error ${response.code}: $responseBody")
                return@withContext Result.failure(Exception("Gemini API error (${response.code})"))
            }

            val json = JSONObject(responseBody)
            val candidates = json.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val firstCandidate = candidates.getJSONObject(0)
                val content = firstCandidate.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                if (parts != null && parts.length() > 0) {
                    val text = parts.getJSONObject(0).optString("text")
                    return@withContext Result.success(text.trim())
                }
            }

            Result.success("✨ Gemini ने आपका संदेश प्रोसेस कर लिया है।")
        } catch (e: Exception) {
            Log.e("GeminiService", "Gemini request exception", e)
            Result.failure(e)
        }
    }
}
