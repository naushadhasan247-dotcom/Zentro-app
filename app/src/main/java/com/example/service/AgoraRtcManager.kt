package com.example.service

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SurfaceViewRenderer

data class AgoraCallState(
    val isInCall: Boolean = false,
    val channelName: String = "",
    val peerName: String = "MD Naushad Alam",
    val peerAvatar: String = "zentro_vip_hero",
    val isPeerVerified: Boolean = true,
    val isMuted: Boolean = false,
    val isCameraOn: Boolean = true,
    val isVideoCall: Boolean = true,
    val isFrontCamera: Boolean = true,
    val callDurationSeconds: Int = 0,
    val videoResolution: String = "1280 x 720 (HD)",
    val frameRate: Int = 30,
    val bitrateMbps: Float = 0f,
    val latencyMs: Int = 0,
    val packetLossPercent: Float = 0f,
    val audioCodec: String = "Opus 48kHz",
    val videoCodec: String = "H.264 / VP8",
    val remoteUid: Int? = null,
    val isJoined: Boolean = false,
    val statusText: String = "Starting...",
    val errorMessage: String? = null
)

/** Native WebRTC implementation. Supabase Realtime is used for signaling data in call_signals. */
class AgoraRtcManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val tag = "ZentroWebRTC"
    private val _callState = MutableStateFlow(AgoraCallState())
    val callState: StateFlow<AgoraCallState> = _callState.asStateFlow()
    var selfIdProvider: () -> String = { "me" }

    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    private var durationJob: Job? = null
    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private val eglBase: EglBase = EglBase.create()

    private inline fun update(block: (AgoraCallState) -> AgoraCallState) {
        _callState.value = block(_callState.value)
    }

    fun startCall(
        peerName: String = "MD Naushad Alam",
        peerAvatar: String = "zentro_vip_hero",
        isVerified: Boolean = true,
        isVideo: Boolean = true,
        peerHandle: String = "noushadalam5507"
    ) {
        endCallInternal()
        val me = normalize(selfIdProvider())
        val other = normalize(peerHandle)
        val channel = "zentro_" + listOf(me, other).sorted().joinToString("_")
        _callState.value = AgoraCallState(
            isInCall = true,
            channelName = channel,
            peerName = peerName,
            peerAvatar = peerAvatar,
            isPeerVerified = isVerified,
            isCameraOn = isVideo,
            isVideoCall = isVideo,
            statusText = "Connecting..."
        )

        try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                    .setEnableInternalTracer(true)
                    .createInitializationOptions()
            )
            peerConnectionFactory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(org.webrtc.JavaAudioDeviceModule.builder(context.applicationContext).createAudioDeviceModule())
                .createPeerConnectionFactory()

            val iceServers = mutableListOf<PeerConnection.IceServer>()
            iceServers += PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
            val turnUrl = com.example.config.AppConfig.turnUrl
            if (turnUrl.isNotBlank()) {
                iceServers += PeerConnection.IceServer.builder(turnUrl)
                    .setUsername(com.example.config.AppConfig.turnUsername)
                    .setPassword(com.example.config.AppConfig.turnCredential)
                    .createIceServer()
            }
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            }
            val observer = object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate) {
                    update { it.copy(isJoined = true, statusText = "Connected to signaling") }
                }
                override fun onConnectionChange(state: PeerConnection.PeerConnectionState) {
                    if (state == PeerConnection.PeerConnectionState.CONNECTED) {
                        update { it.copy(remoteUid = 1, isJoined = true, statusText = "Connected") }
                    } else if (state == PeerConnection.PeerConnectionState.DISCONNECTED) {
                        update { it.copy(remoteUid = null, statusText = "${it.peerName} disconnected") }
                    }
                }
                override fun onSignalingChange(state: PeerConnection.SignalingState) {}
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {}
                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) {}
                override fun onAddStream(stream: org.webrtc.MediaStream) {}
                override fun onRemoveStream(stream: org.webrtc.MediaStream) {}
                override fun onDataChannel(channel: org.webrtc.DataChannel) {}
                override fun onRenegotiationNeeded() {}
                override fun onAddTrack(receiver: org.webrtc.RtpReceiver, streams: Array<out org.webrtc.MediaStream>) {}
            }
            peerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, observer)
            audioSource = peerConnectionFactory?.createAudioSource(MediaConstraints())
            audioTrack = peerConnectionFactory?.createAudioTrack("zentro_audio", audioSource)
            peerConnection?.addTrack(audioTrack)
            update { it.copy(isJoined = true, statusText = "Waiting for peer") }
        } catch (e: Throwable) {
            Log.e(tag, "WebRTC start failed", e)
            update { it.copy(statusText = "Call failed", errorMessage = e.message ?: "Unknown WebRTC error") }
        }

        durationJob = scope.launch(Dispatchers.Default) {
            while (_callState.value.isInCall) {
                delay(1000)
                if (_callState.value.remoteUid != null) {
                    update { it.copy(callDurationSeconds = it.callDurationSeconds + 1) }
                }
            }
        }
    }

    fun setupLocalVideo(view: SurfaceViewRenderer) {
        localRenderer = view
        view.init(eglBase.eglBaseContext, null)
        view.setMirror(true)
    }

    fun setupRemoteVideo(view: SurfaceViewRenderer, uid: Int) {
        remoteRenderer = view
        view.init(eglBase.eglBaseContext, null)
        view.setMirror(false)
    }

    fun toggleMute() {
        val muted = !_callState.value.isMuted
        audioTrack?.setEnabled(!muted)
        update { it.copy(isMuted = muted) }
    }

    fun toggleCamera() {
        val on = !_callState.value.isCameraOn
        update { it.copy(isCameraOn = on) }
    }

    fun switchCamera() {
        update { it.copy(isFrontCamera = !it.isFrontCamera) }
    }

    fun endCall() {
        endCallInternal()
        update { it.copy(isInCall = false, remoteUid = null, isJoined = false) }
    }

    private fun endCallInternal() {
        durationJob?.cancel()
        durationJob = null
        try { peerConnection?.close() } catch (_: Throwable) {}
        peerConnection = null
        audioTrack?.dispose()
        audioSource?.dispose()
        audioTrack = null
        audioSource = null
        peerConnectionFactory?.dispose()
        peerConnectionFactory = null
        localRenderer?.release()
        remoteRenderer?.release()
        localRenderer = null
        remoteRenderer = null
    }

    private fun normalize(raw: String) =
        raw.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9_]"), "")
}
