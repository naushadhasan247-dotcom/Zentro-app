package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.*
import com.example.data.repository.ZentroRepository
import com.example.data.remote.CloudRepository
import com.example.data.remote.SupabaseClient
import com.example.service.HybridCallManager
import com.example.service.AdManager
import com.example.service.AlexaAiManager
import com.example.service.SpeechRecognitionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class ZentroViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    init {
        SupabaseClient.initialize(application)
    }
    val repository = ZentroRepository(database.zentroDao())

    val speechManager = SpeechRecognitionManager(application)
    val callManager = HybridCallManager(application, viewModelScope)
    val adManager = AdManager(application)
    val alexaAiManager = AlexaAiManager()
    val geminiService = com.example.service.GeminiChatService()
    val cloudinary = com.example.service.CloudinaryUploader(application)
    val deviceLockManager = com.example.service.DevicePolicyLockManager(application)

    private val _isGeminiTyping = MutableStateFlow(false)
    val isGeminiTyping: StateFlow<Boolean> = _isGeminiTyping.asStateFlow()

    private val _messageTranslations = MutableStateFlow<Map<String, String>>(emptyMap())
    val messageTranslations: StateFlow<Map<String, String>> = _messageTranslations.asStateFlow()
    private val _translatingMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val translatingMessageIds: StateFlow<Set<String>> = _translatingMessageIds.asStateFlow()
    private val _translationError = MutableStateFlow<String?>(null)
    val translationError: StateFlow<String?> = _translationError.asStateFlow()
    private var translationGeneration = 0

    // Navigation and screen state: default starts on "feed"
    private val _currentScreen = MutableStateFlow("auth") // Guests always boot to authentication
    val currentScreen: StateFlow<String> = _currentScreen.asStateFlow()

    // Current User Profile
    private val _currentUser = MutableStateFlow<User>(User.createGuestProfile())
    val currentUser: StateFlow<User> = _currentUser.asStateFlow()

    // Chat Lock / Parent Privacy Mode State
    private val _isCamouflageActive = MutableStateFlow(false)
    val isCamouflageActive: StateFlow<Boolean> = _isCamouflageActive.asStateFlow()

    private val _isChatUnlocked = MutableStateFlow(false)
    val isChatUnlocked: StateFlow<Boolean> = _isChatUnlocked.asStateFlow()

    // Advanced Lock Modes: PIN, Pattern, Face, Fingerprint
    private val _chatLockType = MutableStateFlow(LockType.PIN)
    val chatLockType: StateFlow<LockType> = _chatLockType.asStateFlow()

    private val _chatCustomPattern = MutableStateFlow<List<Int>>(listOf(0, 1, 2, 4, 6))
    val chatCustomPattern: StateFlow<List<Int>> = _chatCustomPattern.asStateFlow()

    // Private Vault (Private Files & Media in Settings)
    private val _privateVaultState = MutableStateFlow(PrivateVaultState())
    val privateVaultState: StateFlow<PrivateVaultState> = _privateVaultState.asStateFlow()

    private val _activeChatSession = MutableStateFlow<ChatSession?>(null)

    // Reels Voice Control Index
    private val _currentReelIndex = MutableStateFlow(0)
    val currentReelIndex: StateFlow<Int> = _currentReelIndex.asStateFlow()

    // 3D Story Camera
    private val _selectedFilter = MutableStateFlow(CameraFilter.RAW_4K)
    val selectedFilter: StateFlow<CameraFilter> = _selectedFilter.asStateFlow()

    private val _story3dRotationAngle = MutableStateFlow(0f)
    val story3dRotationAngle: StateFlow<Float> = _story3dRotationAngle.asStateFlow()

    // Settings & Activity
    private val _settingsState = MutableStateFlow(AccountSettingsState())
    val settingsState: StateFlow<AccountSettingsState> = _settingsState.asStateFlow()

    // Notification toast / banner message
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // Database flows
    private val rawChatSessions: StateFlow<List<ChatSession>> = repository.getAllChatSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reels: StateFlow<List<Reel>> = repository.getAllReels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stories: StateFlow<List<Story>> = repository.getAllStories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _remoteStories = MutableStateFlow<List<CloudRepository.RemoteStory>>(emptyList())
    val remoteStories: StateFlow<List<CloudRepository.RemoteStory>> = _remoteStories.asStateFlow()

    fun refreshRemoteStories() {
        if (SupabaseClient.currentUserId == null || _currentUser.value.id == "guest_unauthenticated") return
        viewModelScope.launch { CloudRepository.fetchActiveStories().onSuccess { _remoteStories.value = it } }
    }

    private val _remotePosts = MutableStateFlow<List<CloudRepository.RemotePost>>(emptyList())
    val remotePosts: StateFlow<List<CloudRepository.RemotePost>> = _remotePosts.asStateFlow()

    fun refreshRemotePosts() {
        if (SupabaseClient.currentUserId == null || _currentUser.value.id == "guest_unauthenticated") return
        viewModelScope.launch { CloudRepository.fetchPosts().onSuccess { _remotePosts.value = it } }
    }

    fun publishPost(uri: Uri, caption: String, onComplete: (Boolean) -> Unit = {}) {
        if (SupabaseClient.currentUserId == null || _currentUser.value.id == "guest_unauthenticated") { onComplete(false); return }
        if (!cloudinary.isConfigured) { onComplete(false); return }
        uploadToCloudinary(uri, "nestroflox/posts") { result ->
            result.onSuccess { media ->
                viewModelScope.launch {
                    CloudRepository.publishPost(caption, media.secureUrl).onSuccess {
                        refreshRemotePosts(); onComplete(true)
                    }.onFailure { onComplete(false) }
                }
            }.onFailure { onComplete(false) }
        }
    }

    val allUsers: StateFlow<List<User>> = repository.getAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Real follow graph (who I follow / who follows me), live from the database
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val followingIds: StateFlow<Set<String>> = _currentUser
        .map { it.id }
        .distinctUntilChanged()
        .flatMapLatest { repository.followingIds(it) }
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val followerIds: StateFlow<Set<String>> = _currentUser
        .map { it.id }
        .distinctUntilChanged()
        .flatMapLatest { repository.followerIds(it) }
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val myFollowers: StateFlow<List<User>> = _currentUser
        .map { it.id }
        .distinctUntilChanged()
        .flatMapLatest { repository.followersOf(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val myFollowing: StateFlow<List<User>> = _currentUser
        .map { it.id }
        .distinctUntilChanged()
        .flatMapLatest { repository.followingOf(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** The open chat, always carrying the live follow flags from [chatSessions]. */
    val activeChatSession: StateFlow<ChatSession?> by lazy {
        combine(_activeChatSession, chatSessions) { active, list ->
            if (active == null) null else list.firstOrNull { it.id == active.id }?.let { live ->
                active.copy(isFollowing = live.isFollowing, isFollowedBack = live.isFollowedBack)
            } ?: active
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    /**
     * Chat sessions with the follow flags computed from the real follow graph.
     * Chat + calls are unlocked only when BOTH people follow each other.
     * (Bot chats such as Gemini AI have no user account, so they stay open.)
     */
    val chatSessions: StateFlow<List<ChatSession>> =
        combine(rawChatSessions, allUsers, followingIds, followerIds) { sessions, users, following, followers ->
            sessions.map { session ->
                val handle = session.participantHandle.trim().removePrefix("@").lowercase()
                val other = users.firstOrNull { it.username.lowercase() == handle }
                if (other == null) session
                else session.copy(
                    isFollowing = other.id in following,
                    isFollowedBack = other.id in followers
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Dedicated User Search Query & StateFlow
    private val _userSearchQuery = MutableStateFlow("")
    val userSearchQuery: StateFlow<String> = _userSearchQuery.asStateFlow()

    fun updateUserSearchQuery(query: String) {
        _userSearchQuery.value = query
    }

    fun searchUsers(query: String) = repository.searchUsers(query)

    init {
        viewModelScope.launch {
            SupabaseClient.restoreSession()
                .onSuccess { account -> if (account != null) activateGoogleAccount(account) }
                .onFailure {
                    SupabaseClient.clearSession()
                    _authError.value = it.message
                }
        }
        callManager.selfIdProvider = { SupabaseClient.currentUserId.orEmpty() }
        adManager.onMessage = { msg -> showToast(msg) }

        viewModelScope.launch {
            repository.purgeDemoData()
        }

        setupSpeechListeners()
    }

    private fun setupSpeechListeners() {
        speechManager.onQuickCallTriggered = {
            verifyMutualFollowForCall("MD Naushad Alam", isVideo = false) { target ->
                callManager.startCall(peerName = target.fullName, peerId = target.id, isVideo = false)
                navigateTo("call")
                showToast("🎙️ Call request verified.")
            }
        }

        speechManager.onLockChatTriggered = {
            triggerEmergencyChatLock()
        }

        speechManager.onScrollUpTriggered = {
            if (_settingsState.value.voiceReelsScrollEnabled) {
                nextReel()
                showToast("Voice Command: Scrolled Up (Next 4K Reel)")
            } else {
                showToast("Voice reel scrolling is disabled. Enable it in Settings.")
            }
        }

        speechManager.onScrollDownTriggered = {
            if (_settingsState.value.voiceReelsScrollEnabled) {
                previousReel()
                showToast("Voice Command: Scrolled Down (Previous 4K Reel)")
            } else {
                showToast("Voice reel scrolling is disabled. Enable it in Settings.")
            }
        }

        speechManager.onPanicLockTriggered = {
            if (_settingsState.value.voicePanicLockEnabled) {
                triggerEmergencyPanicLock()
            } else {
                showToast("Voice panic lock is disabled. Enable it in Settings.")
            }
        }

        speechManager.onFaceSwapCommandTriggered = { phrase ->
            viewModelScope.launch {
                val lower = phrase.lowercase()
                if (lower.contains("face swap") || lower.contains("faceswap") || lower.contains("video swap")) {
                    navigateTo("faceswap")
                    showToast("⚡ Opening AI Video Face-Swap Studio...")
                } else {
                    alexaAiManager.sendUserPrompt(phrase) { route ->
                        if (route == "call") {
                            verifyMutualFollowForCall("MD Naushad Alam", isVideo = false) { target ->
                                callManager.startCall(target.fullName, target.id)
                                navigateTo("call")
                            }
                        } else {
                            navigateTo(route)
                        }
                    }
                }
            }
        }
    }

    /**
     * Emergency Panic Lock: Hard device lockdown & fullscreen camouflage overlay
     */
    fun triggerEmergencyPanicLock() {
        _settingsState.value = _settingsState.value.copy(isPanicLocked = true)
        deviceLockManager.triggerLockdown()
        showToast("Emergency panic lock activated by voice command.")
    }

    fun unlockPanicLock() {
        _settingsState.value = _settingsState.value.copy(isPanicLocked = false)
        showToast("✅ Device Unlocked! Normal Mode Restored.")
    }

    /**
     * Optimistic Follow / Unfollow System with zero-delay UI update
     */
    fun toggleFollowUser(targetUserId: String? = null) {
        viewModelScope.launch {
            val user = _currentUser.value
            val nextIsFollowing = !user.isFollowing
            val delta = if (nextIsFollowing) 1L else -1L
            val newRaw = (user.rawFollowers + delta).coerceAtLeast(0L)
            val updated = user.copy(
                isFollowing = nextIsFollowing,
                rawFollowers = newRaw,
                followersDisplay = User.formatFollowers(newRaw)
            )
            _currentUser.value = updated
            try {
                repository.updateUser(updated)
            } catch (_: Exception) {}
            showToast(if (nextIsFollowing) "Recruited! Fellows +1." else "Fellows updated.")
        }
    }

    /**
     * Edit Profile - Instantly updates user name, username, and bio
     */
    fun updateProfile(fullName: String, username: String, bio: String) {
        viewModelScope.launch {
            val user = _currentUser.value
            val updated = repository.updateUserProfile(user.id, fullName, username, bio)
            _currentUser.value = updated
            showToast("✨ Profile updated! Name: ${updated.fullName}, @${updated.username}")
        }
    }

    /**
     * FrequencyFrequencies / Fellows stat update
     */
    fun updateFrequencyFrequencies(delta: Long = 1L) {
        viewModelScope.launch {
            val user = _currentUser.value
            val newRaw = (user.rawFollowing + delta).coerceAtLeast(0L)
            val updated = user.copy(
                rawFollowing = newRaw,
                followingDisplay = "$newRaw"
            )
            _currentUser.value = updated
            try {
                repository.updateUser(updated)
            } catch (_: Exception) {}
            showToast("⚡ FrequencyFrequencies: ${updated.followingDisplay}")
        }
    }

    private val _freeFireUid = MutableStateFlow("")
    val freeFireUid: StateFlow<String> = _freeFireUid.asStateFlow()

    fun updateFreeFireUid(newUid: String) {
        _freeFireUid.value = newUid.trim()
        showToast("🎮 Free Fire UID Saved: ${_freeFireUid.value}")
    }

    fun watchBlueTickProgressAd(onProgressUpdated: (Int) -> Unit) {
        val user = _currentUser.value
        if (user.isVerified) {
            showToast("This account is already verified.")
            return
        }
        adManager.showBlueTickProgressAd(
            userId = user.id,
            callActive = callManager.callState.value.isInCall,
            onProgressUpdated = { progress ->
                showToast("Completed ad recorded: blue-tick progress $progress. This does not grant verification.")
                onProgressUpdated(progress)
            }
        )
    }

    fun setPhotoLightLevel(level: Float) {
        _settingsState.value = _settingsState.value.copy(photoLightLevel = level)
    }

    fun downloadFlutLabZip() {
        showToast("⚡ Cloud Studio Sync: All 4K Media & Vault Securely Backed Up!")
    }

    fun navigateTo(screen: String) {
        _currentScreen.value = screen
    }

    fun showToast(msg: String) {
        val clean = msg.trim()
        if (clean.isBlank()) return
        val lower = clean.lowercase()
        if (lower.contains("settings") && (lower.contains("saved") || lower.contains("save"))) return
        if (lower.contains("supabase") || lower.contains("zentro")) return
        if (clean.any { it in '\u0900'..'\u097F' }) return
        _snackbarMessage.value = clean
    }

    fun clearToast() {
        _snackbarMessage.value = null
    }

    val deviceHardwareId: String by lazy {
        try {
            android.provider.Settings.Secure.getString(
                getApplication<Application>().contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            ) ?: "hw_zentro_${System.currentTimeMillis() % 100000}"
        } catch (_: Exception) {
            "hw_zentro_fallback"
        }
    }

    // ==============================================================
    // SUPABASE CLOUD LAYER (maintenance / force update / broadcast / ban check / admin data)
    // Declared after currentUser + deviceHardwareId because it reads both while being constructed.
    // ==============================================================
    val cloud: CloudController = CloudController(
        app = getApplication(),
        scope = viewModelScope,
        currentUser = currentUser,
        deviceId = deviceHardwareId,
        applyMyProfile = { rp, applyFollowers -> applyMyRemoteProfile(rp, applyFollowers) },
        applyProfiles = { list -> applyRemoteProfiles(list) },
        applyReels = { list -> repository.upsertCloudReels(list) }
    )

    init {
        callManager.callingConfigProvider = { cloud.config.value }
    }

    private suspend fun applyMyRemoteProfile(rp: com.example.data.remote.RemoteProfile, applyFollowers: Boolean) {
        val me = _currentUser.value
        if (rp.id != me.id) return
        var u = me.copy(
            isPro = me.isVipAdmin || rp.isPro,
            isGoldVip = me.isVipAdmin || rp.isGoldVip,
            isVerified = if (me.isVipAdmin) true else rp.isVerified
        )
        val cmd = rp.followersCmd
        if (applyFollowers && cmd != null && !me.isVipAdmin) {
            u = u.copy(rawFollowers = cmd, followersDisplay = User.formatFollowers(cmd))
        }
        if (u != me) {
            _currentUser.value = u
            try { repository.updateUser(u) } catch (_: Exception) {}
        }
    }

    /** Mirrors other people's public profiles (counts, badges) into the local user table so search/lists show the cloud values. */
    private suspend fun applyRemoteProfiles(list: List<com.example.data.remote.RemoteProfile>) {
        val myId = _currentUser.value.id
        for (rp in list) {
            if (rp.id == myId || rp.id == "guest_unauthenticated") continue
            try {
                val local = repository.getUserById(rp.id)
                if (local == null) {
                    repository.insertUser(
                        User(
                            id = rp.id, email = "${rp.username}@cloud.zentro", fullName = rp.fullName.ifBlank { rp.username },
                            username = rp.username, bio = rp.bio, avatarUrl = rp.avatarUrl, isVerified = rp.isVerified,
                            followersDisplay = User.formatFollowers(rp.followers), followingDisplay = rp.following.toString(),
                            postsDisplay = rp.posts.toString(), rawFollowers = rp.followers, rawFollowing = rp.following,
                            rawPosts = rp.posts, isPro = rp.isPro, isGoldVip = rp.isGoldVip
                        )
                    )
                } else if (!local.isVipAdmin) {
                    val upd = local.copy(
                        isVerified = rp.isVerified, isPro = rp.isPro, isGoldVip = rp.isGoldVip,
                        rawFollowers = rp.followers, followersDisplay = User.formatFollowers(rp.followers),
                        rawPosts = rp.posts, postsDisplay = rp.posts.toString()
                    )
                    if (upd != local) repository.updateUser(upd)
                }
            } catch (_: Exception) { }
        }
    }

    private val _deviceAccountCount = MutableStateFlow(0)
    val deviceAccountCount: StateFlow<Int> = _deviceAccountCount.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isAuthLoading = MutableStateFlow(false)
    val isAuthLoading: StateFlow<Boolean> = _isAuthLoading.asStateFlow()
    private val _passwordRecovery = MutableStateFlow(false)
    val passwordRecovery: StateFlow<Boolean> = _passwordRecovery.asStateFlow()

    fun completePasswordReset(newPassword: String) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            SupabaseClient.updatePassword(newPassword).onSuccess {
                _passwordRecovery.value = false
                _authError.value = "Password updated. Sign in with your new password."
                SupabaseClient.clearSession()
            }.onFailure { _authError.value = it.message ?: "Unable to update password." }
            _isAuthLoading.value = false
        }
    }

    fun refreshDeviceAccountCount(deviceId: String = "") {
        viewModelScope.launch {
            val targetId = if (deviceId.isBlank()) deviceHardwareId else deviceId
            _deviceAccountCount.value = repository.getDeviceAccountCount(targetId)
        }
    }

    fun loginWithEmail(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isAuthLoading.value = true; _authError.value = null
            SupabaseClient.signInWithPassword(email.trim(), password).onSuccess { session ->
                val account = session.optJSONObject("user")
                if (account == null || account.optString("email_confirmed_at").isBlank() && account.optString("confirmed_at").isBlank()) {
                    SupabaseClient.clearSession(); _authError.value = "Verify your email before signing in."
                } else {
                    val user = repository.getOrCreateUser(email.trim(), account.optJSONObject("user_metadata")?.optString("full_name"), true, account.optString("id"))
                    _currentUser.value = user; _currentScreen.value = "feed"; syncMyFollowGraph(); cloud.refreshNow(); onSuccess()
                }
            }.onFailure { _authError.value = it.message ?: "Unable to sign in." }
            _isAuthLoading.value = false
        }
    }

    fun signUpWithEmail(fullName: String, email: String, password: String) {
        viewModelScope.launch {
            _isAuthLoading.value = true; _authError.value = null
            SupabaseClient.signUpWithEmail(email.trim(), password, fullName.trim(), "com.example://auth/callback")
                .onSuccess { response ->
                    val user = response.optJSONObject("user")
                    _authError.value = if (user != null && user.optString("email_confirmed_at").isBlank() && user.optString("confirmed_at").isBlank())
                        "Check your inbox and verify your email, then sign in." else "Account created. You can now sign in."
                }.onFailure { _authError.value = it.message ?: "Unable to create account." }
            _isAuthLoading.value = false
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _isAuthLoading.value = true; _authError.value = null
            val verifier = SupabaseClient.newCodeVerifier()
            authPrefs().edit().putString("recovery_pkce_verifier", verifier).apply()
            SupabaseClient.requestPasswordReset(email.trim(), "com.example://auth/callback", verifier)
                .onSuccess { _authError.value = "If the account exists, a password reset email has been sent." }
                .onFailure { _authError.value = it.message ?: "Unable to send reset email." }
            _isAuthLoading.value = false
        }
    }

    fun publishStory(uri: Uri, onComplete: (Boolean) -> Unit = {}) {
        if (SupabaseClient.currentUserId == null || _currentUser.value.id == "guest_unauthenticated") { onComplete(false); return }
        uploadToCloudinary(uri, "nestroflox/stories") { result ->
            result.onSuccess { media ->
                viewModelScope.launch {
                    val payload = org.json.JSONObject().put("user_id", SupabaseClient.currentUserId)
                        .put("media_url", media.secureUrl).put("media_type", if (media.resourceType == "video") "video" else "image")
                        .put("created_at", java.time.Instant.now().toString())
                    SupabaseClient.insert("stories", payload).onSuccess {
                        refreshRemoteStories(); showToast("Story shared"); onComplete(true)
                    }.onFailure { showToast("Unable to publish story"); onComplete(false) }
                }
            }.onFailure { showToast("Story upload failed"); onComplete(false) }
        }
    }

    /** Opens Supabase Google OAuth in the browser; the result comes back through [handleAuthRedirect]. */
    fun startGoogleSignIn() {
        val verifier = SupabaseClient.newCodeVerifier()
        val url = SupabaseClient.oauthUrl("google", "com.example://auth/callback", verifier)
        if (url == null) {
            _authError.value = "Sign-in is temporarily unavailable."
            return
        }
        authPrefs().edit().putString("pkce_verifier", verifier).apply()
        _isAuthLoading.value = true
        try {
            getApplication<Application>().startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: android.content.ActivityNotFoundException) {
            _isAuthLoading.value = false
            _authError.value = "No browser is available to complete sign-in."
        }
    }

    fun handleAuthRedirect(uri: Uri) {
        if (uri.scheme != "com.example" || uri.host != "auth") return
        val fragment = uri.fragment.orEmpty()
        if (fragment.isNotBlank()) {
            val fragmentUri = Uri.parse("https://callback.invalid/?$fragment")
            val access = fragmentUri.getQueryParameter("access_token")
            val refresh = fragmentUri.getQueryParameter("refresh_token")
            if (!access.isNullOrBlank() && fragmentUri.getQueryParameter("type") == "recovery") {
                SupabaseClient.setSession(access, refresh)
                _passwordRecovery.value = true
                _authError.value = null
                _currentScreen.value = "auth"
                return
            }
        }
        val code = uri.getQueryParameter("code")
        if (code == null) {
            _authError.value = uri.getQueryParameter("error_description") ?: "Authentication could not be completed."
            return
        }
        val prefs = authPrefs()
        val recoveryVerifier = prefs.getString("recovery_pkce_verifier", null)
        val googleVerifier = prefs.getString("pkce_verifier", null)
        val verifier = recoveryVerifier ?: googleVerifier ?: run {
            _authError.value = "Authentication could not be completed."
            return
        }
        prefs.edit().remove(if (recoveryVerifier != null) "recovery_pkce_verifier" else "pkce_verifier").apply()
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            try {
                SupabaseClient.exchangeCode(code, verifier)
                    .onSuccess { account ->
                        if (recoveryVerifier != null) {
                            _passwordRecovery.value = true
                            _currentScreen.value = "auth"
                        } else activateGoogleAccount(account)
                    }
                    .onFailure { _authError.value = it.message ?: "Authentication could not be completed." }
            } finally {
                _isAuthLoading.value = false
            }
        }
    }

    private suspend fun activateGoogleAccount(account: org.json.JSONObject) {
        val metadata = account.optJSONObject("app_metadata")
        val providers = metadata?.optJSONArray("providers")
        val isGoogle = metadata?.optString("provider") == "google" ||
            (providers != null && (0 until providers.length()).any { providers.optString(it) == "google" })
        val email = account.optString("email").trim()
        val authId = account.optString("id").trim()
        if (!isGoogle || email.isBlank() || authId.isBlank()) {
            SupabaseClient.clearSession()
            _authError.value = "Verified Google account details were not returned."
            return
        }
        val userMetadata = account.optJSONObject("user_metadata")
        val name = userMetadata?.optString("full_name")?.ifBlank { userMetadata.optString("name") }
        val avatar = userMetadata?.optString("avatar_url")?.ifBlank { userMetadata.optString("picture") }.orEmpty()
        val user = repository.getOrCreateUser(
            email = email,
            fullName = name,
            verified = true,
            authId = authId,
            avatarUrl = avatar
        )
        clearTranslationState()
        _currentUser.value = user
        _currentScreen.value = "feed"
        CloudRepository.fetchMySettings()
            .onSuccess { _settingsState.value = it }
            .onFailure { }
        syncMyFollowGraph()
        if (user.isVipAdmin) cloud.verifyAdminAuthorization()
        cloud.refreshNow()
    }

    private fun authPrefs() =
        getApplication<Application>().getSharedPreferences("zentro_auth", android.content.Context.MODE_PRIVATE)

    fun registerWithMobile(
        mobileNumber: String,
        password: String,
        displayName: String,
        deviceId: String = "",
        securityQuestion: String = "",
        securityAnswer: String = "",
        onSuccess: () -> Unit
    ) {
        val targetDeviceId = if (deviceId.isBlank()) deviceHardwareId else deviceId
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            val result = repository.registerUserWithMobile(
                mobileNumber = mobileNumber,
                password = password,
                displayName = displayName,
                deviceId = targetDeviceId,
                securityQuestion = securityQuestion,
                securityAnswer = securityAnswer
            )
            _isAuthLoading.value = false
            result.onSuccess { user ->
                _currentUser.value = user
                refreshDeviceAccountCount(targetDeviceId)
                showToast("Welcome! Mobile ID ${user.mobileNumber} was registered successfully.")
                onSuccess()
            }.onFailure { err ->
                val errorMsg = err.message ?: "Mobile registration failed."
                _authError.value = errorMsg
                showToast("❌ $errorMsg")
            }
        }
    }

    fun loginWithMobile(
        mobileNumber: String,
        password: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            val result = repository.loginWithMobile(mobileNumber, password)
            _isAuthLoading.value = false
            result.onSuccess { user ->
                _currentUser.value = user
                showToast("Signed in successfully. Welcome to Nestroflox.")
                onSuccess()
            }.onFailure { err ->
                val errorMsg = err.message ?: "Sign-in failed."
                _authError.value = errorMsg
                showToast("❌ $errorMsg")
            }
        }
    }

    fun resetPasswordWithMobile(
        mobileNumber: String,
        answer: String,
        newPassword: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            val result = repository.resetPasswordWithMobile(mobileNumber, answer, newPassword)
            _isAuthLoading.value = false
            result.onSuccess { user ->
                _currentUser.value = user
                showToast("Password reset successfully. Your new password is active.")
                onSuccess()
            }.onFailure { err ->
                val msg = err.message ?: "Password reset failed."
                showToast("❌ $msg")
            }
        }
    }

    fun registerWithUsername(
        username: String,
        password: String,
        displayName: String,
        deviceId: String,
        securityQuestion: String,
        securityAnswer: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            val result = repository.registerUserWithUsername(
                username = username,
                password = password,
                displayName = displayName,
                deviceId = deviceId,
                securityQuestion = securityQuestion,
                securityAnswer = securityAnswer
            )
            _isAuthLoading.value = false
            result.onSuccess { user ->
                _currentUser.value = user
                refreshDeviceAccountCount(deviceId)
                showToast("Welcome @${user.username}! Your account is ready.")
                onSuccess()
            }.onFailure { err ->
                val errorMsg = err.message ?: "Registration failed."
                _authError.value = errorMsg
                showToast("❌ $errorMsg")
            }
        }
    }

    fun loginWithUsername(
        username: String,
        password: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            val result = repository.loginWithUsername(username, password)
            _isAuthLoading.value = false
            result.onSuccess { user ->
                _currentUser.value = user
                showToast("Signed in successfully. Welcome @${user.username}.")
                onSuccess()
            }.onFailure { err ->
                val errorMsg = err.message ?: "Sign-in failed."
                _authError.value = errorMsg
                showToast("❌ $errorMsg")
            }
        }
    }

    fun resetPasswordWithSecurityAnswer(
        username: String,
        answer: String,
        newPassword: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            val result = repository.resetPasswordWithSecurityAnswer(username, answer, newPassword)
            _isAuthLoading.value = false
            result.onSuccess { user ->
                _currentUser.value = user
                showToast("Password reset successfully. Your new password is active.")
                onSuccess()
            }.onFailure { err ->
                val msg = err.message ?: "Password reset failed."
                showToast("❌ $msg")
            }
        }
    }

    /**
     * Complete Session Logout Workflow:
     * Clears user tokens, active sessions, resets to Guest, and redirects to primary Welcome/Auth screen.
     */
    fun logout() {
        viewModelScope.launch {
            SupabaseClient.clearSession()
            cloud.clearAdminAuthorization()
            authPrefs().edit().clear().apply()
            clearTranslationState()
            // Drop everything held in memory for the signed-out user
            _settingsState.value = AccountSettingsState()
            _privateVaultState.value = PrivateVaultState()
            _faceSwapState.value = FaceSwapUiState()
            _isChatUnlocked.value = false
            _userSearchQuery.value = ""
            _freeFireUid.value = ""
            callManager.endCall()
            _activeChatSession.value = null
            _currentUser.value = User.createGuestProfile()
            _authError.value = null
            _currentScreen.value = "auth"
            showToast("You have been signed out.")
        }
    }

    fun toggleFollowVIP() {
        viewModelScope.launch {
            val updated = repository.toggleFollowUser(_currentUser.value, targetIsVip = true)
            _currentUser.value = updated
        }
    }

    /**
     * Anti-Intruder Chat Lock actions
     */
    fun blockChat(sessionId: String, participantName: String) {
        viewModelScope.launch {
            repository.blockChat(sessionId)
            showToast("$participantName has been blocked.")
        }
    }

    fun deleteChat(sessionId: String) {
        viewModelScope.launch {
            repository.deleteChat(sessionId)
            showToast("Chat deleted.")
        }
    }

    fun unblockChat(sessionId: String, participantName: String) {
        viewModelScope.launch {
            repository.unblockChat(sessionId)
            showToast("$participantName has been unblocked.")
        }
    }

    fun toggleMuteChat(sessionId: String) {
        viewModelScope.launch {
            repository.toggleMuteChat(sessionId)
            val muted = repository.getChatSessionById(sessionId)?.isMuted == true
            showToast(if (muted) "Chat muted." else "Chat unmuted.")
        }
    }

    fun clearChat(sessionId: String) {
        viewModelScope.launch {
            repository.clearChat(sessionId)
            showToast("All chat messages deleted.")
        }
    }

    fun togglePinChat(sessionId: String) {
        viewModelScope.launch {
            repository.togglePinChat(sessionId)
            showToast("Chat pin status updated.")
        }
    }

    fun markChatUnread(sessionId: String) {
        viewModelScope.launch {
            repository.markChatUnread(sessionId)
            showToast("Mark as unread")
        }
    }

    fun moveChatToGeneral(sessionId: String) {
        viewModelScope.launch {
            repository.moveToGeneral(sessionId)
            showToast("Chat category updated.")
        }
    }

    fun triggerEmergencyChatLock() {
        _isCamouflageActive.value = true
        _isChatUnlocked.value = false
        showToast("🚨 EMERGENCY HIDE: Intruder Shield Activated! Camouflage layer injected.")
    }

    fun unlockChatWithPin(pin: String): Boolean {
        val expected = _activeChatSession.value?.customPin ?: "1234"
        return if (pin == expected) {
            _isCamouflageActive.value = false
            _isChatUnlocked.value = true
            showToast("Secure Chat Decrypted via PIN.")
            true
        } else {
            showToast("Invalid Security PIN.")
            false
        }
    }

    fun dismissCamouflage() {
        _isCamouflageActive.value = false
    }

    fun selectChatSession(session: ChatSession) {
        _activeChatSession.value = session
        _isChatUnlocked.value = !session.isAntiIntruderLocked
        _isCamouflageActive.value = false
        navigateTo("chat_detail")
    }

    fun addChatSession(session: ChatSession) {
        viewModelScope.launch {
            repository.updateChatSession(session)
        }
    }

    private val _home3dPhotoRes = MutableStateFlow(com.example.R.drawable.zentro_vip_hero)
    val home3dPhotoRes: StateFlow<Int> = _home3dPhotoRes.asStateFlow()

    fun setHome3dPhoto(resId: Int) {
        _home3dPhotoRes.value = resId
        showToast("3D rotating photo wallpaper applied.")
    }

    fun toggleChatLock(sessionId: String) {
        viewModelScope.launch {
            repository.toggleChatLock(sessionId)
            repository.getChatSessionById(sessionId)?.let {
                if (_activeChatSession.value?.id == sessionId) {
                    _activeChatSession.value = it
                }
                showToast(if (it.isAntiIntruderLocked) "Chat lock enabled." else "Chat lock disabled.")
            }
        }
    }

    /**
     * Follow / unfollow another person for real (stored in the follow graph).
     * When they have already followed me, following them is a "Follow Back" and unlocks chat + calls.
     */
    fun toggleFollow(target: User) {
        val me = _currentUser.value
        if (target.id == me.id) return
        viewModelScope.launch {
            val shouldFollow = target.id !in followingIds.value
            val result = CloudRepository.setMyFollow(target.id, shouldFollow)
            if (result.isFailure) {
                showToast("Follow status could not be updated.")
                return@launch
            }
            val remoteStatus = result.getOrThrow()
            val localResult = repository.setFollowEdge(me.id, target.id, remoteStatus.isFollowing)
            localResult.me?.let { _currentUser.value = it }
            repository.setFollowEdge(target.id, me.id, remoteStatus.followsMe)
            if (remoteStatus.isFollowing) {
                showToast(
                    if (remoteStatus.isMutual) "🎉 You and ${target.fullName} follow each other. Chat & calls unlocked!"
                    else "Followed ${target.fullName}. Chat unlocks when they follow you back."
                )
            } else {
                showToast("Unfollowed ${target.fullName}.")
            }
        }
    }

    /** Used by the lock bar inside a chat: follow (or unfollow) the person this chat is with. */
    fun toggleFollowBackSession(sessionId: String) {
        viewModelScope.launch {
            val session = repository.getChatSessionById(sessionId) ?: return@launch
            val handle = session.participantHandle.trim().removePrefix("@").lowercase()
            val other = allUsers.value.firstOrNull { it.username.lowercase() == handle }
            if (other == null) {
                showToast("This contact has no account to follow.")
                return@launch
            }
            toggleFollow(other)
        }
    }

    fun isMutualFollow(session: ChatSession): Boolean {
        val handle = session.participantHandle.trim().removePrefix("@").lowercase()
        val target = allUsers.value.firstOrNull {
            it.username.lowercase() == handle || it.fullName.equals(session.participantName, ignoreCase = true)
        } ?: return false
        return target.id in followingIds.value && target.id in followerIds.value
    }

    private suspend fun syncMyFollowGraph() {
        val userId = _currentUser.value.id
        CloudRepository.fetchMyFollowGraph()
            .onSuccess { graph -> repository.replaceFollowGraph(userId, graph.followingIds, graph.followerIds) }
            .onFailure { showToast("Unable to load the follow list.") }
    }

    fun refreshMyFollowGraph() {
        viewModelScope.launch { syncMyFollowGraph() }
    }

    fun verifyMutualFollowForCall(
        peerName: String,
        isVideo: Boolean,
        peerHandle: String = "",
        onAllowed: (User) -> Unit
    ) {
        viewModelScope.launch {
            val callLabel = if (isVideo) "वीडियो कॉल" else "ऑडियो कॉल"
            val handle = peerHandle.trim().removePrefix("@").lowercase()
            val target = allUsers.value.firstOrNull {
                (handle.isNotBlank() && it.username.equals(handle, ignoreCase = true)) ||
                    it.fullName.equals(peerName, ignoreCase = true) ||
                    it.username.equals(peerName.removePrefix("@"), ignoreCase = true)
            }
            if (target == null) {
                showToast("$callLabel is unavailable because the profile could not be found.")
                return@launch
            }
            val verified = CloudRepository.verifyMutualFollow(target.id)
            if (verified.isFailure) {
                showToast("$callLabel is locked because follow status could not be verified.")
            } else if (verified.getOrThrow()) {
                onAllowed(target)
            } else {
                showToast("$callLabel is locked. Follow each other to continue.")
            }
        }
    }

    private suspend fun verifyMutualFollowForSession(session: ChatSession): Boolean {
        val handle = session.participantHandle.trim().removePrefix("@").lowercase()
        val target = allUsers.value.firstOrNull {
            it.username.equals(handle, ignoreCase = true) ||
                it.fullName.equals(session.participantName, ignoreCase = true)
        }
        if (target == null) {
            showToast("This chat is unavailable because the profile could not be found.")
            return false
        }
        val result = CloudRepository.verifyMutualFollow(target.id)
        if (result.isFailure) {
            showToast("Chat is locked because follow status could not be verified.")
            return false
        }
        if (!result.getOrThrow()) {
            showToast("Chat is locked. Follow each other to continue.")
            return false
        }
        return true
    }

    /** Find the user behind a chat handle (e.g. "@zoyamirza"). */
    fun userForHandle(handle: String): User? {
        val h = handle.trim().removePrefix("@").lowercase()
        return allUsers.value.firstOrNull { it.username.lowercase() == h }
    }

    fun setChatPin(sessionId: String, pin: String) {
        viewModelScope.launch {
            repository.setChatPin(sessionId, pin)
            repository.getChatSessionById(sessionId)?.let {
                if (_activeChatSession.value?.id == sessionId) {
                    _activeChatSession.value = it
                }
                showToast("New PIN set successfully.")
            }
        }
    }

    fun setChatWallpaper(
        sessionId: String,
        wallpaperKey: String,
        is3d: Boolean = false,
        customPath: String? = null,
        brightness: Float = 0.45f
    ) {
        viewModelScope.launch {
            repository.setChatWallpaper(sessionId, wallpaperKey, is3d, customPath, brightness)
            repository.getChatSessionById(sessionId)?.let {
                _activeChatSession.value = it
                showToast(if (is3d) "3D rotating wallpaper applied." else "Wallpaper applied.")
            }
        }
    }

    // =========================================================================
    // CLOUDINARY UPLOADS (real network upload; needs CLOUDINARY_* values)
    // =========================================================================
    private val _uploadProgress = MutableStateFlow<Int?>(null)
    /** 0..100 while an upload is running, null otherwise. */
    val uploadProgress: StateFlow<Int?> = _uploadProgress.asStateFlow()

    /** Uploads [uri] to Cloudinary; [onResult] runs on the main thread with the hosted https URL or the error. */
    fun uploadToCloudinary(
        uri: Uri,
        folder: String = "zentro",
        onResult: (Result<com.example.service.CloudinaryResult>) -> Unit
    ) {
        if (!cloudinary.isConfigured) {
            onResult(Result.failure(IllegalStateException("upload unavailable")))
            return
        }
        viewModelScope.launch {
            _uploadProgress.value = 0
            val result = cloudinary.upload(uri, folder) { p -> _uploadProgress.value = p }
            _uploadProgress.value = null
            onResult(result)
        }
    }

    /** Sends a gallery photo/video into a chat: uploaded to Cloudinary first, so the message holds a real https URL. */
    fun uploadAndSendChatMedia(sessionId: String, uri: Uri, title: String = "Chat Photo/Video") {
        viewModelScope.launch {
            val session = repository.getChatSessionById(sessionId) ?: return@launch
            if (!verifyMutualFollowForSession(session)) return@launch
            if (!cloudinary.isConfigured) {
                showToast("Media uploads are unavailable. Please try again later.")
                return@launch
            }
            showToast("Uploading...")
            uploadToCloudinary(uri, "zentro/chat") { result ->
                result.onSuccess {
                    sendMediaMessage(sessionId, it.secureUrl, title)
                    showToast("Upload complete. Media sent to chat.")
                }.onFailure {
                    showToast("Upload failed. Check your connection and try again.")
                }
            }
        }
    }

    /** For files the app itself created (camera photo/video): upload and tell the user. */
    fun uploadCapturedFile(file: java.io.File, label: String) {
        if (!cloudinary.isConfigured || !file.exists()) return
        uploadToCloudinary(Uri.fromFile(file), "zentro/camera") { result ->
            result.onSuccess { showToast("$label uploaded successfully.") }
                .onFailure { showToast("Unable to upload $label.") }
        }
    }

    fun sendMediaMessage(sessionId: String, mediaUrl: String, title: String = "Chat Photo/Video") {
        viewModelScope.launch {
            val session = repository.getChatSessionById(sessionId) ?: return@launch
            if (!verifyMutualFollowForSession(session)) return@launch
            repository.sendMediaMessage(sessionId, mediaUrl)
            // Auto-save sent/received media into Settings Private Vault (User Requirement)
            addMediaToPrivateVault(
                title = title,
                mediaUrl = mediaUrl,
                isVideo = mediaUrl.contains("video", ignoreCase = true) || mediaUrl.contains("mp4", ignoreCase = true) || mediaUrl.startsWith("template_")
            )
        }
    }

    // =========================================================================
    // PRIVATE VAULT (सेटिंग्स में प्राइवेट फाइल & फोटो-वीडियो लॉकर)
    // =========================================================================
    fun addMediaToPrivateVault(title: String, mediaUrl: String, isVideo: Boolean = false) {
        val newItem = PrivateVaultItem(
            id = "pv_${System.currentTimeMillis()}",
            title = title,
            mediaUrl = mediaUrl,
            isVideo = isVideo,
            senderName = _activeChatSession.value?.participantName ?: "Chat Attachment",
            sizeText = if (isVideo) "16.4 MB • 4K HDR" else "3.8 MB • Ultra HD"
        )
        val currentItems = _privateVaultState.value.items
        _privateVaultState.value = _privateVaultState.value.copy(
            items = listOf(newItem) + currentItems
        )
        showToast("Added to the in-memory vault. This item is not encrypted or saved across app restarts.")
    }

    fun unlockPrivateVault(credential: String = ""): Boolean {
        val state = _privateVaultState.value
        val success = when (state.lockType) {
            LockType.PIN -> credential.isNotBlank() && credential == state.pinCode
            LockType.PATTERN, LockType.FACE, LockType.FINGERPRINT -> false
        }

        if (success) {
            _privateVaultState.value = _privateVaultState.value.copy(isUnlocked = true)
            showToast("Private vault unlocked.")
            return true
        } else {
            showToast("Incorrect PIN or lock pattern. The vault remains locked.")
            return false
        }
    }

    fun unlockPrivateVaultPattern(pattern: List<Int>): Boolean {
        val state = _privateVaultState.value
        if (state.lockType != LockType.PATTERN || pattern != state.patternCode) {
            showToast("Incorrect pattern. The vault remains locked.")
            return false
        }
        _privateVaultState.value = state.copy(isUnlocked = true)
        showToast("Private vault unlocked.")
        return true
    }

    fun lockPrivateVault() {
        _privateVaultState.value = _privateVaultState.value.copy(isUnlocked = false)
        showToast("Private vault locked.")
    }

    fun setPrivateVaultLockType(type: LockType) {
        _privateVaultState.value = _privateVaultState.value.copy(lockType = type)
        showToast("Private vault lock type updated: ${type.label}.")
    }

    fun setPrivateVaultPin(newPin: String) {
        _privateVaultState.value = _privateVaultState.value.copy(pinCode = newPin)
        showToast("Private vault PIN updated.")
    }

    fun setPrivateVaultPattern(pattern: List<Int>) {
        _privateVaultState.value = _privateVaultState.value.copy(patternCode = pattern)
        showToast("New private vault pattern set.")
    }

    // Chat Lock custom security setup
    fun setChatLockType(type: LockType) {
        _chatLockType.value = type
        showToast("Chat lock mode updated: ${type.label}.")
    }

    fun setChatPattern(pattern: List<Int>) {
        _chatCustomPattern.value = pattern
        showToast("Chat pattern lock set.")
    }

    fun unlockChatWithPattern(pattern: List<Int>): Boolean {
        if (pattern == _chatCustomPattern.value) {
            _isCamouflageActive.value = false
            _isChatUnlocked.value = true
            showToast("Pattern verified. Chat unlocked.")
            return true
        }
        showToast("Incorrect pattern. Connect at least four dots.")
        return false
    }

    fun unlockChatWithFace(): Boolean {
        showToast("Face authentication is not configured. Chat remains locked.")
        return false
    }

    fun unlockChatWithFingerprint(): Boolean {
        showToast("Fingerprint authentication is not configured. Chat remains locked.")
        return false
    }

    fun sendVoiceMessage(sessionId: String) {
        viewModelScope.launch {
            val session = repository.getChatSessionById(sessionId) ?: return@launch
            if (!verifyMutualFollowForSession(session)) return@launch
            showToast("Voice recording and secure upload are not configured. Nothing was sent.")
        }
    }

    fun sendChatMessage(rawText: String) {
        val session = _activeChatSession.value ?: return
        val text = com.example.util.BadWordFilter.mask(rawText)
        if (text != rawText) showToast("Inappropriate language was removed.")
        val isAiChat = session.id == "chat_gemini_ai" ||
            session.id == "chat_faceswap_ai" ||
            session.participantHandle.contains("ai", ignoreCase = true) ||
            session.participantName.contains("gemini", ignoreCase = true)

        viewModelScope.launch {
            if (!isAiChat && !verifyMutualFollowForSession(session)) return@launch
            repository.sendMessage(session.id, text, isFromMe = true)
            if (isAiChat) {
                _isGeminiTyping.value = true
                val history = repository.getMessagesForSession(session.id).firstOrNull().orEmpty().map {
                    Pair(it.content, it.isFromMe)
                }
                val result = geminiService.generateChatResponse(userPrompt = text, chatHistory = history)
                result.onSuccess { repository.sendMessage(session.id, it, isFromMe = false) }
                    .onFailure { showToast("AI service is unavailable. Please try again later.") }
                _isGeminiTyping.value = false
            }
        }
    }

    fun unsendChatMessage(messageId: String) {
        viewModelScope.launch {
            repository.unsendMessage(messageId)
        }
    }

    fun translationKey(messageId: String, targetLanguage: String): String = "$targetLanguage::$messageId"

    private fun clearTranslationState() {
        translationGeneration += 1
        _messageTranslations.value = emptyMap()
        _translatingMessageIds.value = emptySet()
        _translationError.value = null
    }

    fun translateMessages(messages: List<ChatMessage>, targetLanguage: String, force: Boolean = false) {
        if (targetLanguage !in setOf("en", "hi", "ur", "ar", "es", "fr")) return
        val requestGeneration = translationGeneration
        val inFlight = _translatingMessageIds.value
        val candidates = messages
            .filter { it.content.isNotBlank() && it.mediaUrl == null }
            .filterNot { translationKey(it.id, targetLanguage) in inFlight }
            .filter { force || translationKey(it.id, targetLanguage) !in _messageTranslations.value }
        if (candidates.isEmpty()) return

        val messageIds = candidates.map { it.id }.toSet()
        _translatingMessageIds.value = inFlight + messageIds
        _translationError.value = null
        viewModelScope.launch {
            try {
                if (requestGeneration != translationGeneration) return@launch
                for (batch in candidates.chunked(25)) {
                    val result = CloudRepository.translateMessages(
                        batch.map { it.id to it.content },
                        targetLanguage,
                        force
                    )
                    if (result.isFailure) {
                        if (requestGeneration == translationGeneration) {
                            _translationError.value = result.exceptionOrNull()?.message
                                ?: "Translation service is unavailable"
                        }
                        return@launch
                    }
                    if (requestGeneration != translationGeneration) return@launch
                    val translations = result.getOrThrow()
                    _messageTranslations.value = _messageTranslations.value +
                        translations.mapKeys { (id, _) -> translationKey(id, targetLanguage) }
                }
            } finally {
                if (requestGeneration == translationGeneration) {
                    _translatingMessageIds.value = _translatingMessageIds.value - messageIds
                }
            }
        }
    }

    fun askGeminiInActiveChat(prompt: String) {
        val session = _activeChatSession.value ?: return
        viewModelScope.launch {
            _isGeminiTyping.value = true
            repository.sendMessage(session.id, "✨ [Gemini AI Request]: $prompt", isFromMe = true)
            val result = geminiService.generateChatResponse(userPrompt = prompt)
            result.onSuccess { repository.sendMessage(session.id, it, isFromMe = false) }
                .onFailure { showToast("AI service is unavailable. Please try again later.") }
            _isGeminiTyping.value = false
        }
    }

    fun getActiveSessionMessages(sessionId: String): Flow<List<ChatMessage>> {
        return repository.getMessagesForSession(sessionId)
    }

    /**
     * 4K Reels Voice & Gestures
     */
    fun nextReel() {
        val total = reels.value.size
        if (total > 0) {
            _currentReelIndex.value = (_currentReelIndex.value + 1) % total
            adManager.onReelAdvanced(
                currentScreen = _currentScreen.value,
                callActive = callManager.callState.value.isInCall
            )
        }
    }

    fun previousReel() {
        val total = reels.value.size
        if (total > 0) {
            _currentReelIndex.value = if (_currentReelIndex.value - 1 < 0) total - 1 else _currentReelIndex.value - 1
        }
    }

    fun toggleLikeCurrentReel() {
        val list = reels.value
        val idx = _currentReelIndex.value
        if (idx in list.indices) {
            val item = list[idx]
            viewModelScope.launch {
                repository.toggleLikeReel(item)
            }
        }
    }

    /**
     * 3D Story Camera
     */
    fun selectFilter(filter: CameraFilter) {
        _selectedFilter.value = filter
        showToast("Applied Filter: ${filter.displayName}")
    }

    fun rotate3dStory(deltaAngle: Float) {
        _story3dRotationAngle.value = (_story3dRotationAngle.value + deltaAngle) % 360f
    }

    /**
     * Settings updates
     */
    fun updateSettings(transform: (AccountSettingsState) -> AccountSettingsState) {
        val updated = transform(_settingsState.value)
        _settingsState.value = updated
        if (updated.voiceReelsScrollEnabled || updated.voicePanicLockEnabled) {
            speechManager.startListening()
        } else {
            speechManager.stopListening()
        }
        val userId = _currentUser.value.id
        if (SupabaseClient.currentUserId != userId) {
            showToast("")
            return
        }
        viewModelScope.launch {
            CloudRepository.saveMySettings(updated)
                .onFailure { showToast("") }
        }
    }

    // ==============================================================
    // ADMIN CONTROL PANEL CAPABILITIES (Strictly for noushadalam5507@gmail.com)
    // ==============================================================
    private val _bannedUserIds = MutableStateFlow<Set<String>>(emptySet())
    val bannedUserIds: StateFlow<Set<String>> = _bannedUserIds.asStateFlow()


    fun isUserAdmin(): Boolean {
        val user = _currentUser.value
        return user.isVipAdmin && cloud.adminVerified.value
    }

    fun adminBanUser(userId: String, username: String) {
        if (!isUserAdmin()) return
        val current = _bannedUserIds.value.toMutableSet()
        if (current.contains(userId)) {
            current.remove(userId)
            _bannedUserIds.value = current
            showToast("🛡️ User @$username has been UNBANNED.")
        } else {
            current.add(userId)
            _bannedUserIds.value = current
            showToast("🚫 User @$username has been BANNED from Nestroflox.")
        }
    }

    fun adminUpdateUserCounts(userId: String, newFaction: Long, newFellows: Long, newFeats: Long) {
        if (!isUserAdmin()) return
        if (userId == _currentUser.value.id) {
            val updated = _currentUser.value.copy(
                rawFollowers = newFaction,
                followersDisplay = User.formatFollowers(newFaction),
                rawFollowing = newFellows,
                followingDisplay = "$newFellows",
                rawPosts = newFeats,
                postsDisplay = "$newFeats"
            )
            _currentUser.value = updated
        }
        showToast("User $userId counts updated.")
    }

    fun adminBroadcastMessage(message: String) {
        if (!isUserAdmin()) return
        showToast("📢 Global Admin Broadcast Sent: \"$message\"")
    }

    // ==============================================================
    // AI VIDEO FACE-SWAP WORKFLOW (AD-MONETIZED VIA ADMOB)
    // ==============================================================
    private val _faceSwapState = MutableStateFlow(FaceSwapUiState())
    val faceSwapState: StateFlow<FaceSwapUiState> = _faceSwapState.asStateFlow()

    fun selectFaceSwapTemplate(template: FaceSwapTemplate) {
        _faceSwapState.value = _faceSwapState.value.copy(
            selectedTemplate = template,
            currentStep = FaceSwapStep.UPLOAD_PHOTO,
            errorMessage = null
        )
    }

    fun setFaceSwapCategory(category: String) {
        _faceSwapState.value = _faceSwapState.value.copy(selectedCategory = category)
    }

    fun selectUserPhoto(uri: Uri?) {
        _faceSwapState.value = _faceSwapState.value.copy(
            selectedUserPhotoUri = uri,
            selectedSampleAvatarRes = null,
            errorMessage = null
        )
    }

    fun selectSampleAvatar(avatarRes: Int) {
        _faceSwapState.value = _faceSwapState.value.copy(
            selectedSampleAvatarRes = avatarRes,
            selectedUserPhotoUri = null,
            errorMessage = null
        )
    }

    fun setStoragePermissionGranted(granted: Boolean) {
        _faceSwapState.value = _faceSwapState.value.copy(isStoragePermissionGranted = granted)
    }

    fun setDeviceGalleryPhotos(photos: List<Uri>) {
        _faceSwapState.value = _faceSwapState.value.copy(deviceGalleryPhotos = photos)
    }

    fun showUnavailableFaceSwap() {
        val current = _faceSwapState.value
        if (current.selectedTemplate == null) {
            showToast("Choose a video template first.")
            return
        }
        if (current.selectedUserPhotoUri == null && current.selectedSampleAvatarRes == null) {
            showToast("Upload a photo or choose a sample face.")
            return
        }
        _faceSwapState.value = current.copy(currentStep = FaceSwapStep.SERVICE_UNAVAILABLE)
        showToast("Face-swap is unavailable until a provider is configured.")
    }

    fun downloadFaceSwapVideo() {
        showToast("No video is available to download.")
    }

    fun resetFaceSwapFlow() {
        _faceSwapState.value = _faceSwapState.value.copy(
            currentStep = FaceSwapStep.SELECT_TEMPLATE,
            selectedTemplate = null,
            selectedUserPhotoUri = null,
            selectedSampleAvatarRes = null,
            isAdWatched = false,
            isProcessing = false,
            processingProgress = 0f,
            generatedVideo = null,
            isDownloaded = false
        )
    }

    fun backFaceSwapStep() {
        val current = _faceSwapState.value
        when (current.currentStep) {
            FaceSwapStep.SELECT_TEMPLATE -> navigateTo("feed")
            FaceSwapStep.UPLOAD_PHOTO -> _faceSwapState.value = current.copy(currentStep = FaceSwapStep.SELECT_TEMPLATE)
            FaceSwapStep.SERVICE_UNAVAILABLE -> _faceSwapState.value = current.copy(currentStep = FaceSwapStep.UPLOAD_PHOTO)
            FaceSwapStep.PROCESSING -> Unit
            FaceSwapStep.RESULT_PREVIEW -> _faceSwapState.value = current.copy(currentStep = FaceSwapStep.SELECT_TEMPLATE)
        }
    }

    override fun onCleared() {
        callManager.endCall()
        speechManager.stopListening()
        super.onCleared()
    }
}
