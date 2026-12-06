package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.view.SurfaceView
import androidx.core.content.ContextCompat
import com.example.data.remote.SupabaseClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.video.VideoCanvas
import java.security.SecureRandom
import java.util.UUID

class AgoraRtcManager(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mutableState = MutableStateFlow(WebRtcCallState(engine = CallEngine.AGORA))
    val callState: StateFlow<WebRtcCallState> = mutableState

    var selfIdProvider: () -> String = { SupabaseClient.currentUserId.orEmpty() }
    private var rtcEngine: RtcEngine? = null
    private var roomId = ""
    private var uid = 0
    private var isVideoCall = false
    private var durationJob: Job? = null
    private var joinTimeoutJob: Job? = null
    private var localSurface: SurfaceView? = null
    private var remoteSurface: SurfaceView? = null
    private var remoteUid: Int? = null

    fun startCall(peerName: String, peerId: String, isVideo: Boolean) {
        val selfId = selfIdProvider()
        if (!isUuid(selfId) || !isUuid(peerId) || selfId == peerId) {
            fail("Agora requires valid Supabase account IDs")
            return
        }
        if (!hasPermission(Manifest.permission.RECORD_AUDIO) ||
            (isVideo && !hasPermission(Manifest.permission.CAMERA))) {
            fail("Grant microphone${if (isVideo) " and camera" else ""} permission before calling")
            return
        }

        isVideoCall = isVideo
        mutableState.value = WebRtcCallState(
            engine = CallEngine.AGORA,
            peerName = peerName,
            isInCall = true,
            isVideoCall = isVideo,
            isCameraOn = isVideo,
            statusText = "Authorizing Agora call"
        )
        scope.launch {
            try {
                val auth = SupabaseClient.restoreSession()
                check(auth.isSuccess && SupabaseClient.currentUserId == selfId) {
                    auth.exceptionOrNull()?.message ?: "Sign in again before calling"
                }
                val room = SupabaseClient.rpc(
                    "ensure_call_room",
                    JSONObject().put("p_target_id", peerId)
                ).getOrThrow().trim().trim('"')
                check(isUuid(room)) { "Supabase returned an invalid call room" }
                roomId = room
                uid = SecureRandom().nextInt(1, Int.MAX_VALUE)
                val tokenResponse = requestToken()
                initializeEngine(tokenResponse.appId)
                val options = ChannelMediaOptions().apply {
                    channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
                    clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                    publishMicrophoneTrack = true
                    publishCameraTrack = isVideo
                    autoSubscribeAudio = true
                    autoSubscribeVideo = true
                }
                val joinResult = requireNotNull(rtcEngine).joinChannel(
                    tokenResponse.token,
                    roomId,
                    uid,
                    options
                )
                check(joinResult == 0) { "Agora rejected the join request (code $joinResult)" }
                mutableState.value = mutableState.value.copy(statusText = "Joining Agora channel")
                joinTimeoutJob?.cancel()
                joinTimeoutJob = scope.launch {
                    delay(25_000)
                    if (mutableState.value.isInCall && mutableState.value.statusText != "Connected") {
                        fail("Agora did not connect within 25 seconds")
                    }
                }
            } catch (error: Exception) {
                fail(error.message ?: "Agora call could not start")
            }
        }
    }

    fun setupLocalVideo(surface: SurfaceView) {
        localSurface = surface
        rtcEngine?.setupLocalVideo(VideoCanvas(surface, VideoCanvas.RENDER_MODE_FIT, 0))
        rtcEngine?.startPreview()
    }

    fun setupRemoteVideo(surface: SurfaceView, remoteUid: Int) {
        this.remoteSurface = surface
        this.remoteUid = remoteUid
        rtcEngine?.setupRemoteVideo(VideoCanvas(surface, VideoCanvas.RENDER_MODE_FIT, remoteUid))
    }

    fun toggleMute() {
        val engine = rtcEngine ?: return
        val muted = !mutableState.value.isMuted
        val result = engine.muteLocalAudioStream(muted)
        if (result != 0) {
            setError("Agora could not change microphone state (code $result)")
            return
        }
        mutableState.value = mutableState.value.copy(isMuted = muted)
    }

    fun toggleCamera() {
        val engine = rtcEngine ?: return
        if (!isVideoCall) return
        val enabled = !mutableState.value.isCameraOn
        val result = engine.muteLocalVideoStream(!enabled)
        if (result != 0) {
            setError("Agora could not change camera state (code $result)")
            return
        }
        mutableState.value = mutableState.value.copy(isCameraOn = enabled)
    }

    fun switchCamera() {
        val engine = rtcEngine ?: return
        val result = engine.switchCamera()
        if (result != 0) setError("Agora could not switch camera (code $result)")
        else mutableState.value = mutableState.value.copy(isFrontCamera = !mutableState.value.isFrontCamera)
    }

    fun toggleSpeaker(): Boolean {
        val engine = rtcEngine ?: return mutableState.value.isSpeakerOn
        val enabled = !mutableState.value.isSpeakerOn
        val result = engine.setEnableSpeakerphone(enabled)
        if (result != 0) {
            setError("Agora could not change audio route (code $result)")
            return mutableState.value.isSpeakerOn
        }
        configureAudioRoute(enabled)
        mutableState.value = mutableState.value.copy(isSpeakerOn = enabled)
        return enabled
    }

    fun endCall() {
        durationJob?.cancel()
        durationJob = null
        joinTimeoutJob?.cancel()
        joinTimeoutJob = null
        val engine = rtcEngine
        rtcEngine = null
        if (engine != null) {
            runCatching { engine.leaveChannel() }
            RtcEngine.destroy()
        }
        configureAudioRoute(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.clearCommunicationDevice()
        }
        audioManager.mode = AudioManager.MODE_NORMAL
        remoteUid = null
        remoteSurface = null
        localSurface = null
        roomId = ""
        val error = mutableState.value.errorMessage
        mutableState.value = WebRtcCallState(
            engine = CallEngine.AGORA,
            statusText = error ?: "Call ended",
            errorMessage = error
        )
    }

    private suspend fun requestToken(): AgoraCredentials {
        val auth = SupabaseClient.restoreSession()
        check(auth.isSuccess) { auth.exceptionOrNull()?.message ?: "Sign in again for Agora token renewal" }
        val response = SupabaseClient.invokeFunction(
            "agora-call-token",
            JSONObject().put("room_id", roomId).put("uid", uid)
        ).getOrThrow()
        val json = JSONObject(response)
        val appId = json.optString("app_id")
        val token = json.optString("token")
        check(appId.matches(Regex("[A-Fa-f0-9]{32}"))) { "Agora App ID is not configured" }
        check(token.isNotBlank()) { "Agora token service returned an empty token" }
        return AgoraCredentials(appId, token)
    }

    private fun initializeEngine(appId: String) {
        val eventHandler = object : IRtcEngineEventHandler() {
            override fun onJoinChannelSuccess(channel: String?, joinedUid: Int, elapsed: Int) {
                scope.launch {
                    joinTimeoutJob?.cancel()
                    joinTimeoutJob = null
                    mutableState.value = mutableState.value.copy(statusText = "Connected", errorMessage = null)
                    startDurationTimer()
                }
            }

            override fun onUserJoined(joinedUid: Int, elapsed: Int) {
                scope.launch {
                    remoteUid = joinedUid
                    remoteSurface?.let {
                        rtcEngine?.setupRemoteVideo(VideoCanvas(it, VideoCanvas.RENDER_MODE_FIT, joinedUid))
                    }
                    mutableState.value = mutableState.value.copy(
                        remoteUid = joinedUid.toString(),
                        statusText = "Connected"
                    )
                }
            }

            override fun onUserOffline(uid: Int, reason: Int) {
                scope.launch {
                    if (remoteUid == uid) {
                        remoteUid = null
                        mutableState.value = mutableState.value.copy(
                            remoteUid = null,
                            statusText = "Other participant left"
                        )
                    }
                }
            }

            override fun onError(errorCode: Int) {
                if (errorCode != 0) scope.launch {
                    fail("Agora RTC error $errorCode")
                }
            }

            override fun onTokenPrivilegeWillExpire(token: String?) {
                scope.launch {
                    try {
                        val credentials = requestToken()
                        val result = rtcEngine?.renewToken(credentials.token) ?: -1
                        if (result != 0) fail("Agora rejected the renewed token (code $result)")
                    } catch (error: Exception) {
                        fail("Agora token renewal failed: ${error.message}")
                    }
                }
            }
        }
        val config = RtcEngineConfig().apply {
            mContext = appContext
            mAppId = appId
            mEventHandler = eventHandler
        }
        rtcEngine = RtcEngine.create(config).also { engine ->
            engine.setChannelProfile(Constants.CHANNEL_PROFILE_COMMUNICATION)
            engine.enableAudio()
            if (isVideoCall) engine.enableVideo()
            engine.setEnableSpeakerphone(true)
            localSurface?.let { surface ->
                engine.setupLocalVideo(VideoCanvas(surface, VideoCanvas.RENDER_MODE_FIT, 0))
                if (isVideoCall) engine.startPreview()
            }
            remoteSurface?.let { surface ->
                remoteUid?.let { engine.setupRemoteVideo(VideoCanvas(surface, VideoCanvas.RENDER_MODE_FIT, it)) }
            }
        }
    }

    private fun startDurationTimer() {
        durationJob?.cancel()
        durationJob = scope.launch {
            while (mutableState.value.isInCall) {
                delay(1_000)
                mutableState.value = mutableState.value.copy(
                    callDurationSeconds = mutableState.value.callDurationSeconds + 1
                )
            }
        }
    }

    private fun fail(message: String) {
        setError(message)
        endCall()
    }

    private fun setError(message: String) {
        mutableState.value = mutableState.value.copy(
            isInCall = false,
            statusText = "Call unavailable",
            errorMessage = message
        )
    }

    private fun configureAudioRoute(speaker: Boolean) {
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val type = if (speaker) AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            audioManager.availableCommunicationDevices.firstOrNull { it.type == type }?.let {
                audioManager.setCommunicationDevice(it)
            }
        } else {
            @Suppress("DEPRECATION")
            run { audioManager.isSpeakerphoneOn = speaker }
        }
    }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private fun isUuid(value: String) = runCatching { UUID.fromString(value) }.isSuccess

    private data class AgoraCredentials(val appId: String, val token: String)
}
