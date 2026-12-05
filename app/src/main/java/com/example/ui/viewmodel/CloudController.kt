package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import com.example.data.model.User
import com.example.data.remote.*
import com.example.util.BadWordFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppGate { OPEN, MAINTENANCE, FORCE_UPDATE, BANNED }

/**
 * Talks to Supabase in the background: app_config (maintenance / force update), broadcasts,
 * presence + ban check for the signed-in user, and the cloud reel/profile mirrors.
 */
class CloudController(
    private val app: Application,
    private val scope: CoroutineScope,
    private val currentUser: StateFlow<User>,
    private val deviceId: String,
    private val applyMyProfile: suspend (RemoteProfile, Boolean) -> Unit,
    private val applyProfiles: suspend (List<RemoteProfile>) -> Unit,
    private val applyReels: suspend (List<RemoteReel>) -> Unit
) {
    private val prefs = app.getSharedPreferences("zentro_cloud", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow<RemoteConfig?>(null)
    val config: StateFlow<RemoteConfig?> = _config.asStateFlow()

    private val _broadcast = MutableStateFlow<Broadcast?>(null)
    val pendingBroadcast: StateFlow<Broadcast?> = _broadcast.asStateFlow()

    private val _banned = MutableStateFlow<String?>(null) // ban reason, null = not banned
    private val _adminVerified = MutableStateFlow(false)
    val adminVerified: StateFlow<Boolean> = _adminVerified.asStateFlow()

    val isConfigured: Boolean get() = SupabaseClient.isConfigured

    val myVersionCode: Int = try {
        @Suppress("DEPRECATION")
        app.packageManager.getPackageInfo(app.packageName, 0).let {
            if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt() else it.versionCode
        }
    } catch (_: Exception) { 1 }

    val gate: StateFlow<AppGate> = combine(_config, _banned, _adminVerified) { cfg, ban, admin ->
        when {
            ban != null && !admin -> AppGate.BANNED
            cfg != null && cfg.forceUpdate && cfg.latestVersionCode > myVersionCode -> AppGate.FORCE_UPDATE
            cfg != null && cfg.maintenanceMode && !admin -> AppGate.MAINTENANCE
            else -> AppGate.OPEN
        }
    }.stateIn(scope, SharingStarted.Eagerly, AppGate.OPEN)

    val banReason: String get() = _banned.value.orEmpty()

    // ---- admin token (kept in app-private prefs; excluded from backup) ----
    var adminToken: String
        get() = prefs.getString("admin_token", "") ?: ""
        private set(v) { prefs.edit().putString("admin_token", v).apply() }

    suspend fun verifyAndSaveAdminToken(token: String): Boolean {
        val ok = CloudRepository.verifyAdmin(token.trim())
        if (ok) { adminToken = token.trim() }
        _adminVerified.value = ok
        return ok
    }

    fun forgetAdminToken() { adminToken = ""; _adminVerified.value = false }

    private fun appliedVer(userId: String) = prefs.getInt("fver_$userId", 0)

    fun markBroadcastSeen() {
        _broadcast.value?.let { prefs.edit().putLong("last_broadcast", it.id).apply() }
        _broadcast.value = null
    }

    private var tick = 0
    private var refreshing = false

    init {
        if (isConfigured) {
            scope.launch {
                if (adminToken.isNotBlank()) _adminVerified.value = CloudRepository.verifyAdmin(adminToken)
                currentUser.map { it.id }.distinctUntilChanged().drop(1).collect { refresh() }
            }
            scope.launch {
                while (isActive) {
                    refresh()
                    delay(45_000)
                }
            }
        }
    }

    private fun shouldSync(u: User): Boolean =
        u.id != "guest_unauthenticated" && (u.id != "vip_admin_naushad" || _adminVerified.value)
    // NOTE: the app boots as the built-in VIP profile; it is only synced when this device holds the admin token,
    // so anonymous installs are never counted as the admin account.

    suspend fun refresh() {
        if (refreshing || !isConfigured) return
        refreshing = true
        try {
            CloudRepository.fetchConfig()?.let {
                _config.value = it
                BadWordFilter.setExtra(it.badWords.split(','))
            }
            CloudRepository.fetchLatestBroadcast()?.let {
                if (it.id > prefs.getLong("last_broadcast", 0L)) _broadcast.value = it
            }
            val u = currentUser.value
            if (shouldSync(u)) {
                CloudRepository.syncProfile(u, deviceId, appliedVer(u.id)).onSuccess { rp ->
                    _banned.value = if (rp.isBanned) rp.banReason.ifBlank { "Banned" } else null
                    val apply = rp.followersCmd != null && rp.followersCmdVer > appliedVer(u.id)
                    applyMyProfile(rp, apply)
                    if (apply) prefs.edit().putInt("fver_${u.id}", rp.followersCmdVer).apply()
                }
            }
            CloudRepository.fetchReels().onSuccess { applyReels(it) }
            if (tick % 4 == 0) CloudRepository.fetchProfiles().onSuccess { applyProfiles(it) }
            tick++
        } finally {
            refreshing = false
        }
    }

    fun refreshNow() { scope.launch { refresh() } }
}
