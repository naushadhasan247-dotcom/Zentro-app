package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_sessions")
data class ChatSession(
    @PrimaryKey val id: String,
    val participantName: String,
    val participantHandle: String,
    val participantAvatar: String,
    val lastMessage: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isVerified: Boolean = false,
    val isFollowing: Boolean = true, // Following query index for fast search
    val isFollowedBack: Boolean = true, // Mutual follow requirement (Follow Back Mandatory)
    val isAntiIntruderLocked: Boolean = true, // Chat lock protection
    val customPin: String = "1234",
    val wallpaperKey: String = "neon_studio", // e.g. "neon_studio", "obsidian_matrix", "cyber_gradient", "custom"
    val customWallpaperPath: String? = null,
    val is3dWallpaper: Boolean = false,
    val wallpaperBrightness: Float = 0.45f,
    val isMuted: Boolean = false,
    val unreadCount: Int = 0,
    val isBlocked: Boolean = false,
    val isPinned: Boolean = false,
    val category: String = "Primary", // "Primary", "General", "Requests"
    val statusTime: String = "Active now",
    val noteBubble: String? = null
) {
    val isMutualFollow: Boolean get() = isFollowing && isFollowedBack
}

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey val id: String,
    val sessionId: String,
    val senderId: String,
    val senderName: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isFromMe: Boolean = false,
    val mediaUrl: String? = null,
    val isVoiceNote: Boolean = false,
    val is4kEncrypted: Boolean = true
)
