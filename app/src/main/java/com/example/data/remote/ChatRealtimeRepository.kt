package com.example.data.remote

import com.example.config.AppConfig
import com.example.data.model.RemoteChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Live, authenticated Supabase chat access. Database reads/writes go through the public
 * SupabaseClient APIs; Realtime and Storage use Supabase's documented HTTP/WebSocket endpoints.
 */
object ChatRealtimeRepository {
    private const val STORAGE_BUCKET = "chat-media"
    private val socketClient = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    suspend fun resolveConversation(participantHandle: String): Result<String> {
        val currentUserId = SupabaseClient.currentUserId
            ?: return Result.failure(IllegalStateException("Sign in with Supabase Auth to use live chat."))
        if (!SupabaseClient.isConfigured) {
            return Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val handle = participantHandle.trim().removePrefix("@").trim()
        if (handle.isBlank()) {
            return Result.failure(IllegalArgumentException("This chat has no participant handle to resolve."))
        }

        val participantQuery = "select=auth_user_id&username=ilike.${queryValue(handle)}&limit=1"
        val participantId = SupabaseClient.select("profiles", participantQuery)
            .mapCatching { rows ->
                rows.optJSONObject(0)?.optString("auth_user_id").orEmpty()
                    .ifBlank { throw IllegalStateException("No Supabase-authenticated profile was found for @$handle.") }
            }
            .getOrElse { return Result.failure(it) }
        if (participantId == currentUserId) {
            return Result.failure(IllegalArgumentException("You cannot open a direct chat with yourself."))
        }

        val myMemberships = SupabaseClient.select(
            "chat_members",
            "select=conversation_id&user_id=eq.$currentUserId&order=joined_at.desc"
        ).getOrElse { return Result.failure(it) }
        for (index in 0 until myMemberships.length()) {
            val conversationId = myMemberships.optJSONObject(index)?.optString("conversation_id").orEmpty()
            if (conversationId.isBlank()) continue
            val members = SupabaseClient.select(
                "chat_members",
                "select=user_id&conversation_id=eq.$conversationId"
            ).getOrElse { return Result.failure(it) }
            val memberIds = (0 until members.length()).mapNotNull { members.optJSONObject(it)?.optString("user_id") }
            if (currentUserId in memberIds && participantId in memberIds) {
                return Result.success(conversationId)
            }
        }

        val conversation = SupabaseClient.insert(
            "chat_conversations",
            JSONObject().put("created_by", currentUserId)
        ).getOrElse { return Result.failure(it) }
        val conversationId = conversation.optString("id")
            .ifBlank { return Result.failure(IllegalStateException("Supabase did not return the new conversation ID.")) }
        SupabaseClient.insert(
            "chat_members",
            JSONObject().put("conversation_id", conversationId).put("user_id", currentUserId)
        ).getOrElse { return Result.failure(it) }
        SupabaseClient.insert(
            "chat_members",
            JSONObject().put("conversation_id", conversationId).put("user_id", participantId)
        ).getOrElse { return Result.failure(it) }
        return Result.success(conversationId)
    }

    suspend fun loadMessages(conversationId: String): Result<List<RemoteChatMessage>> =
        SupabaseClient.select(
            "chat_messages",
            "select=id,conversation_id,sender_id,body,media_url,message_type,deleted_for_everyone,created_at" +
                "&conversation_id=eq.$conversationId&order=created_at.asc&limit=500"
        ).mapCatching { array ->
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(RemoteChatMessage::fromJson) }
        }

    suspend fun sendMessage(
        conversationId: String,
        body: String = "",
        mediaUrl: String = "",
        messageType: String = "text"
    ): Result<RemoteChatMessage> {
        val senderId = SupabaseClient.currentUserId
            ?: return Result.failure(IllegalStateException("Your Supabase session expired. Sign in again."))
        if (body.isBlank() && mediaUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("A message must contain text or media."))
        }
        return SupabaseClient.insert(
            "chat_messages",
            JSONObject()
                .put("conversation_id", conversationId)
                .put("sender_id", senderId)
                .put("body", body)
                .put("media_url", mediaUrl)
                .put("message_type", messageType)
        ).mapCatching { json ->
            if (json.optString("id").isBlank()) {
                throw IllegalStateException("Supabase did not return the sent message.")
            }
            RemoteChatMessage.fromJson(json)
        }
    }

    suspend fun deleteForEveryone(conversationId: String, messageId: String): Result<Unit> =
        SupabaseClient.update(
            "chat_messages",
            "id=eq.$messageId&conversation_id=eq.$conversationId",
            JSONObject().put("deleted_for_everyone", true).put("body", "").put("media_url", "")
        ).map { Unit }

    suspend fun uploadMedia(
        userId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!SupabaseClient.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val token = SupabaseClient.currentAccessToken
            ?: return@withContext Result.failure(IllegalStateException("Sign in with Supabase Auth before uploading chat media."))
        if (bytes.isEmpty()) return@withContext Result.failure(IllegalArgumentException("The selected media file is empty."))
        val safeName = fileName.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
        val objectPath = "$userId/${UUID.randomUUID()}_${safeName.ifBlank { "attachment" }}"
        val encodedPath = objectPath.split('/').joinToString("/") { pathSegment(it) }
        val url = "${AppConfig.supabaseUrl.trimEnd('/')}/storage/v1/object/$STORAGE_BUCKET/$encodedPath"
        val request = Request.Builder()
            .url(url)
            .header("apikey", AppConfig.supabaseAnonKey)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", mimeType.ifBlank { "application/octet-stream" })
            .header("x-upsert", "false")
            .post(bytes.toRequestBody(mimeType.ifBlank { "application/octet-stream" }.toMediaType()))
            .build()
        try {
            socketClient.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = runCatching { JSONObject(responseText).optString("message") }.getOrNull()
                    throw IllegalStateException(
                        detail?.takeIf(String::isNotBlank)
                            ?: "Chat media upload failed (HTTP ${response.code}). Check the '$STORAGE_BUCKET' bucket and its upload policies."
                    )
                }
                Result.success(
                    "${AppConfig.supabaseUrl.trimEnd('/')}/storage/v1/object/public/$STORAGE_BUCKET/$encodedPath"
                )
            }
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    fun subscribe(
        conversationId: String,
        onChange: () -> Unit,
        onError: (String) -> Unit
    ): Closeable {
        val token = SupabaseClient.currentAccessToken
        if (token.isNullOrBlank() || !SupabaseClient.isConfigured) {
            onError("Realtime requires an active Supabase Auth session.")
            return Closeable {}
        }
        val url = AppConfig.supabaseUrl.trimEnd('/')
            .replaceFirst(Regex("^https://"), "wss://")
            .replaceFirst(Regex("^http://"), "ws://") +
            "/realtime/v1/websocket?apikey=${queryValue(AppConfig.supabaseAnonKey)}&vsn=1.0.0"
        val channel = "realtime:chat:$conversationId"
        val scheduler = Executors.newSingleThreadScheduledExecutor()
        var heartbeat: ScheduledFuture<*>? = null
        var socket: WebSocket? = null
        var closed = false
        var ref = 0
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                socket = webSocket
                val join = JSONObject()
                    .put("topic", channel)
                    .put("event", "phx_join")
                    .put("ref", (++ref).toString())
                    .put("payload", JSONObject()
                        .put("access_token", token)
                        .put("config", JSONObject()
                            .put("broadcast", JSONObject().put("ack", false).put("self", false))
                            .put("presence", JSONObject().put("key", ""))
                            .put("postgres_changes", JSONArray().put(
                                JSONObject()
                                    .put("event", "*")
                                    .put("schema", "public")
                                    .put("table", "chat_messages")
                                    .put("filter", "conversation_id=eq.$conversationId")
                            ))
                        )
                    )
                webSocket.send(join.toString())
                heartbeat = scheduler.scheduleAtFixedRate({
                    if (!closed) {
                        webSocket.send(
                            JSONObject().put("topic", "phoenix").put("event", "heartbeat")
                                .put("payload", JSONObject()).put("ref", (++ref).toString()).toString()
                        )
                    }
                }, 25, 25, TimeUnit.SECONDS)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { JSONObject(text) }.getOrNull()?.let { message ->
                    when (message.optString("event")) {
                        "postgres_changes" -> onChange()
                        "phx_error", "phx_close" -> onError("Supabase Realtime channel disconnected.")
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!closed) onError(t.message ?: "Supabase Realtime connection failed.")
            }
        }
        socket = socketClient.newWebSocket(
            Request.Builder().url(url).header("apikey", AppConfig.supabaseAnonKey).build(),
            listener
        )
        return Closeable {
            closed = true
            heartbeat?.cancel(true)
            scheduler.shutdownNow()
            socket?.close(1000, "Chat screen closed")
        }
    }

    private fun queryValue(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun pathSegment(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
}
