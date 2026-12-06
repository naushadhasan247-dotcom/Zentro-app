package com.example.data.remote

import com.example.data.model.User
import com.example.data.model.AccountSettingsState
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.json.JSONObject

/** All Supabase calls used by the app. Admin RPC authorization is enforced from the signed-in JWT in SQL. */
object CloudRepository {
    data class FollowGraph(val followingIds: Set<String>, val followerIds: Set<String>)
    data class FollowStatus(val isFollowing: Boolean, val followsMe: Boolean, val isMutual: Boolean)
    data class RemoteStory(val id: String, val userId: String, val mediaUrl: String, val mediaType: String, val createdAt: String)
    data class RemotePost(val id: String, val userId: String, val caption: String, val mediaUrl: String, val createdAt: String)

    suspend fun fetchPosts(limit: Int = 100): Result<List<RemotePost>> =
        SupabaseClient.select("posts", "select=id,user_id,caption,media_url,created_at&order=created_at.desc&limit=$limit").map { rows ->
            (0 until rows.length()).mapNotNull { index -> rows.optJSONObject(index)?.let { row ->
                RemotePost(row.optString("id"), row.optString("user_id"), row.optString("caption"), row.optString("media_url"), row.optString("created_at"))
            } }
        }

    suspend fun publishPost(caption: String, mediaUrl: String): Result<Unit> =
        SupabaseClient.insert("posts", JSONObject().put("caption", caption).put("media_url", mediaUrl)).map { Unit }

    suspend fun fetchActiveStories(): Result<List<RemoteStory>> =
        SupabaseClient.select("stories", "select=id,user_id,media_url,media_type,created_at&expires_at=gt.${java.net.URLEncoder.encode(java.time.Instant.now().toString(), "UTF-8")}&order=created_at.desc&limit=100").map { rows ->
            (0 until rows.length()).mapNotNull { index -> rows.optJSONObject(index)?.let { row ->
                RemoteStory(row.optString("id"), row.optString("user_id"), row.optString("media_url"), row.optString("media_type"), row.optString("created_at"))
            } }
        }

    private val settingsAdapter by lazy {
        Moshi.Builder().add(KotlinJsonAdapterFactory()).build().adapter(AccountSettingsState::class.java)
    }

    suspend fun translateMessages(
        messages: List<Pair<String, String>>,
        targetLanguage: String,
        force: Boolean = false
    ): Result<Map<String, String>> {
        if (messages.isEmpty()) return Result.success(emptyMap())
        val payload = JSONObject()
            .put("target_language", targetLanguage)
            .put("force", force)
            .put("messages", org.json.JSONArray().apply {
                messages.forEach { (id, text) ->
                    put(JSONObject().put("message_id", id).put("text", text))
                }
            })
        return SupabaseClient.invokeFunction("translate-messages", payload).mapCatching { response ->
            val translations = JSONObject(response).getJSONArray("translations")
            buildMap {
                for (index in 0 until translations.length()) {
                    val item = translations.getJSONObject(index)
                    put(item.getString("message_id"), item.getString("translated_text"))
                }
            }
        }
    }

    suspend fun fetchMyFollowGraph(): Result<FollowGraph> =
        SupabaseClient.rpcObject("get_my_follow_graph").mapCatching { result ->
            fun readIds(key: String) = result.getJSONArray(key).let { array ->
                (0 until array.length()).map { array.getString(it) }.toSet()
            }
            FollowGraph(readIds("following"), readIds("followers"))
        }

    suspend fun setMyFollow(targetId: String, shouldFollow: Boolean): Result<FollowStatus> =
        SupabaseClient.rpcObject(
            "set_my_follow",
            JSONObject().put("p_target_id", targetId).put("p_following", shouldFollow)
        ).map { result ->
            FollowStatus(
                isFollowing = result.optBoolean("is_following"),
                followsMe = result.optBoolean("follows_me"),
                isMutual = result.optBoolean("is_mutual")
            )
        }

    suspend fun verifyMutualFollow(targetId: String): Result<Boolean> =
        SupabaseClient.rpc("are_mutual_followers", JSONObject().put("p_target_id", targetId))
            .mapCatching { it.trim().toBooleanStrict() }


    suspend fun syncProfile(
        id: String,
        username: String,
        fullName: String,
        email: String,
        avatarUrl: String,
        bio: String,
        deviceId: String,
        followers: Long,
        following: Long,
        posts: Long,
        appliedFollowerVer: Int
    ): Result<RemoteProfile> = syncProfile(
        User(
            id = id, email = email, fullName = fullName, username = username, bio = bio,
            avatarUrl = avatarUrl, isVerified = appliedFollowerVer == 1,
            rawFollowers = followers, rawFollowing = following, rawPosts = posts
        ),
        deviceId,
        appliedFollowerVer
    )

    // ---------- public reads ----------
    suspend fun fetchConfig(): RemoteConfig? =
        SupabaseClient.select("app_config", "id=eq.1&select=*").getOrNull()?.optJSONObject(0)?.let {
            RemoteConfig(
                latestVersionCode = it.optInt("latest_version_code"),
                minRequiredVersion = it.optInt("min_required_version", 1),
                forceUpdate = it.optBoolean("force_update") || it.optInt("min_required_version", 1) > 1,
                apkDownloadUrl = it.optString("update_url").ifBlank { it.optString("apk_download_url") },
                updateMessage = it.optString("update_message"),
                maintenanceMode = it.optBoolean("maintenance_mode"),
                maintenanceMessage = it.optString("maintenance_message"),
                badWords = it.optString("bad_words"),
                callingMode = it.optString("calling_mode", "WEBRTC"),
                agoraAppId = it.optString("agora_app_id")
            )
        }

    suspend fun fetchLatestBroadcast(): Broadcast? =
        SupabaseClient.select("broadcasts", "select=id,title,message&order=id.desc&limit=1")
            .getOrNull()?.optJSONObject(0)?.let {
                Broadcast(it.optLong("id"), it.optString("title"), it.optString("message"))
            }

    suspend fun fetchReels(limit: Int = 100): Result<List<RemoteReel>> =
        SupabaseClient.select("reels", "select=*&order=created_at.desc&limit=$limit").map { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.toReel() }
        }

    suspend fun fetchProfiles(limit: Int = 200): Result<List<RemoteProfile>> =
        SupabaseClient.select(
            "profiles",
            "select=id,username,full_name,avatar_url,bio,followers_count,following_count,posts_count,is_verified,is_gold_vip,is_pro&order=last_seen.desc&limit=$limit"
        ).map { it.toProfiles() }

    // ---------- per-user ----------
    /** Registers/refreshes my profile + presence. Returns the server's authoritative flags (ban, pro, badges, follower command). */
    suspend fun syncProfile(u: User, deviceId: String, appliedFollowerVer: Int): Result<RemoteProfile> =
        SupabaseClient.rpcObject("sync_profile", JSONObject().apply {
            put("p_id", u.id)
            put("p_username", u.username)
            put("p_full_name", u.fullName)
            put("p_email", u.email)
            put("p_avatar_url", u.avatarUrl)
            put("p_bio", u.bio)
            put("p_device_id", deviceId)
            put("p_followers", u.rawFollowers)
            put("p_following", u.rawFollowing)
            put("p_posts", u.rawPosts)
            put("p_applied_ver", appliedFollowerVer)
        }).map { it.toProfile() }

    suspend fun fetchMySettings(): Result<AccountSettingsState> =
        SupabaseClient.rpc("get_my_settings").mapCatching { json ->
            if (json.isBlank() || json == "null") AccountSettingsState()
            else settingsAdapter.fromJson(json)
                ?: throw IllegalStateException("Supabase returned invalid account settings")
        }

    suspend fun saveMySettings(settings: AccountSettingsState): Result<Unit> =
        runCatching { JSONObject(settingsAdapter.toJson(settings)) }
            .fold(
                onSuccess = { SupabaseClient.rpc("save_my_settings", JSONObject().put("p_settings", it)).map { Unit } },
                onFailure = { Result.failure(it) }
            )

    suspend fun viewReel(reelId: String) {
        SupabaseClient.rpc("increment_reel_view", JSONObject().put("p_reel_id", reelId.removePrefix("cl_")))
    }

    suspend fun reportMessage(reporterId: String, reportedUserId: String, messageId: String, text: String, reason: String) =
        SupabaseClient.rpc("report_message", JSONObject().apply {
            put("p_reporter_id", reporterId); put("p_reported_user_id", reportedUserId)
            put("p_message_id", messageId); put("p_message_text", text); put("p_reason", reason)
        })

    // ---------- admin (token checked server-side) ----------
    private fun t(token: String, block: JSONObject.() -> Unit = {}) = JSONObject().put("p_token", token).apply(block)

    suspend fun verifyAdmin(): Boolean =
        SupabaseClient.rpc("verify_admin", JSONObject()).getOrNull()?.trim() == "true"

    suspend fun adminStats(token: String): Result<AdminStats> =
        SupabaseClient.rpcObject("admin_stats", t(token)).map {
            AdminStats(it.optLong("total_users"), it.optLong("new_today"), it.optLong("online_now"),
                it.optLong("banned"), it.optLong("reels"), it.optLong("open_reports"))
        }

    suspend fun adminUsers(token: String, search: String, onlineOnly: Boolean): Result<List<RemoteProfile>> =
        SupabaseClient.rpcArray("admin_list_users", t(token) {
            put("p_search", search); put("p_online_only", onlineOnly); put("p_limit", 150)
        }).map { it.toProfiles() }

    suspend fun adminSetBan(token: String, userId: String, banned: Boolean, reason: String, blockDevice: Boolean) =
        SupabaseClient.rpc("admin_set_ban", t(token) {
            put("p_user_id", userId); put("p_banned", banned); put("p_reason", reason); put("p_block_device", blockDevice)
        })

    suspend fun adminSetFlags(token: String, userId: String, pro: Boolean?, verified: Boolean?, gold: Boolean?) =
        SupabaseClient.rpc("admin_set_flags", t(token) {
            put("p_user_id", userId)
            pro?.let { put("p_is_pro", it) }; verified?.let { put("p_is_verified", it) }; gold?.let { put("p_is_gold_vip", it) }
        })

    suspend fun adminBoostFollowers(token: String, userId: String, value: Long, set: Boolean) =
        SupabaseClient.rpc("admin_boost_followers", t(token) {
            put("p_user_id", userId); put("p_value", value); put("p_mode", if (set) "set" else "add")
        })

    suspend fun adminBoostReels(token: String, userId: String?, reelId: String?, likes: Long, views: Long, set: Boolean) =
        SupabaseClient.rpc("admin_boost_reels", t(token) {
            userId?.let { put("p_user_id", it) }; reelId?.let { put("p_reel_id", it.removePrefix("cl_")) }
            put("p_likes", likes); put("p_views", views); put("p_mode", if (set) "set" else "add")
        })

    suspend fun adminAddReel(token: String, authorId: String, caption: String, videoUrl: String, thumb: String,
                             audio: String, likes: Long, views: Long) =
        SupabaseClient.rpc("admin_add_reel", t(token) {
            put("p_author_id", authorId); put("p_caption", caption); put("p_video_url", videoUrl)
            put("p_thumbnail_url", thumb); put("p_audio_title", audio); put("p_likes", likes); put("p_views", views)
        })

    suspend fun adminDeleteReel(token: String, reelId: String) =
        SupabaseClient.rpc("admin_delete_reel", t(token) { put("p_reel_id", reelId.removePrefix("cl_")) })

    suspend fun adminPostBroadcast(token: String, title: String, message: String, hours: Int) =
        SupabaseClient.rpc("admin_post_broadcast", t(token) {
            put("p_title", title); put("p_message", message); put("p_expire_hours", hours)
        })

    suspend fun adminClearBroadcasts(token: String) = SupabaseClient.rpc("admin_clear_broadcasts", t(token))

    suspend fun adminUpdateConfig(token: String, c: RemoteConfig) =
        SupabaseClient.rpc("admin_update_config", t(token) {
            put("p_latest_version_code", c.latestVersionCode); put("p_force_update", c.forceUpdate)
            put("p_apk_download_url", c.apkDownloadUrl); put("p_update_message", c.updateMessage)
            put("p_maintenance_mode", c.maintenanceMode); put("p_maintenance_message", c.maintenanceMessage)
            put("p_bad_words", c.badWords)
        })

    suspend fun adminUpdateCallingConfig(token: String, mode: String, agoraAppId: String) =
        SupabaseClient.rpc("admin_update_calling_config", t(token) {
            put("p_calling_mode", mode)
            put("p_agora_app_id", agoraAppId)
        })

    suspend fun adminReports(token: String): Result<List<ReportItem>> =
        SupabaseClient.rpcArray("admin_list_reports", t(token)).map { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
                ReportItem(it.optLong("id"), it.optString("reporter_id"), it.optString("reported_user_id"),
                    it.optString("message_text"), it.optString("reason"), it.optString("status"))
            }
        }

    suspend fun adminResolveReport(token: String, id: Long, banUser: Boolean) =
        SupabaseClient.rpc("admin_resolve_report", t(token) { put("p_id", id); put("p_ban_user", banUser) })
}
