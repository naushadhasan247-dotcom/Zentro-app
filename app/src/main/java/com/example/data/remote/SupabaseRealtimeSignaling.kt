package com.example.data.remote

import com.example.config.AppConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class SupabaseRealtimeSignaling(
    private val roomId: String,
    private val scope: CoroutineScope,
    private val onJoined: () -> Unit,
    private val onSignal: (String, JSONObject) -> Unit,
    private val onError: (String) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val topic = "realtime:call_$roomId"
    private val refs = AtomicLong(0)
    private var socket: WebSocket? = null
    @Volatile private var joined = false
    @Volatile private var closed = false
    @Volatile private var joinRef: String? = null
    private var heartbeat: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0

    fun connect() {
        closed = false
        openSocket()
    }

    private fun openSocket() {
        if (closed) return
        val token = SupabaseClient.currentAccessToken
            ?: return onError("Supabase sign-in is required for call signaling")
        val url = try {
            AppConfig.supabaseUrl.toHttpUrl().newBuilder()
                .scheme(if (AppConfig.supabaseUrl.startsWith("https://", ignoreCase = true)) "https" else "http")
                .addPathSegments("realtime/v1/websocket")
                .addQueryParameter("apikey", AppConfig.supabaseAnonKey)
                .addQueryParameter("vsn", "1.0.0")
                .build()
        } catch (error: IllegalArgumentException) {
            return onError("Invalid Supabase URL: ${error.message}")
        }
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (closed || socket !== webSocket) {
                    webSocket.close(1000, "Superseded")
                    return
                }
                val joinRef = refs.incrementAndGet().toString()
                this@SupabaseRealtimeSignaling.joinRef = joinRef
                webSocket.send(JSONObject()
                    .put("topic", topic)
                    .put("event", "phx_join")
                    .put("ref", joinRef)
                    .put("join_ref", joinRef)
                    .put("payload", JSONObject()
                        .put("access_token", token)
                        .put("config", JSONObject()
                            .put("private", true)
                            .put("broadcast", JSONObject().put("ack", false).put("self", false))))
                    .toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val message = try {
                    JSONObject(text)
                } catch (_: Exception) {
                    return
                }
                when (message.optString("event")) {
                    "phx_reply" -> {
                        val payload = message.optJSONObject("payload") ?: return
                        if (payload.optString("status") != "ok") {
                            onError(payload.optJSONObject("response")?.optString("reason")
                                ?: "Supabase Realtime rejected the call channel")
                            return
                        }
                        if (!joined) {
                            joined = true
                            reconnectAttempts = 0
                            startHeartbeat()
                            onJoined()
                        }
                    }
                    "broadcast" -> {
                        val payload = message.optJSONObject("payload") ?: return
                        val event = payload.optString("event")
                        val body = payload.optJSONObject("payload") ?: return
                        onSignal(event, body)
                    }
                    "phx_error", "phx_close" -> retryConnection(webSocket, "Supabase call channel closed")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                retryConnection(webSocket, "Supabase call signaling failed: ${t.message ?: "connection error"}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!closed) retryConnection(webSocket, "Supabase call signaling closed")
            }
        })
    }

    fun send(event: String, payload: JSONObject): Boolean {
        if (!joined) return false
        return socket?.send(JSONObject()
            .put("topic", topic)
            .put("event", "broadcast")
            .put("ref", refs.incrementAndGet().toString())
            .put("join_ref", joinRef)
            .put("payload", JSONObject()
                .put("type", "broadcast")
                .put("event", event)
                .put("payload", payload))
            .toString()) == true
    }

    fun close() {
        closed = true
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeat?.cancel()
        heartbeat = null
        joined = false
        val currentSocket = socket
        socket = null
        currentSocket?.send(JSONObject()
            .put("topic", topic)
            .put("event", "phx_leave")
            .put("ref", refs.incrementAndGet().toString())
            .put("join_ref", joinRef)
            .put("payload", JSONObject())
            .toString())
        currentSocket?.close(1000, "Call ended")
        client.dispatcher.cancelAll()
    }

    @Synchronized
    private fun retryConnection(failedSocket: WebSocket, reason: String) {
        if (closed || socket !== failedSocket || reconnectJob?.isActive == true) return
        socket = null
        joined = false
        heartbeat?.cancel()
        heartbeat = null
        failedSocket.cancel()
        if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
            onError("$reason; reconnect attempts exhausted")
            return
        }
        val delayMillis = RECONNECT_DELAYS_MS[reconnectAttempts++]
        reconnectJob = scope.launch(Dispatchers.IO) {
            delay(delayMillis)
            reconnectJob = null
            if (closed) return@launch
            val auth = SupabaseClient.restoreSession()
            if (auth.isFailure) {
                onError(auth.exceptionOrNull()?.message ?: "Call signaling session could not be restored")
                return@launch
            }
            openSocket()
        }
    }

    private fun startHeartbeat() {
        heartbeat?.cancel()
        heartbeat = scope.launch(Dispatchers.IO) {
            while (isActive && joined) {
                delay(25_000)
                socket?.send(JSONObject()
                    .put("topic", "phoenix")
                    .put("event", "heartbeat")
                    .put("ref", refs.incrementAndGet().toString())
                    .put("payload", JSONObject())
                    .toString())
            }
        }
    }

    private companion object {
        val RECONNECT_DELAYS_MS = listOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L, 30_000L)
        const val MAX_RECONNECT_ATTEMPTS = 6
    }
}
