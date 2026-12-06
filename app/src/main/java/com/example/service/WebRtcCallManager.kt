package com.example.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager
import com.example.data.remote.SupabaseClient
import com.example.data.remote.SupabaseRealtimeSignaling
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.UUID
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class CallEngine { WEBRTC, AGORA }

data class WebRtcCallState(
    val engine: CallEngine = CallEngine.WEBRTC,
    val peerName: String = "",
    val isInCall: Boolean = false,
    val isVideoCall: Boolean = false,
    val isMuted: Boolean = false,
    val isCameraOn: Boolean = false,
    val isFrontCamera: Boolean = true,
    val isSpeakerOn: Boolean = true,
    val callDurationSeconds: Int = 0,
    val remoteUid: String? = null,
    val statusText: String = "Idle",
    val errorMessage: String? = null,
    val channelName: String = "",
    val iceRouteStatus: String = "TURN route not requested",
    val fallbackEligible: Boolean = false
)

class WebRtcCallManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mutableState = kotlinx.coroutines.flow.MutableStateFlow(WebRtcCallState())
    val callState: kotlinx.coroutines.flow.StateFlow<WebRtcCallState> = mutableState

    var selfIdProvider: () -> String = { SupabaseClient.currentUserId.orEmpty() }
    private var peerId = ""
    private var roomId = ""
    private var signaling: SupabaseRealtimeSignaling? = null
    private var iceServers: List<PeerConnection.IceServer> = emptyList()
    private var iceRouteStatus = "TURN route not requested"
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var egl: EglBase? = null
    private var cameraCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var queuedCandidates = mutableListOf<IceCandidate>()
    private var durationJob: Job? = null
    private var readinessJob: Job? = null
    private var recoveryJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var iceRestartInProgress = false
    @Volatile private var remoteRestartInProgress = false
    private var offerCreated = false
    @Volatile private var closed = false
    private val localRenderers = CopyOnWriteArraySet<SurfaceViewRenderer>()
    private val remoteRenderers = CopyOnWriteArraySet<SurfaceViewRenderer>()
    private val initializedRenderers = CopyOnWriteArraySet<SurfaceViewRenderer>()

    fun startCall(peerName: String, peerId: String, isVideo: Boolean = false) {
        if (mutableState.value.isInCall) {
            updateError("A call is already active")
            return
        }
        val selfId = selfIdProvider()
        if (selfId.isBlank() || selfId == "guest_unauthenticated") {
            updateError("Sign in to place calls")
            return
        }
        if (!isUuid(selfId) || !isUuid(peerId) || selfId == peerId) {
            updateError("Call requires valid Supabase account IDs")
            return
        }
        if (!hasPermission(Manifest.permission.RECORD_AUDIO) ||
            (isVideo && !hasPermission(Manifest.permission.CAMERA))) {
            updateError("Grant microphone${if (isVideo) " and camera" else ""} permission before calling")
            return
        }

        this.peerId = peerId
        closed = false
        iceRouteStatus = "Requesting short-lived TURN credentials"
        iceRestartInProgress = false
        remoteRestartInProgress = false
        mutableState.value = WebRtcCallState(
            peerName = peerName,
            isInCall = true,
            isVideoCall = isVideo,
            isCameraOn = isVideo,
            statusText = "Creating secure call room"
        )
        scope.launch {
            val auth = SupabaseClient.restoreSession()
            if (auth.isFailure || SupabaseClient.currentUserId != selfId) {
                updateError(auth.exceptionOrNull()?.message ?: "Sign in again before calling")
                endCall()
                return@launch
            }
            val room = SupabaseClient.rpc(
                "ensure_call_room",
                JSONObject().put("p_target_id", peerId)
            )
            if (room.isFailure) {
                updateError(room.exceptionOrNull()?.message ?: "Call room could not be authorized")
                endCall()
                return@launch
            }
            roomId = room.getOrThrow().trim().trim('"')
            if (!isUuid(roomId)) {
                updateError("Supabase returned an invalid call room")
                endCall()
                return@launch
            }
            mutableState.value = mutableState.value.copy(
                channelName = roomId,
                statusText = "Connecting secure signaling",
                iceRouteStatus = "Requesting short-lived TURN credentials"
            )
            try {
                iceServers = requestIceServers()
                mutableState.value = mutableState.value.copy(
                    iceRouteStatus = iceRouteStatus
                )
                initializePeer(isVideo)
                var hasJoinedSignaling = false
                val channel = SupabaseRealtimeSignaling(
                    roomId = roomId,
                    scope = scope,
                    onJoined = {
                        if (hasJoinedSignaling) {
                            recoveryJob?.cancel()
                            recoveryJob = null
                            iceRestartInProgress = false
                            mutableState.value = mutableState.value.copy(statusText = "Signaling reconnected; recovering media")
                            scheduleIceRestart()
                        } else {
                            hasJoinedSignaling = true
                            mutableState.value = mutableState.value.copy(statusText = "Waiting for the other participant")
                        }
                        startReadinessSignals()
                    },
                    onSignal = ::handleSignal,
                    onError = { message ->
                        scope.launch {
                            updateError(message)
                            endCall()
                        }
                    }
                )
                signaling = channel
                channel.connect()
                configureAudioRoute(true)
                startNetworkMonitoring()
            } catch (error: Exception) {
                updateError(error.message ?: "WebRTC could not start")
                endCall()
            }
        }
    }

    private fun shouldRestartForNetworkChange(): Boolean {
        if (closed || !mutableState.value.isInCall) return false
        return when (peerConnection?.iceConnectionState()) {
            PeerConnection.IceConnectionState.CONNECTED,
            PeerConnection.IceConnectionState.COMPLETED,
            PeerConnection.IceConnectionState.DISCONNECTED,
            PeerConnection.IceConnectionState.FAILED -> true
            else -> false
        }
    }

    fun setupLocalVideo(renderer: SurfaceViewRenderer) {
        localRenderers.add(renderer)
        initializeRenderer(renderer, mirror = mutableState.value.isFrontCamera)
        localVideoTrack?.addSink(renderer)
    }

    fun setupRemoteVideo(renderer: SurfaceViewRenderer, @Suppress("UNUSED_PARAMETER") remoteUid: String) {
        remoteRenderers.add(renderer)
        initializeRenderer(renderer, mirror = false)
        remoteVideoTrack?.addSink(renderer)
    }

    private fun initializeRenderer(renderer: SurfaceViewRenderer, mirror: Boolean) {
        val base = egl ?: return
        if (!initializedRenderers.add(renderer)) return
        renderer.init(base.eglBaseContext, null)
        renderer.setEnableHardwareScaler(true)
        renderer.setMirror(mirror)
    }

    fun toggleMute() {
        val muted = !mutableState.value.isMuted
        localAudioTrack?.setEnabled(!muted)
        mutableState.value = mutableState.value.copy(isMuted = muted)
    }

    fun toggleCamera() {
        if (!mutableState.value.isVideoCall) return
        val enabled = !mutableState.value.isCameraOn
        localVideoTrack?.setEnabled(enabled)
        if (enabled && cameraCapturer == null) {
            updateError("Camera track is unavailable")
            return
        }
        mutableState.value = mutableState.value.copy(isCameraOn = enabled)
    }

    fun switchCamera() {
        val capturer = cameraCapturer ?: return
        capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                mutableState.value = mutableState.value.copy(isFrontCamera = isFrontCamera)
                localRenderers.forEach { it.setMirror(isFrontCamera) }
            }

            override fun onCameraSwitchError(errorDescription: String?) {
                updateError(errorDescription ?: "Could not switch camera")
            }
        })
    }

    fun toggleSpeaker(): Boolean {
        val enabled = !mutableState.value.isSpeakerOn
        configureAudioRoute(enabled)
        mutableState.value = mutableState.value.copy(isSpeakerOn = enabled)
        return enabled
    }

    fun endCall() {
        if (closed) return
        closed = true
        if (roomId.isNotBlank()) {
            signaling?.send("hangup", JSONObject().put("from", selfIdProvider()))
        }
        readinessJob?.cancel()
        readinessJob = null
        durationJob?.cancel()
        durationJob = null
        recoveryJob?.cancel()
        recoveryJob = null
        networkCallback?.let { callback ->
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
        networkCallback = null
        iceRestartInProgress = false
        signaling?.close()
        signaling = null
        peerConnection?.close()
        peerConnection?.dispose()
        peerConnection = null
        localVideoTrack?.let { track -> localRenderers.forEach(track::removeSink) }
        remoteVideoTrack?.let { track -> remoteRenderers.forEach(track::removeSink) }
        initializedRenderers.forEach { runCatching { it.release() } }
        initializedRenderers.clear()
        localRenderers.clear()
        remoteRenderers.clear()
        cameraCapturer?.let { capturer ->
            runCatching { capturer.stopCapture() }
            capturer.dispose()
        }
        cameraCapturer = null
        localVideoTrack?.dispose()
        localVideoTrack = null
        remoteVideoTrack = null
        localAudioTrack?.dispose()
        localAudioTrack = null
        videoSource?.dispose()
        videoSource = null
        audioSource?.dispose()
        audioSource = null
        surfaceTextureHelper?.dispose()
        surfaceTextureHelper = null
        factory?.dispose()
        factory = null
        egl?.release()
        egl = null
        queuedCandidates.clear()
        offerCreated = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.clearCommunicationDevice()
        } else {
            @Suppress("DEPRECATION")
            run { audioManager.isSpeakerphoneOn = false }
        }
        audioManager.mode = AudioManager.MODE_NORMAL
        val previousState = mutableState.value
        mutableState.value = WebRtcCallState(
            statusText = previousState.errorMessage ?: "Call ended",
            errorMessage = previousState.errorMessage,
            fallbackEligible = previousState.fallbackEligible
        )
        roomId = ""
    }

    private fun initializePeer(isVideo: Boolean) {
        synchronized(PeerConnectionFactory::class.java) {
            if (!factoryInitialized) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext).createInitializationOptions()
                )
                factoryInitialized = true
            }
        }
        egl = EglBase.create()
        val base = requireNotNull(egl)
        localRenderers.forEach { initializeRenderer(it, mirror = mutableState.value.isFrontCamera) }
        remoteRenderers.forEach { initializeRenderer(it, mirror = false) }
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(base.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(base.eglBaseContext))
            .createPeerConnectionFactory()

        val configuration = PeerConnection.RTCConfiguration(
            iceServers.ifEmpty(::googleStunServers)
        ).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        peerConnection = requireNotNull(factory?.createPeerConnection(configuration, peerObserver()))
        audioSource = factory?.createAudioSource(MediaConstraints())
        localAudioTrack = factory?.createAudioTrack("zentro-audio", audioSource)
        localAudioTrack?.setEnabled(true)
        peerConnection?.addTrack(requireNotNull(localAudioTrack), listOf("zentro-stream"))

        if (isVideo) {
            val enumerator = Camera2Enumerator(appContext)
            val cameraName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                ?: enumerator.deviceNames.firstOrNull()
                ?: throw IllegalStateException("No camera is available")
            cameraCapturer = enumerator.createCapturer(cameraName, null)
                ?: throw IllegalStateException("Could not open camera")
            videoSource = factory?.createVideoSource(false)
            surfaceTextureHelper = SurfaceTextureHelper.create("ZentroVideoCapture", base.eglBaseContext)
            cameraCapturer?.initialize(
                surfaceTextureHelper,
                appContext,
                requireNotNull(videoSource).capturerObserver
            )
            cameraCapturer?.startCapture(1280, 720, 30)
            localVideoTrack = factory?.createVideoTrack("zentro-video", videoSource)
            localVideoTrack?.setEnabled(true)
            peerConnection?.addTrack(requireNotNull(localVideoTrack), listOf("zentro-stream"))
            localRenderers.forEach(localVideoTrack!!::addSink)
        }
    }

    private fun peerObserver() = object : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
            when (state) {
                PeerConnection.IceConnectionState.CONNECTED,
                PeerConnection.IceConnectionState.COMPLETED -> {
                    recoveryJob?.cancel()
                    recoveryJob = null
                    iceRestartInProgress = false
                    remoteRestartInProgress = false
                    mutableState.value = mutableState.value.copy(statusText = "Connected", errorMessage = null)
                    readinessJob?.cancel()
                    if (durationJob == null) startDurationTimer()
                }
                PeerConnection.IceConnectionState.FAILED -> {
                    mutableState.value = mutableState.value.copy(
                        statusText = "ICE connection failed; attempting recovery",
                        errorMessage = "Checking network and TURN configuration"
                    )
                    scheduleIceRestart()
                }
                PeerConnection.IceConnectionState.DISCONNECTED -> {
                    mutableState.value = mutableState.value.copy(statusText = "Connection interrupted")
                    scheduleIceRestart()
                }
                else -> Unit
            }
        }
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
        override fun onIceCandidate(candidate: IceCandidate?) {
            candidate ?: return
            signaling?.send("candidate", JSONObject()
                .put("from", selfIdProvider())
                .put("sdp_mid", candidate.sdpMid)
                .put("sdp_mline_index", candidate.sdpMLineIndex)
                .put("candidate", candidate.sdp))
        }
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
        override fun onAddStream(stream: org.webrtc.MediaStream?) {
            stream?.videoTracks?.firstOrNull()?.let(::setRemoteVideo)
        }
        override fun onRemoveStream(stream: org.webrtc.MediaStream?) = Unit
        override fun onDataChannel(channel: org.webrtc.DataChannel?) = Unit
        override fun onRenegotiationNeeded() = Unit
        override fun onAddTrack(
            receiver: org.webrtc.RtpReceiver?,
            streams: Array<out org.webrtc.MediaStream>?
        ) {
            receiver?.track()?.let { track ->
                if (track is VideoTrack) setRemoteVideo(track)
            }
        }
        override fun onTrack(transceiver: RtpTransceiver?) {
            val track = transceiver?.receiver?.track()
            if (track is VideoTrack) setRemoteVideo(track)
        }
        override fun onConnectionChange(state: PeerConnection.PeerConnectionState?) = Unit
    }

    private fun setRemoteVideo(track: VideoTrack) {
        if (closed) return
        remoteVideoTrack?.let { previous -> remoteRenderers.forEach(previous::removeSink) }
        remoteVideoTrack = track
        track.setEnabled(true)
        remoteRenderers.forEach { initializeRenderer(it, mirror = false) }
        remoteRenderers.forEach(track::addSink)
        mutableState.value = mutableState.value.copy(remoteUid = "remote")
    }

    private fun handleSignal(event: String, payload: JSONObject) {
        if (closed) return
        if (payload.optString("from") == selfIdProvider()) return
        when (event) {
            "ready" -> {
                if (selfIdProvider() < peerId && !offerCreated) {
                    offerCreated = true
                    scope.launch { createAndSendOffer() }
                }
            }
            "offer" -> {
                if (selfIdProvider() < peerId) return
                scope.launch {
                    try {
                        val sdp = payload.optString("sdp")
                        if (sdp.isBlank()) return@launch
                        requireNotNull(peerConnection).setRemoteDescriptionSuspend(
                            SessionDescription(SessionDescription.Type.OFFER, sdp)
                        )
                        remoteRestartInProgress = false
                        applyQueuedCandidates()
                        val answer = requireNotNull(peerConnection).createAnswerSuspend()
                        requireNotNull(peerConnection).setLocalDescriptionSuspend(answer)
                        signaling?.send("answer", JSONObject().put("from", selfIdProvider()).put("sdp", answer.description))
                        applyQueuedCandidates()
                        mutableState.value = mutableState.value.copy(statusText = "Answer sent; connecting")
                    } catch (error: Exception) {
                        updateError(error.message ?: "Could not answer the call")
                        endCall()
                    }
                }
            }
            "answer" -> {
                if (selfIdProvider() >= peerId) return
                scope.launch {
                    try {
                        val sdp = payload.optString("sdp")
                        if (sdp.isBlank()) return@launch
                        requireNotNull(peerConnection).setRemoteDescriptionSuspend(
                            SessionDescription(SessionDescription.Type.ANSWER, sdp)
                        )
                        applyQueuedCandidates()
                        mutableState.value = mutableState.value.copy(statusText = "Answer received; connecting")
                    } catch (error: Exception) {
                        updateError(error.message ?: "Could not apply the call answer")
                        endCall()
                    }
                }
            }
            "candidate" -> {
                val candidate = IceCandidate(
                    payload.optString("sdp_mid"),
                    payload.optInt("sdp_mline_index"),
                    payload.optString("candidate")
                )
                val connection = peerConnection ?: return
                if (connection.remoteDescription == null || remoteRestartInProgress) queuedCandidates.add(candidate)
                else if (!connection.addIceCandidate(candidate)) {
                    updateError("Could not apply a remote ICE candidate")
                    scheduleIceRestart()
                }
            }
            "ice_restart" -> remoteRestartInProgress = true
            "hangup" -> endCall()
        }
    }

    private suspend fun createAndSendOffer() {
        createAndSendOffer(iceRestart = false)
    }

    private suspend fun createAndSendOffer(iceRestart: Boolean) {
        val connection = peerConnection ?: return
        val channel = signaling ?: return
        try {
            if (iceRestart && !channel.send("ice_restart", JSONObject().put("from", selfIdProvider()))) {
                updateError("Could not request ICE restart")
                return
            }
            val offer = connection.createOfferSuspend(iceRestart)
            connection.setLocalDescriptionSuspend(offer)
            if (!channel.send(
                    "offer",
                    JSONObject()
                        .put("from", selfIdProvider())
                        .put("ice_restart", iceRestart)
                        .put("sdp", offer.description)
                )) {
                updateError("Could not send call offer")
            } else {
                mutableState.value = mutableState.value.copy(
                    statusText = if (iceRestart) "Restarting ICE connection" else "Offer sent; waiting for answer"
                )
            }
        } catch (error: Exception) {
            updateError(error.message ?: "Could not create call offer")
        }
    }

    private suspend fun applyQueuedCandidates() {
        val connection = peerConnection ?: return
        queuedCandidates.forEach { candidate ->
            if (!connection.addIceCandidate(candidate)) {
                throw IllegalStateException("Could not apply a queued remote ICE candidate")
            }
        }
        queuedCandidates.clear()
    }

    private fun startReadinessSignals() {
        readinessJob?.cancel()
        readinessJob = scope.launch {
            repeat(40) {
                if (closed || !mutableState.value.isInCall) return@launch
                signaling?.send("ready", JSONObject().put("from", selfIdProvider()))
                delay(1500)
            }
            if (mutableState.value.statusText.startsWith("Waiting")) {
                updateError("The other participant did not join the call")
                endCall()
            }
        }
    }

    private fun scheduleIceRestart() {
        if (iceRestartInProgress || closed) return
        iceRestartInProgress = true
        recoveryJob?.cancel()
        recoveryJob = scope.launch {
            delay(2_000)
            if (closed || peerConnection == null) return@launch
            if (selfIdProvider() < peerId) {
                createAndSendOffer(iceRestart = true)
            }
            delay(15_000)
            if (!closed && peerConnection?.iceConnectionState() != PeerConnection.IceConnectionState.CONNECTED &&
                peerConnection?.iceConnectionState() != PeerConnection.IceConnectionState.COMPLETED
            ) {
                updateError(
                    "WebRTC connection did not recover after ICE restart",
                    fallbackEligible = true
                )
                endCall()
            }
        }
    }

    private fun startNetworkMonitoring() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (shouldRestartForNetworkChange()) scheduleIceRestart()
            }

            override fun onLost(network: Network) {
                if (shouldRestartForNetworkChange()) scheduleIceRestart()
            }
        }
        try {
            connectivityManager.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        } catch (error: SecurityException) {
            updateError("Network-change recovery could not be enabled: ${error.message}")
        }
    }

    private suspend fun requestIceServers(): List<PeerConnection.IceServer> {
        val response = SupabaseClient.invokeFunction(
            "call-ice-config",
            JSONObject().put("room_id", roomId)
        )
        if (response.isFailure) {
            iceRouteStatus = "TURN unavailable; using Google STUN"
            return googleStunServers()
        }
        val servers = try {
            val config = JSONObject(response.getOrThrow())
            val iceServers = config.getJSONArray("ice_servers")
            buildList {
                for (index in 0 until iceServers.length()) {
                    val server = iceServers.getJSONObject(index)
                    val urls = server.optJSONArray("urls")
                    val urlList = if (urls != null) {
                        (0 until urls.length()).mapNotNull { urls.optString(it).takeIf(String::isNotBlank) }
                    } else {
                        listOf(server.optString("urls")).filter(String::isNotBlank)
                    }
                    if (urlList.isEmpty()) continue
                    urlList.forEach { url ->
                        val builder = PeerConnection.IceServer.builder(url)
                        server.optString("username").takeIf(String::isNotBlank)?.let(builder::setUsername)
                        server.optString("credential").takeIf(String::isNotBlank)?.let(builder::setPassword)
                        add(builder.createIceServer())
                    }
                }
            }.ifEmpty {
                googleStunServers()
            }
                .also {
                    iceRouteStatus = if (config.optBoolean("turn_configured")) {
                        "Google STUN + short-lived TURN configured"
                    } else {
                        "Google STUN only; TURN is not configured"
                    }
                }
        } catch (_: Exception) {
            iceRouteStatus = "Invalid ICE configuration; trying STUN only"
            googleStunServers()
        }
        return servers
    }

    private fun googleStunServers() = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
    )

    private fun startDurationTimer() {
        durationJob?.cancel()
        durationJob = scope.launch {
            while (mutableState.value.isInCall) {
                delay(1000)
                mutableState.value = mutableState.value.copy(
                    callDurationSeconds = mutableState.value.callDurationSeconds + 1
                )
            }
        }
    }

    private fun configureAudioRoute(speaker: Boolean) {
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val device = if (speaker) {
                audioManager.availableCommunicationDevices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                }
            } else {
                audioManager.availableCommunicationDevices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
            }
            if (device != null) audioManager.setCommunicationDevice(device)
        } else {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speaker
        }
    }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private fun updateError(message: String, fallbackEligible: Boolean = false) {
        mutableState.value = mutableState.value.copy(
            statusText = "Call unavailable",
            errorMessage = message,
            fallbackEligible = fallbackEligible
        )
    }

    private fun isUuid(value: String) = runCatching { UUID.fromString(value) }.isSuccess

    private suspend fun PeerConnection.createOfferSuspend(iceRestart: Boolean = false): SessionDescription =
        suspendCancellableCoroutine { continuation ->
            val constraints = MediaConstraints().apply {
                if (iceRestart) mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            }
            createOffer(object : SdpObserver {
                override fun onCreateSuccess(description: SessionDescription?) {
                    if (description == null) continuation.resumeWithException(IllegalStateException("Empty offer"))
                    else continuation.resume(description)
                }
                override fun onSetSuccess() = Unit
                override fun onCreateFailure(error: String?) {
                    continuation.resumeWithException(IllegalStateException(error ?: "Offer creation failed"))
                }
                override fun onSetFailure(error: String?) = Unit
            }, constraints)
        }

    private suspend fun PeerConnection.createAnswerSuspend(): SessionDescription =
        suspendCancellableCoroutine { continuation ->
            createAnswer(object : SdpObserver {
                override fun onCreateSuccess(description: SessionDescription?) {
                    if (description == null) continuation.resumeWithException(IllegalStateException("Empty answer"))
                    else continuation.resume(description)
                }
                override fun onSetSuccess() = Unit
                override fun onCreateFailure(error: String?) {
                    continuation.resumeWithException(IllegalStateException(error ?: "Answer creation failed"))
                }
                override fun onSetFailure(error: String?) = Unit
            }, MediaConstraints())
        }

    private suspend fun PeerConnection.setLocalDescriptionSuspend(description: SessionDescription) =
        setDescriptionSuspend { observer -> setLocalDescription(observer, description) }

    private suspend fun PeerConnection.setRemoteDescriptionSuspend(description: SessionDescription) =
        setDescriptionSuspend { observer -> setRemoteDescription(observer, description) }

    private suspend fun setDescriptionSuspend(action: (SdpObserver) -> Unit) =
        suspendCancellableCoroutine { continuation ->
            action(object : SdpObserver {
                override fun onCreateSuccess(description: SessionDescription?) = Unit
                override fun onSetSuccess() { continuation.resume(Unit) }
                override fun onCreateFailure(error: String?) = Unit
                override fun onSetFailure(error: String?) {
                    continuation.resumeWithException(IllegalStateException(error ?: "SDP update failed"))
                }
            })
        }

    companion object {
        @Volatile private var factoryInitialized = false
    }
}
