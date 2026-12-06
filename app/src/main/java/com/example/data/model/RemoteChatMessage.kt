package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class RemoteChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val body: String,
    val mediaUrl: String,
    val messageType: String,
    val deletedForEveryone: Boolean,
    val createdAt: String
) {
    fun toChatMessage(currentUserId: String, participantName: String): ChatMessage {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val timestamp = runCatching { dateFormat.parse(createdAt)?.time }.getOrNull()
            ?: System.currentTimeMillis()
        return ChatMessage(
            id = id,
            sessionId = conversationId,
            senderId = senderId,
            senderName = if (senderId == currentUserId) "You" else participantName,
            content = if (deletedForEveryone) "This message was deleted." else body,
            timestamp = timestamp,
            isFromMe = senderId == currentUserId,
            mediaUrl = mediaUrl.ifBlank { null },
            isVoiceNote = messageType == "audio"
        )
    }

    companion object {
        fun fromJson(json: org.json.JSONObject): RemoteChatMessage = RemoteChatMessage(
            id = json.optString("id"),
            conversationId = json.optString("conversation_id"),
            senderId = json.optString("sender_id"),
            body = json.optString("body"),
            mediaUrl = json.optString("media_url"),
            messageType = json.optString("message_type", "text"),
            deletedForEveryone = json.optBoolean("deleted_for_everyone"),
            createdAt = json.optString("created_at")
        )
    }
}
