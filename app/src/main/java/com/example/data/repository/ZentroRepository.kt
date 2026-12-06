package com.example.data.repository

import com.example.data.local.ZentroDao
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

class ZentroRepository(private val dao: ZentroDao) {

    /** [verified] is true only after Supabase has confirmed the Google account; admin rights depend on it. */
    suspend fun getOrCreateUser(
        email: String,
        fullName: String? = null,
        verified: Boolean = false,
        authId: String? = null,
        avatarUrl: String = ""
    ): User {
        val normalized = email.trim().lowercase()
        val fresh = User.createProfile(normalized, fullName, verified, avatarUrl, authId)
        dao.getUserById(fresh.id)?.let { existing ->
            return existing.copy(
                email = normalized,
                fullName = fullName?.takeIf { it.isNotBlank() } ?: existing.fullName,
                avatarUrl = avatarUrl.ifBlank { existing.avatarUrl },
                isVipAdmin = fresh.isVipAdmin
            ).also { dao.updateUser(it) }
        }
        dao.findUserByEmail(normalized)?.takeIf { it.id == fresh.id }?.let { return it }
        val user = fresh
        dao.insertUser(user)
        return user
    }

    suspend fun registerUserWithMobile(
        mobileNumber: String,
        password: String,
        displayName: String,
        deviceId: String,
        securityQuestion: String = "",
        securityAnswer: String = ""
    ): Result<User> {
        val cleanPhone = mobileNumber.trim().replace("[^0-9+]".toRegex(), "")
        if (cleanPhone.length < 10) {
            return Result.failure(Exception("मान्य 10-अंकीय मोबाइल नंबर दर्ज करें (Valid 10-digit mobile required)"))
        }
        if (password.length < 6) {
            return Result.failure(Exception("पासवर्ड कम से कम 6 अक्षरों का होना चाहिए"))
        }

        // 1. Hardware ID limit validation (Max 2 accounts per physical device)
        if (deviceId.isNotEmpty()) {
            val deviceCount = dao.getAccountCountForDevice(deviceId)
            if (deviceCount >= 2) {
                return Result.failure(Exception("इस डिवाइस पर अधिकतम 2 खाते बन चुके हैं (Hardware Limit Reached: Max 2 Accounts)"))
            }
        }

        // 2. Check if mobile number is already registered
        val existingUser = dao.getUserByMobile(cleanPhone)
        if (existingUser != null) {
            return Result.failure(Exception("मोबाइल नंबर '$cleanPhone' पहले से पंजीकृत है! कृपया लॉगिन करें।"))
        }

        // 3. Create and persist user entity using Mobile Number as unique user ID
        val newUser = User.createMobileProfile(
            mobileNumber = cleanPhone,
            fullName = displayName.ifEmpty { "User ${cleanPhone.takeLast(4)}" },
            passwordHash = password,
            deviceId = deviceId,
            securityQuestion = securityQuestion,
            securityAnswer = securityAnswer
        )
        dao.insertUser(newUser)
        return Result.success(newUser)
    }

    suspend fun loginWithMobile(mobileNumber: String, password: String): Result<User> {
        val cleanPhone = mobileNumber.trim().replace("[^0-9+]".toRegex(), "")
        val user = dao.getUserByMobile(cleanPhone)
            ?: return Result.failure(Exception("मोबाइल नंबर '$cleanPhone' नहीं मिला। कृपया पहले नया खाता बनाएं।"))
        if (user.isVipAdmin) return Result.failure(Exception("Admin खाता सिर्फ़ Google Sign-In से खुलेगा"))

        if (user.passwordHash.isNotEmpty() && user.passwordHash != password) {
            return Result.failure(Exception("गलत पासवर्ड! कृपया सही पासवर्ड दर्ज करें।"))
        }

        return Result.success(user)
    }

    suspend fun resetPasswordWithMobile(
        mobileNumber: String,
        answer: String,
        newPassword: String
    ): Result<User> {
        val cleanPhone = mobileNumber.trim().replace("[^0-9+]".toRegex(), "")
        val user = dao.getUserByMobile(cleanPhone)
            ?: return Result.failure(Exception("मोबाइल नंबर '$cleanPhone' नहीं मिला।"))
        if (user.isVipAdmin) return Result.failure(Exception("Admin खाता सिर्फ़ Google Sign-In से खुलेगा"))

        if (user.securityAnswer.isNotEmpty() && !user.securityAnswer.trim().equals(answer.trim(), ignoreCase = true)) {
            return Result.failure(Exception("सुरक्षा प्रश्न का उत्तर सही नहीं है! पुनः प्रयास करें।"))
        }

        if (newPassword.length < 6) {
            return Result.failure(Exception("नया पासवर्ड कम से कम 6 अक्षरों का होना चाहिए"))
        }

        val updated = user.copy(passwordHash = newPassword)
        dao.updateUser(updated)
        return Result.success(updated)
    }

    suspend fun registerUserWithUsername(
        username: String,
        password: String,
        displayName: String,
        deviceId: String,
        securityQuestion: String,
        securityAnswer: String
    ): Result<User> {
        val cleanUser = username.trim().lowercase().replace(" ", "_")
        if (cleanUser.length < 3) {
            return Result.failure(Exception("यूजरनेम कम से कम 3 अक्षरों का होना चाहिए"))
        }
        if (password.length < 6) {
            return Result.failure(Exception("पासवर्ड कम से कम 6 अक्षरों का होना चाहिए"))
        }

        // 1. Device limit validation (Max 2 accounts per physical device)
        if (deviceId.isNotEmpty()) {
            val deviceCount = dao.getAccountCountForDevice(deviceId)
            if (deviceCount >= 2) {
                return Result.failure(Exception("इस डिवाइस पर अधिकतम 2 खाते बन चुके हैं (Hardware Limit Reached: Max 2 Accounts)"))
            }
        }

        // 2. Check if username is already taken
        val existingUser = dao.getUserByUsername(cleanUser)
        if (existingUser != null) {
            return Result.failure(Exception("यूजरनेम '@$cleanUser' पहले से मौजूद है! कृपया कोई दूसरा यूजरनेम चुनें।"))
        }

        // 3. Create and persist user entity
        val newUser = User.createUsernameProfile(
            username = cleanUser,
            fullName = displayName.ifEmpty { cleanUser },
            passwordHash = password,
            deviceId = deviceId,
            securityQuestion = securityQuestion,
            securityAnswer = securityAnswer
        )
        dao.insertUser(newUser)
        return Result.success(newUser)
    }

    suspend fun loginWithUsername(username: String, password: String): Result<User> {
        val cleanUser = username.trim().lowercase().replace(" ", "_")
        val user = dao.getUserByUsername(cleanUser)
            ?: return Result.failure(Exception("यूजरनेम '@$cleanUser' नहीं मिला। कृपया पहले नया खाता बनाएं।"))
        if (user.isVipAdmin) return Result.failure(Exception("Admin खाता सिर्फ़ Google Sign-In से खुलेगा"))

        if (user.passwordHash.isNotEmpty() && user.passwordHash != password) {
            return Result.failure(Exception("गलत पासवर्ड! कृपया सही पासवर्ड दर्ज करें।"))
        }

        return Result.success(user)
    }

    suspend fun resetPasswordWithSecurityAnswer(
        username: String,
        answer: String,
        newPassword: String
    ): Result<User> {
        val cleanUser = username.trim().lowercase().replace(" ", "_")
        val user = dao.getUserByUsername(cleanUser)
            ?: return Result.failure(Exception("यूजरनेम '@$cleanUser' नहीं मिला।"))
        if (user.isVipAdmin) return Result.failure(Exception("Admin खाता सिर्फ़ Google Sign-In से खुलेगा"))

        if (!user.securityAnswer.trim().equals(answer.trim(), ignoreCase = true)) {
            return Result.failure(Exception("सुरक्षा प्रश्न का उत्तर सही नहीं है! पुनः प्रयास करें।"))
        }

        if (newPassword.length < 6) {
            return Result.failure(Exception("नया पासवर्ड कम से कम 6 अक्षरों का होना चाहिए"))
        }

        val updated = user.copy(passwordHash = newPassword)
        dao.updateUser(updated)
        return Result.success(updated)
    }

    suspend fun getDeviceAccountCount(deviceId: String): Int {
        if (deviceId.isEmpty()) return 0
        return dao.getAccountCountForDevice(deviceId)
    }

    suspend fun findUserByUsername(username: String): User? {
        return dao.getUserByUsername(username.trim().lowercase().replace(" ", "_"))
    }

    suspend fun updateUser(user: User) = dao.updateUser(user)

    suspend fun updateUserProfile(userId: String, newName: String, newUsername: String, newBio: String): User {
        val current = dao.getUserById(userId)
            ?: dao.findUserByEmail(userId)
            ?: throw IllegalStateException("Authenticated profile not found")
        val cleanUser = newUsername.trim().lowercase().removePrefix("@").replace(" ", "_").ifEmpty { "creator" }
        val cleanName = newName.trim().ifEmpty { cleanUser }
        val updated = current.copy(
            fullName = cleanName,
            username = cleanUser,
            bio = newBio.trim()
        )
        dao.insertUser(updated)
        dao.updateUser(updated)
        return updated
    }

    suspend fun toggleFollowUser(currentUser: User, targetIsVip: Boolean): User {
        if (currentUser.isVipAdmin) {
            return currentUser
        }
        val newFollowing = if (currentUser.rawFollowing == 0L) 1L else 0L
        val updated = currentUser.copy(
            rawFollowing = newFollowing,
            followingDisplay = newFollowing.toString()
        )
        dao.updateUser(updated)
        return updated
    }

    // ------------------------------------------------------------------ follow graph

    data class FollowResult(val nowFollowing: Boolean, val me: User?, val target: User?)

    fun followingIds(userId: String): Flow<List<String>> = dao.getFollowingIds(userId)
    fun followerIds(userId: String): Flow<List<String>> = dao.getFollowerIds(userId)
    fun followersOf(userId: String): Flow<List<User>> = dao.getFollowers(userId)
    fun followingOf(userId: String): Flow<List<User>> = dao.getFollowing(userId)

    /** Follow if not following, unfollow if already following. Keeps both users' counters in sync. */
    suspend fun toggleFollowEdge(meId: String, targetId: String): FollowResult {
        if (meId == targetId) return FollowResult(false, null, null)
        val nowFollowing = if (dao.followExists(meId, targetId) > 0) {
            dao.deleteFollow(meId, targetId)
            false
        } else {
            dao.insertFollow(Follow(followerId = meId, followeeId = targetId))
            true
        }
        val delta = if (nowFollowing) 1L else -1L
        val me = dao.getUserById(meId)?.let { if (it.isVipAdmin) it else bumpCounts(it, followingDelta = delta) }
        val target = dao.getUserById(targetId)?.let { if (it.isVipAdmin) it else bumpCounts(it, followersDelta = delta) }
        return FollowResult(nowFollowing, me, target)
    }

    private suspend fun bumpCounts(u: User, followersDelta: Long = 0L, followingDelta: Long = 0L): User {
        val followers = (u.rawFollowers + followersDelta).coerceAtLeast(0L)
        val following = (u.rawFollowing + followingDelta).coerceAtLeast(0L)
        val updated = u.copy(
            rawFollowers = followers,
            rawFollowing = following,
            followersDisplay = User.formatFollowers(followers),
            followingDisplay = following.toString()
        )
        dao.updateUser(updated)
        return updated
    }

    fun searchUsers(query: String): Flow<List<User>> = dao.searchUsers(query)

    fun getAllUsers(): Flow<List<User>> = dao.getAllUsers()

    fun getAllChatSessions(): Flow<List<ChatSession>> = dao.getAllChatSessions()

    suspend fun getChatSessionById(id: String): ChatSession? = dao.getChatSessionById(id)

    suspend fun updateChatSession(session: ChatSession) = dao.updateChatSession(session)

    fun getMessagesForSession(sessionId: String): Flow<List<ChatMessage>> = dao.getMessagesForSession(sessionId)

    suspend fun unsendMessage(messageId: String) {
        dao.deleteChatMessage(messageId)
    }

    suspend fun sendMessage(sessionId: String, content: String, isFromMe: Boolean = true) {
        val msg = ChatMessage(
            id = "msg_${System.currentTimeMillis()}_${(100..999).random()}",
            sessionId = sessionId,
            senderId = if (isFromMe) "me" else "peer",
            senderName = if (isFromMe) "You" else "Peer",
            content = content,
            timestamp = System.currentTimeMillis(),
            isFromMe = isFromMe
        )
        dao.insertChatMessage(msg)
        if (isFromMe && com.example.data.remote.SupabaseClient.currentAccessToken != null) {
            if (sessionId.matches(Regex("[0-9a-fA-F-]{36}"))) {
                com.example.data.remote.SupabaseClient.insert(
                    "chat_messages",
                    org.json.JSONObject().apply {
                        put("conversation_id", sessionId)
                        put("sender_id", com.example.data.remote.SupabaseClient.currentUserId ?: "me")
                        put("body", content)
                        put("message_type", "text")
                    }
                )
            }
        }
        dao.getChatSessionById(sessionId)?.let { session ->
            dao.updateChatSession(
                session.copy(
                    lastMessage = content,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun getAllReels(): Flow<List<Reel>> = dao.getAllReels()

    suspend fun getUserById(id: String): User? = dao.getUserById(id)
    suspend fun insertUser(user: User) = dao.insertUser(user)

    /** Mirrors Supabase reels into Room (ids prefixed "cl_"); keeps my local like/save state, drops reels deleted in the cloud. */
    suspend fun upsertCloudReels(remote: List<com.example.data.remote.RemoteReel>) {
        val existing = dao.getAllReels().first().associateBy { it.id }
        val mapped = remote.map { r ->
            val old = existing["cl_${r.id}"]
            Reel(
                id = "cl_${r.id}", authorName = r.authorName, authorHandle = r.authorHandle, authorAvatar = "",
                isAuthorVerified = r.authorVerified, caption = r.caption, audioTitle = r.audioTitle,
                mediaDrawable = r.displayUrl, likesCount = r.likes, commentsCount = r.comments, sharesCount = r.shares,
                isLiked = old?.isLiked == true, isSaved = old?.isSaved == true, timestamp = r.createdAtMs,
                videoUrl = r.videoUrl, viewsCount = r.views
            )
        }
        dao.insertReels(mapped)
        val keep = mapped.map { it.id }.toSet()
        existing.values.filter { it.id.startsWith("cl_") && it.id !in keep }.forEach { dao.deleteReel(it.id) }
    }

    suspend fun toggleLikeReel(reel: Reel): Reel {
        val isNowLiked = !reel.isLiked
        val updatedCount = if (isNowLiked) reel.likesCount + 1 else reel.likesCount - 1
        val updated = reel.copy(
            isLiked = isNowLiked,
            likesCount = maxOf(0L, updatedCount)
        )
        dao.updateReel(updated)
        return updated
    }

    fun getAllStories(): Flow<List<Story>> = dao.getAllStories()

    suspend fun blockChat(sessionId: String) {
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(it.copy(isBlocked = true))
        }
    }

    /** Really removes the chat and all its messages. */
    suspend fun deleteChat(sessionId: String) {
        dao.deleteMessagesForSession(sessionId)
        dao.deleteChatSession(sessionId)
    }

    /** Deletes only the messages; the chat stays in the list. */
    suspend fun clearChat(sessionId: String) {
        dao.deleteMessagesForSession(sessionId)
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(it.copy(lastMessage = "", unreadCount = 0))
        }
    }

    suspend fun unblockChat(sessionId: String) {
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(it.copy(isBlocked = false))
        }
    }

    suspend fun toggleMuteChat(sessionId: String) {
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(it.copy(isMuted = !it.isMuted))
        }
    }

    suspend fun togglePinChat(sessionId: String) {
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(it.copy(isPinned = !it.isPinned))
        }
    }

    suspend fun markChatUnread(sessionId: String) {
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(it.copy(unreadCount = if (it.unreadCount > 0) 0 else 1))
        }
    }

    suspend fun moveToGeneral(sessionId: String) {
        dao.getChatSessionById(sessionId)?.let {
            val newCategory = if (it.category == "General") "Primary" else "General"
            dao.updateChatSession(it.copy(category = newCategory))
        }
    }

    suspend fun toggleChatLock(sessionId: String) {
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(it.copy(isAntiIntruderLocked = !it.isAntiIntruderLocked))
        }
    }

    suspend fun setChatPin(sessionId: String, pin: String) {
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(it.copy(customPin = pin, isAntiIntruderLocked = true))
        }
    }

    suspend fun toggleFollowBack(sessionId: String) {
        dao.getChatSessionById(sessionId)?.let {
            val updated = it.copy(isFollowedBack = !it.isFollowedBack)
            dao.updateChatSession(updated)
        }
    }

    suspend fun setChatWallpaper(
        sessionId: String,
        wallpaperKey: String,
        is3d: Boolean = false,
        customPath: String? = null,
        brightness: Float = 0.45f
    ) {
        dao.getChatSessionById(sessionId)?.let {
            dao.updateChatSession(
                it.copy(
                    wallpaperKey = wallpaperKey,
                    is3dWallpaper = is3d,
                    customWallpaperPath = customPath,
                    wallpaperBrightness = brightness
                )
            )
        }
    }

    suspend fun sendMediaMessage(sessionId: String, mediaUrl: String, content: String = "📷 4K Media Attached") {
        val msg = ChatMessage(
            id = "msg_${System.currentTimeMillis()}_${(100..999).random()}",
            sessionId = sessionId,
            senderId = "me",
            senderName = "You",
            content = content,
            timestamp = System.currentTimeMillis(),
            isFromMe = true,
            mediaUrl = mediaUrl
        )
        dao.insertChatMessage(msg)
        dao.getChatSessionById(sessionId)?.let { session ->
            dao.updateChatSession(session.copy(lastMessage = content, timestamp = System.currentTimeMillis()))
        }
    }

    suspend fun sendVoiceMessage(sessionId: String, durationText: String = "0:12") {
        val msg = ChatMessage(
            id = "msg_${System.currentTimeMillis()}_${(100..999).random()}",
            sessionId = sessionId,
            senderId = "me",
            senderName = "You",
            content = "🎙️ Voice Message ($durationText)",
            timestamp = System.currentTimeMillis(),
            isFromMe = true,
            isVoiceNote = true
        )
        dao.insertChatMessage(msg)
        dao.getChatSessionById(sessionId)?.let { session ->
            dao.updateChatSession(session.copy(lastMessage = "🎙️ Voice Message", timestamp = System.currentTimeMillis()))
        }
    }

    /** Removes the demo rows that older builds inserted. Real data is never matched by these ids. */
    suspend fun purgeDemoData() {
        dao.deleteDemoMessages()
        dao.deleteDemoChats()
        dao.deleteDemoReels()
        dao.deleteDemoStories()
        dao.deleteDemoFollows()
        dao.deleteDemoUsers()
    }
}
