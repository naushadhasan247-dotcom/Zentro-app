package com.example.data.repository

import com.example.data.local.ZentroDao
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

class ZentroRepository(private val dao: ZentroDao) {

    suspend fun getOrCreateUser(email: String, fullName: String? = null): User {
        val normalized = email.trim().lowercase()
        // Strict VIP Check
        if (normalized == User.VIP_EMAIL.lowercase()) {
            val vipProfile = User.createProfile(User.VIP_EMAIL)
            dao.insertUser(vipProfile)
            return vipProfile
        }

        // Standard user
        val standardProfile = User.createProfile(email, fullName)
        dao.insertUser(standardProfile)
        return standardProfile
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
        val current = dao.getUserById(userId) ?: dao.findUserByEmail(userId) ?: User.createProfile(User.VIP_EMAIL)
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
            // VIP Admin followers ceiling is hardcoded to 100M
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

    suspend fun seedInitialDataIfEmpty() {
        val firstRun = dao.getUserById("usr_kashish") == null
        // Seed VIP Admin
        val vipAdmin = User.createProfile(User.VIP_EMAIL)
        dao.insertUser(vipAdmin)

        // Demo data is inserted only once. Re-inserting on every launch would undo the user's
        // pin / block / lock / delete changes each time the app restarts.
        if (!firstRun) return

        // Seed Discoverable Users for Search Engine
        val seedUsers = listOf(
            User(
                id = "usr_kashish",
                email = "kashish@nestroflox.com",
                fullName = "Kashish Khan",
                username = "kashish_khan_official",
                bio = "Content Creator • 4K Aesthetic Vibes ✨",
                avatarUrl = "zentro_vip_hero",
                isVerified = true,
                followersDisplay = "2.4M",
                followingDisplay = "142",
                postsDisplay = "128",
                rawFollowers = 2400000L,
                rawFollowing = 142L,
                rawPosts = 128L
            ),
            User(
                id = "usr_zoya",
                email = "zoya@nestroflox.com",
                fullName = "Zoya Mirza",
                username = "zoyamirza",
                bio = "Minimalist dark luxury themes & Silicon Studio 🖤",
                avatarUrl = "zentro_vip_hero",
                isVerified = true,
                followersDisplay = "850K",
                followingDisplay = "95",
                postsDisplay = "84",
                rawFollowers = 850000L,
                rawFollowing = 95L,
                rawPosts = 84L
            ),
            User(
                id = "usr_karan",
                email = "karan@nestroflox.com",
                fullName = "Karan Sharma",
                username = "karan_apex",
                bio = "Late night engineering & 4K realtime matrices ⚡",
                avatarUrl = "zentro_vip_hero",
                isVerified = false,
                followersDisplay = "420K",
                followingDisplay = "210",
                postsDisplay = "45",
                rawFollowers = 420000L,
                rawFollowing = 210L,
                rawPosts = 45L
            ),
            User(
                id = "usr_mohammad",
                email = "mohammad@nestroflox.com",
                fullName = "❤️ मोहम्मद शेख 🫀",
                username = "mohammad_sheikh_4k",
                bio = "4K Mobile Cinematic Creator 📱",
                avatarUrl = "zentro_vip_hero",
                isVerified = true,
                followersDisplay = "1.2M",
                followingDisplay = "88",
                postsDisplay = "210",
                rawFollowers = 1200000L,
                rawFollowing = 88L,
                rawPosts = 210L
            ),
            User(
                id = "usr_shehzadi",
                email = "shehzadi@nestroflox.com",
                fullName = "Shehzadi Reshma",
                username = "shehzadireshma8696634",
                bio = "Live streaming & creative reels daily 🌸",
                avatarUrl = "zentro_chat_bg",
                isVerified = false,
                followersDisplay = "310K",
                followingDisplay = "340",
                postsDisplay = "56",
                rawFollowers = 310000L,
                rawFollowing = 340L,
                rawPosts = 56L
            ),
            User(
                id = "usr_ncc",
                email = "ncc@nestroflox.com",
                fullName = "ツღncc girl",
                username = "ncc_girl_official",
                bio = "NCC Cadet • Patriotic & Fitness Motivation 🇮🇳",
                avatarUrl = "zentro_chat_bg",
                isVerified = false,
                followersDisplay = "180K",
                followingDisplay = "120",
                postsDisplay = "34",
                rawFollowers = 180000L,
                rawFollowing = 120L,
                rawPosts = 34L
            ),
            User(
                id = "usr_qaish",
                email = "qaish@nestroflox.com",
                fullName = "Mr. Qaish",
                username = "mr_qaish_002",
                bio = "Follow back required to unlock chat & calls 🔐",
                avatarUrl = "ic_zentro_logo",
                isVerified = false,
                followersDisplay = "95K",
                followingDisplay = "150",
                postsDisplay = "19",
                rawFollowers = 95000L,
                rawFollowing = 150L,
                rawPosts = 19L
            )
        )
        seedUsers.forEach { dao.insertUser(it) }

        // First launch only: starting follow graph so existing demo chats behave sensibly.
        // Mutual with these four; the VIP follows qaish but qaish has NOT followed back yet.
        if (firstRun) {
            val vip = "vip_admin_naushad"
            listOf("usr_kashish", "usr_shehzadi", "usr_ncc", "usr_mohammad").forEach { other ->
                dao.insertFollow(Follow(followerId = vip, followeeId = other))
                dao.insertFollow(Follow(followerId = other, followeeId = vip))
            }
            dao.insertFollow(Follow(followerId = vip, followeeId = "usr_qaish"))
        }

        // Seed initial Chat sessions matching Screenshots 1 & 3
        val initialChats = listOf(
            ChatSession(
                id = "chat_shehzadi",
                participantName = "shehzadireshma8696634",
                participantHandle = "shehzadireshma8696634",
                participantAvatar = "zentro_chat_bg",
                lastMessage = "Sent 2h ago",
                timestamp = System.currentTimeMillis() - 1000 * 3600 * 2,
                isVerified = false,
                isAntiIntruderLocked = false,
                customPin = "1234",
                wallpaperKey = "neon_studio",
                statusTime = "Sent 2h ago",
                noteBubble = "Mery id pe cb he gys mai msg nhi kar pa rahi ok ..."
            ),
            ChatSession(
                id = "chat_kashish",
                participantName = "Kashish khan",
                participantHandle = "kashish_khan_official",
                participantAvatar = "zentro_vip_hero",
                lastMessage = "Sent Tuesday",
                timestamp = System.currentTimeMillis() - 1000 * 3600 * 24 * 2,
                isVerified = false,
                isAntiIntruderLocked = false,
                customPin = "1234",
                wallpaperKey = "neon_studio",
                statusTime = "Sent Tuesday"
            ),
            ChatSession(
                id = "chat_mr_qaish",
                participantName = "mr_qaish_002",
                participantHandle = "mr_qaish_002",
                participantAvatar = "ic_zentro_logo",
                lastMessage = "Follow back required to unlock chat & calls",
                timestamp = System.currentTimeMillis() - 1000 * 3600 * 24 * 3,
                isVerified = false,
                isFollowing = true,
                isFollowedBack = false, // One-Way Follow: Locked until Follow Back!
                isAntiIntruderLocked = false,
                customPin = "1234",
                wallpaperKey = "obsidian_matrix",
                statusTime = "Seen Tuesday"
            ),
            ChatSession(
                id = "chat_ncc_girl",
                participantName = "ツღncc girl",
                participantHandle = "ncc_girl_official",
                participantAvatar = "zentro_chat_bg",
                lastMessage = "Active 28m ago",
                timestamp = System.currentTimeMillis() - 1000 * 60 * 28,
                isVerified = false,
                isAntiIntruderLocked = false,
                customPin = "1234",
                wallpaperKey = "neon_studio",
                statusTime = "Active 28m ago"
            ),
            ChatSession(
                id = "chat_mohammad_sheikh",
                participantName = "❤️ मोहम्मद शेख 🫀",
                participantHandle = "mohammad_sheikh_4k",
                participantAvatar = "zentro_vip_hero",
                lastMessage = "Active now",
                timestamp = System.currentTimeMillis() - 1000 * 60 * 2,
                isVerified = true,
                isAntiIntruderLocked = false,
                customPin = "1234",
                wallpaperKey = "neon_studio",
                statusTime = "Active now"
            ),
            ChatSession(
                id = "chat_gemini_ai",
                participantName = "Google Gemini AI",
                participantHandle = "@gemini_flash_ai",
                participantAvatar = "ic_zentro_logo",
                lastMessage = "✨ Gemini 3.5 Flash online. Ask me anything, generate captions, or analyze 4K content.",
                timestamp = System.currentTimeMillis(),
                isVerified = true,
                isAntiIntruderLocked = false,
                customPin = "1234",
                wallpaperKey = "obsidian_matrix",
                unreadCount = 1,
                statusTime = "Online • Gemini Active",
                isPinned = true
            ),
            ChatSession(
                id = "chat_naushad_vip",
                participantName = "MD Naushad Alam",
                participantHandle = "@noushadalam5507",
                participantAvatar = "zentro_vip_hero",
                lastMessage = "4K Studio Engine with 120Hz pipeline ready for deployment.",
                timestamp = System.currentTimeMillis() - 1000 * 60 * 5,
                isVerified = true,
                isAntiIntruderLocked = true,
                customPin = "1234",
                wallpaperKey = "neon_studio",
                unreadCount = 2,
                statusTime = "Active now"
            ),
            ChatSession(
                id = "chat_faceswap_ai",
                participantName = "AI Face-Swap Studio",
                participantHandle = "@faceswap_ai_studio",
                participantAvatar = "ic_zentro_logo",
                lastMessage = "✨ 4K Video Face-Swap engine ready! Pick a template to render your face in cinematic video.",
                timestamp = System.currentTimeMillis() - 1000 * 60 * 30,
                isVerified = true,
                isAntiIntruderLocked = false,
                customPin = "1234",
                wallpaperKey = "obsidian_matrix",
                unreadCount = 0,
                statusTime = "Online"
            )
        )
        dao.insertChatSessions(initialChats)

        // Seed initial messages for Naushad VIP chat
        val vipMessages = listOf(
            ChatMessage(
                id = "m1",
                sessionId = "chat_naushad_vip",
                senderId = "vip_admin_naushad",
                senderName = "MD Naushad Alam",
                content = "Welcome to Zentro. Dual-layer Voice & PIN anti-intruder protection is active.",
                timestamp = System.currentTimeMillis() - 1000 * 60 * 15,
                isFromMe = false
            ),
            ChatMessage(
                id = "m2",
                sessionId = "chat_naushad_vip",
                senderId = "me",
                senderName = "You",
                content = "The 120Hz refresh and 60FPS reels scroll feel ultra smooth!",
                timestamp = System.currentTimeMillis() - 1000 * 60 * 10,
                isFromMe = true
            ),
            ChatMessage(
                id = "m3",
                sessionId = "chat_naushad_vip",
                senderId = "vip_admin_naushad",
                senderName = "MD Naushad Alam",
                content = "Try saying 'chat lock' or 'emergency hide' to instantly camouflage this screen with the privacy shield.",
                timestamp = System.currentTimeMillis() - 1000 * 60 * 5,
                isFromMe = false
            )
        )
        vipMessages.forEach { dao.insertChatMessage(it) }

        // Seed initial Reels
        val initialReels = listOf(
            Reel(
                id = "reel_1",
                authorName = "MD Naushad Alam",
                authorHandle = "@noushadalam5507",
                authorAvatar = "zentro_vip_hero",
                isAuthorVerified = true,
                caption = "Raw 4K HDR Camera Engine test on Zentro! 🎥 Say 'reel upar karo' or 'scroll up' to auto-advance.",
                audioTitle = "Zentro Studio Audio • Cyber Bass 120Hz (Original Mix)",
                mediaDrawable = "zentro_vip_hero",
                likesCount = 8_420_000L,
                commentsCount = 142_300L,
                sharesCount = 680_000L,
                resolutionLabel = "4K UHD • 60FPS",
                isLiked = true
            ),
            Reel(
                id = "reel_2",
                authorName = "AI Face-Swap Studio",
                authorHandle = "@faceswap_ai_studio",
                authorAvatar = "ic_zentro_logo",
                isAuthorVerified = true,
                caption = "4K Neural Video Face-Swap engine running on Cloud Tensor GPUs! ✨ Watch Rewarded Ads to earn free render credits. #FaceSwap4K #Nestroflox",
                audioTitle = "Ambient Synthwave 4K • Studio Master",
                mediaDrawable = "zentro_chat_bg",
                likesCount = 4_190_000L,
                commentsCount = 89_200L,
                sharesCount = 310_000L,
                resolutionLabel = "4K UHD • 60FPS",
                isLiked = false
            ),
            Reel(
                id = "reel_3",
                authorName = "Elena Vance",
                authorHandle = "@elena_vance_cinemas",
                authorAvatar = "zentro_chat_bg",
                isAuthorVerified = true,
                caption = "35mm Vintage Anamorphic Lens test in Tokyo night lights. Say 'scroll down' or 'reel neeche karo' to return.",
                audioTitle = "Tokyo Midnight Drift • Lo-Fi 4K",
                mediaDrawable = "zentro_vip_hero",
                likesCount = 1_870_000L,
                commentsCount = 23_100L,
                sharesCount = 94_000L,
                resolutionLabel = "4K UHD • 60FPS",
                isLiked = false
            )
        )
        dao.insertReels(initialReels)

        // Seed initial Stories
        val initialStories = listOf(
            Story(
                id = "story_vip",
                authorName = "MD Naushad",
                authorAvatar = "zentro_vip_hero",
                isVerified = true,
                isVipAdmin = true,
                mediaDrawable = "zentro_vip_hero",
                filterName = "Teal & Orange Cinema",
                hasUnseen = true,
                rotationAngle = 0f
            ),
            Story(
                id = "story_faceswap",
                authorName = "AI Face-Swap",
                authorAvatar = "ic_zentro_logo",
                isVerified = true,
                isVipAdmin = false,
                mediaDrawable = "zentro_chat_bg",
                filterName = "Cyberpunk Neon",
                hasUnseen = true,
                rotationAngle = 45f
            ),
            Story(
                id = "story_elena",
                authorName = "Elena V.",
                authorAvatar = "zentro_chat_bg",
                isVerified = true,
                isVipAdmin = false,
                mediaDrawable = "zentro_vip_hero",
                filterName = "35mm Film Grain",
                hasUnseen = true,
                rotationAngle = 90f
            )
        )
        dao.insertStories(initialStories)
    }
}
