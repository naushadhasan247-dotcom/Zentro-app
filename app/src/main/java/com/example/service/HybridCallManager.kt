package com.example.service

import android.content.Context
import android.view.SurfaceView
import com.example.data.remote.RemoteConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.webrtc.SurfaceViewRenderer

class HybridCallManager(
    context: Context,
    private val scope: CoroutineScope
) {
    private val webRtc = WebRtcCallManager(context, scope)
    private val agora = AgoraRtcManager(context, scope)
    private val mutableState = MutableStateFlow(WebRtcCallState())
    val callState: StateFlow<WebRtcCallState> = mutableState

    var selfIdProvider: () -> String = { "" }
        set(value) {
            field = value
            webRtc.selfIdProvider = value
            agora.selfIdProvider = value
        }
    var callingConfigProvider: () -> RemoteConfig? = { null }

    private var activeEngine = CallEngine.WEBRTC
    private var stateJob: Job? = null
    private var autoFallbackUsed = false

    fun startCall(peerName: String, peerId: String, isVideo: Boolean = false) {
        val config = callingConfigProvider()
        when (config?.callingMode?.trim()?.uppercase()) {
            "AGORA" -> startAgora(peerName, peerId, isVideo)
            "AUTO" -> startWebRtc(peerName, peerId, isVideo, allowFallback = true)
            else -> startWebRtc(peerName, peerId, isVideo, allowFallback = false)
        }
    }

    fun setupLocalVideo(renderer: SurfaceViewRenderer) {
        if (activeEngine == CallEngine.WEBRTC) webRtc.setupLocalVideo(renderer)
    }

    fun setupRemoteVideo(renderer: SurfaceViewRenderer, remoteUid: String) {
        if (activeEngine == CallEngine.WEBRTC) webRtc.setupRemoteVideo(renderer, remoteUid)
    }

    fun setupLocalVideo(surface: SurfaceView) {
        if (activeEngine == CallEngine.AGORA) agora.setupLocalVideo(surface)
    }

    fun setupRemoteVideo(surface: SurfaceView, remoteUid: Int) {
        if (activeEngine == CallEngine.AGORA) agora.setupRemoteVideo(surface, remoteUid)
    }

    fun toggleMute() {
        if (activeEngine == CallEngine.AGORA) agora.toggleMute() else webRtc.toggleMute()
    }

    fun toggleCamera() {
        if (activeEngine == CallEngine.AGORA) agora.toggleCamera() else webRtc.toggleCamera()
    }

    fun switchCamera() {
        if (activeEngine == CallEngine.AGORA) agora.switchCamera() else webRtc.switchCamera()
    }

    fun toggleSpeaker(): Boolean =
        if (activeEngine == CallEngine.AGORA) agora.toggleSpeaker() else webRtc.toggleSpeaker()

    fun endCall() {
        stateJob?.cancel()
        stateJob = null
        if (activeEngine == CallEngine.AGORA) agora.endCall() else webRtc.endCall()
        mutableState.value = WebRtcCallState(statusText = "Call ended")
    }

    private fun startWebRtc(
        peerName: String,
        peerId: String,
        isVideo: Boolean,
        allowFallback: Boolean
    ) {
        activeEngine = CallEngine.WEBRTC
        autoFallbackUsed = false
        webRtc.startCall(peerName, peerId, isVideo)
        observe(webRtc.callState) { state ->
            mutableState.value = state.copy(engine = CallEngine.WEBRTC)
            if (allowFallback && !autoFallbackUsed && state.fallbackEligible) {
                autoFallbackUsed = true
                val config = callingConfigProvider()
                activeEngine = CallEngine.AGORA
                webRtc.endCall()
                mutableState.value = WebRtcCallState(
                    engine = CallEngine.AGORA,
                    peerName = peerName,
                    isInCall = true,
                    isVideoCall = isVideo,
                    isCameraOn = isVideo,
                    statusText = "WebRTC failed; starting Agora",
                    errorMessage = state.errorMessage
                )
                startAgora(peerName, peerId, isVideo, config)
            }
        }
    }

    private fun startAgora(
        peerName: String,
        peerId: String,
        isVideo: Boolean,
        config: RemoteConfig? = callingConfigProvider()
    ) {
        activeEngine = CallEngine.AGORA
        stateJob?.cancel()
        stateJob = null
        if (config?.agoraAppId.orEmpty().isBlank()) {
            mutableState.value = WebRtcCallState(
                engine = CallEngine.AGORA,
                peerName = peerName,
                statusText = "Call unavailable",
                errorMessage = "Agora App ID is not configured in VIP Admin settings"
            )
            return
        }
        agora.startCall(peerName, peerId, isVideo)
        observe(agora.callState) { state ->
            mutableState.value = state.copy(engine = CallEngine.AGORA)
        }
    }

    private fun observe(
        source: StateFlow<WebRtcCallState>,
        onState: (WebRtcCallState) -> Unit
    ) {
        stateJob?.cancel()
        stateJob = scope.launch {
            source.collect { state ->
                if (state.engine == activeEngine) onState(state)
            }
        }
    }
}
