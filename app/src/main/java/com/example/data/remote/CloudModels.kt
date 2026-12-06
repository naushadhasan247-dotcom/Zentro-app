package com.example.data.remote

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class RemoteConfig(
    val latestVersionCode: Int = 0,
    val forceUpdate: Boolean = false,
    val apkDownloadUrl: String = "",
    val updateMessage: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val badWords: String = "",
    val callingMode: String = "WEBRTC",
    val agoraAppId: String = "",
    val minRequiredVersion: Int = 1
)

data class Broadcast(val id: Long, val title: String, val message: String)

data class RemoteProfile(
    val id: String,
    val username: String = "",
    val fullName: String = "",
    val email: String = "",
    val deviceId: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val followers: Long = 0,
    val following: Long = 0,
    val posts: Long = 0,
    val isVerified: Boolean = false,
    val isGoldVip: Boolean = false,
    val isPro: Boolean = false,
    val isBanned: Boolean = false,
    val banReason: String = "",
    val online: Boolean = false,
    val followersCmd: Long? = null,
    val followersCmdVer: Int = 0
)

data class AdminStats(
    val totalUsers: Long = 0,
    val newToday: Long = 0,
    val onlineNow: Long = 0,
    val banned: Long = 0,
    val reels: Long = 0,
    val openReports: Long = 0
)

data class RemoteReel(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorVerified: Boolean,
    val caption: String,
    val videoUrl: String,
    val thumbnailUrl: String,
    val audioTitle: String,
    val likes: Long,
    val views: Long,
    val comments: Long,
    val shares: Long,
    val createdAtMs: Long
) {
    /** Image shown in the reel feed: explicit thumbnail, else a Cloudinary video frame, else the video url itself. */
    val displayUrl: String
        get() = when {
            thumbnailUrl.isNotBlank() -> thumbnailUrl
            videoUrl.contains("/video/upload/") -> videoUrl.substringBeforeLast('.') + ".jpg"
            else -> videoUrl
        }
}

data class ReportItem(
    val id: Long, val reporterId: String, val reportedUserId: String,
    val messageText: String, val reason: String, val status: String
)

internal fun JSONObject.optLongOrNull(key: String): Long? = if (isNull(key)) null else optLong(key)

internal fun JSONObject.toProfile() = RemoteProfile(
    id = optString("id"),
    username = optString("username"),
    fullName = optString("full_name"),
    email = optString("email"),
    deviceId = optString("device_id"),
    avatarUrl = optString("avatar_url"),
    bio = optString("bio"),
    followers = optLong("followers_count"),
    following = optLong("following_count"),
    posts = optLong("posts_count"),
    isVerified = optBoolean("is_verified"),
    isGoldVip = optBoolean("is_gold_vip"),
    isPro = optBoolean("is_pro"),
    isBanned = optBoolean("is_banned"),
    banReason = optString("ban_reason"),
    online = optBoolean("online"),
    followersCmd = optLongOrNull("followers_cmd"),
    followersCmdVer = optInt("followers_cmd_ver")
)

internal fun JSONArray.toProfiles(): List<RemoteProfile> =
    (0 until length()).mapNotNull { optJSONObject(it)?.toProfile() }

private val isoParsers = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX", "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")

internal fun parseIso(s: String): Long {
    for (p in isoParsers) {
        try {
            val f = SimpleDateFormat(p, Locale.US)
            f.timeZone = TimeZone.getTimeZone("UTC")
            return f.parse(s)?.time ?: continue
        } catch (_: Exception) { }
    }
    return System.currentTimeMillis()
}

internal fun JSONObject.toReel() = RemoteReel(
    id = optString("id"),
    authorId = optString("author_id"),
    authorName = optString("author_name"),
    authorHandle = optString("author_handle"),
    authorVerified = optBoolean("author_verified"),
    caption = optString("caption"),
    videoUrl = optString("video_url"),
    thumbnailUrl = optString("thumbnail_url"),
    audioTitle = optString("audio_title"),
    likes = optLong("likes_count"),
    views = optLong("views_count"),
    comments = optLong("comments_count"),
    shares = optLong("shares_count"),
    createdAtMs = parseIso(optString("created_at"))
)
