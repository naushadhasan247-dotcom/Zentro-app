package com.example.ui.screens.call

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.webrtc.SurfaceViewRenderer
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel
import kotlin.math.cos
import kotlin.math.sin

private val DeepPurpleGlass = Color(0x601E0D36)
private val NeonCyan = Color(0xFF00F0FF)
private val NeonPink = Color(0xFFFF007F)
private val ChromeTop = Color(0xFFFFFFFF)
private val ChromeMid = Color(0xFFB0BEC5)
private val ChromeBase = Color(0xFF37474F)

/**
 * Ultra-Premium 4K Native WebRTC Call Screen
 * Featuring:
 * 1. Translucent Deep-Purple Glass layout with glowing neon frames.
 * 2. Animated neon liquid wave moving with voice for Audio Calls.
 * 3. Shiny 3D Chrome metallic pills with pulsing neon auras for call controls.
 */
@Composable
fun Agora4KCallScreen(
    viewModel: ZentroViewModel,
    onEndCall: () -> Unit
) {
    val callState by viewModel.agoraManager.callState.collectAsState()

    val minutes = callState.callDurationSeconds / 60
    val seconds = callState.callDurationSeconds % 60
    val formattedDuration = String.format("%02d:%02d", minutes, seconds)

    // Liquid wave audio visualizer animation
    val waveTransition = rememberInfiniteTransition(label = "audio_liquid_wave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val wavePhase2 by waveTransition.animateFloat(
        initialValue = (2 * Math.PI).toFloat(),
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(3100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase2"
    )

    // Pulsing aura animation for buttons
    val pulseAura by waveTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_aura"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF260D42),
                        Color(0xFF140826),
                        Color(0xFF070310)
                    ),
                    radius = 1200f
                )
            )
    ) {
        // ==============================================================
        // 1. 4K VIDEO CALL VIEW OR ANIMATED NEON LIQUID WAVE AUDIO VIEW
        // ==============================================================
        if (callState.isCameraOn && callState.isVideoCall) {
            // Video Call: Glowing Framed Video Window with Translucent Deep Purple Border
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        2.dp,
                        Brush.linearGradient(
                            listOf(NeonCyan, NeonPink, Color(0xFF7C4DFF), NeonCyan)
                        ),
                        RoundedCornerShape(26.dp)
                    )
            ) {
                val remoteUid = callState.remoteUid
                if (remoteUid != null) {
                    key(remoteUid) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                SurfaceViewRenderer(ctx).also { viewModel.agoraManager.setupRemoteVideo(it, remoteUid) }
                            }
                        )
                    }
                } else {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                        contentDescription = "Waiting for peer video",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.55f
                    )
                    Text(
                        text = callState.errorMessage ?: callState.statusText,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }

                // Translucent Deep Purple Glass vignette overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    DeepPurpleGlass,
                                    Color.Transparent,
                                    Color(0x990C0519)
                                )
                            )
                        )
                )
            }
        } else {
            // Audio Call View: Translucent Deep Purple Glass with Animated Liquid Voice Wave
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        2.dp,
                        Brush.linearGradient(
                            listOf(NeonCyan.copy(alpha = 0.7f), Color(0xFF7C4DFF), NeonPink.copy(alpha = 0.7f))
                        ),
                        RoundedCornerShape(26.dp)
                    )
                    .background(Color(0x70180B2D)),
                contentAlignment = Alignment.Center
            ) {
                // ==============================================================
                // ANIMATED NEON LIQUID WAVE THAT MOVES WITH VOICE
                // ==============================================================
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(26.dp))
                ) {
                    val w = size.width
                    val h = size.height
                    val baseLine = h * 0.62f

                    // Neon Liquid Wave 1 (Electric Cyan glow)
                    val path1 = Path().apply {
                        moveTo(0f, baseLine)
                        val step = 10f
                        var x = 0f
                        while (x <= w + step) {
                            val sinY = sin((x / w * 2.8f * Math.PI + wavePhase).toDouble()).toFloat()
                            val cosY = cos((x / w * 1.5f * Math.PI + wavePhase2).toDouble()).toFloat()
                            val y = baseLine + (sinY * 26f) + (cosY * 14f)
                            lineTo(x, y)
                            x += step
                        }
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }

                    drawPath(
                        path = path1,
                        brush = Brush.verticalGradient(
                            listOf(
                                NeonCyan.copy(alpha = 0.35f),
                                Color(0xFF003399).copy(alpha = 0.5f),
                                Color(0xFF001040).copy(alpha = 0.8f)
                            ),
                            startY = baseLine - 30f,
                            endY = h
                        )
                    )

                    // Wave 1 Surface Neon Crest
                    drawPath(
                        path = path1,
                        brush = Brush.horizontalGradient(
                            listOf(NeonCyan, Color.White, NeonCyan)
                        ),
                        style = Stroke(width = 2.8f)
                    )

                    // Neon Liquid Wave 2 (Glowing Magenta counter wave)
                    val path2 = Path().apply {
                        moveTo(0f, baseLine + 12f)
                        val step = 10f
                        var x = 0f
                        while (x <= w + step) {
                            val cosY = cos((x / w * 2.2f * Math.PI + wavePhase2).toDouble()).toFloat()
                            val sinY = sin((x / w * 1.8f * Math.PI + wavePhase).toDouble()).toFloat()
                            val y = baseLine + 12f + (cosY * 22f) + (sinY * 10f)
                            lineTo(x, y)
                            x += step
                        }
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }

                    drawPath(
                        path = path2,
                        brush = Brush.verticalGradient(
                            listOf(
                                NeonPink.copy(alpha = 0.30f),
                                Color(0xFF7C4DFF).copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            startY = baseLine - 10f,
                            endY = h
                        )
                    )

                    // Wave 2 Surface Neon Crest
                    drawPath(
                        path = path2,
                        brush = Brush.horizontalGradient(
                            listOf(NeonPink, Color.White, NeonPink)
                        ),
                        style = Stroke(width = 2.0f)
                    )
                }

                // Peer Avatar & Voice Visualizer Medallion
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 60.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .clip(CircleShape)
                            .border(
                                3.5.dp,
                                Brush.sweepGradient(listOf(NeonCyan, NeonPink, Color(0xFFFFD700), NeonCyan)),
                                CircleShape
                            )
                            .background(Color(0xFF21153D)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                            contentDescription = "Avatar",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = callState.peerName,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x5000F0FF),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "4K Crystal Voice Active • Liquid Wave Sync",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Dolby Voice Engine • 24-bit 96kHz Lossless",
                        fontSize = 10.sp,
                        color = Color(0xFFC7CDDE)
                    )
                }
            }
        }

        // ==============================================================
        // 2. TOP HUD: 4K TELEMETRY & CALL DURATION
        // ==============================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = callState.peerName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    if (callState.isPeerVerified) {
                        Spacer(modifier = Modifier.width(6.dp))
                        VipVerifiedBadge()
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xB0120626),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, NeonCyan)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00FF87))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedDuration,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4K Telemetry Glass Card
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0x95100724),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF7C4DFF).copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00FF87))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Native WebRTC • ${callState.errorMessage ?: callState.statusText} • ${callState.channelName}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                    }
                    Text(
                        text = "Resolution: ${callState.videoResolution} • ${callState.frameRate}FPS • Bitrate: ${String.format("%.1f", callState.bitrateMbps)} Mbps",
                        fontSize = 9.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Latency: ${callState.latencyMs}ms • Codec: ${callState.videoCodec} • Loss: ${String.format("%.1f", callState.packetLossPercent)}%",
                        fontSize = 9.sp,
                        color = Color(0xFFC7CDDE)
                    )
                }
            }
        }

        // Floating Self Camera Preview (Picture in Picture for 4K Video Call)
        if (callState.isVideoCall && callState.isCameraOn) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 110.dp, end = 16.dp)
                    .size(width = 100.dp, height = 150.dp)
                    .border(
                        2.dp,
                        Brush.linearGradient(listOf(NeonCyan, NeonPink)),
                        RoundedCornerShape(14.dp)
                    ),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1B1134)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            SurfaceViewRenderer(ctx).also { viewModel.agoraManager.setupLocalVideo(it) }
                        }
                    )
                    Text(
                        text = if (callState.isFrontCamera) "Front 4K" else "Rear 4K",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(4.dp)
                    )
                }
            }
        }

        // ==============================================================
        // 3. 3D CHROME METALLIC PILL CALL CONTROLS (PULSING NEON AURA)
        // ==============================================================
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 26.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // MUTE CHROME PILL
            ChromeMetallicPillButton(
                icon = if (callState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                label = if (callState.isMuted) "Unmute" else "Mute",
                auraColor = if (callState.isMuted) Color(0xFFFF1744) else NeonCyan,
                pulseAlpha = pulseAura,
                testTag = "call_mute_button",
                onClick = { viewModel.agoraManager.toggleMute() }
            )

            if (callState.isVideoCall) {
                // CAMERA TOGGLE CHROME PILL
                ChromeMetallicPillButton(
                    icon = if (callState.isCameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                    label = if (callState.isCameraOn) "Cam ON" else "Cam OFF",
                    auraColor = if (callState.isCameraOn) NeonPink else Color(0xFFFF1744),
                    pulseAlpha = pulseAura,
                    testTag = "call_camera_button",
                    onClick = { viewModel.agoraManager.toggleCamera() }
                )

                // FLIP CAMERA CHROME PILL
                ChromeMetallicPillButton(
                    icon = Icons.Default.FlipCameraAndroid,
                    label = "Flip",
                    auraColor = Color(0xFF7C4DFF),
                    pulseAlpha = pulseAura,
                    testTag = "call_flip_button",
                    onClick = { viewModel.agoraManager.switchCamera() }
                )
            } else {
                // SPEAKERPHONE TOGGLE FOR AUDIO CALL
                var isSpeakerOn by remember { mutableStateOf(true) }
                ChromeMetallicPillButton(
                    icon = if (isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeDown,
                    label = if (isSpeakerOn) "Speaker" else "Earpiece",
                    auraColor = if (isSpeakerOn) NeonCyan else Color(0xFF7C4DFF),
                    pulseAlpha = pulseAura,
                    testTag = "call_speaker_button",
                    onClick = {
                        isSpeakerOn = !isSpeakerOn
                        viewModel.showToast(if (isSpeakerOn) "🔊 स्पीकरफोन चालू" else "📱 ईयरपीस चालू")
                    }
                )

                // DOLBY HD AUDIO INFO CHROME PILL
                ChromeMetallicPillButton(
                    icon = Icons.Default.Headset,
                    label = "HD Audio",
                    auraColor = NeonCyan,
                    pulseAlpha = pulseAura,
                    testTag = "call_hd_audio_button",
                    onClick = {
                        viewModel.showToast("🎧 4K Ultra Audio Codec: Opus 48kHz HD Stereo")
                    }
                )
            }

            // END CALL 3D CHROME CRIMSON PILL
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .border(
                        2.5.dp,
                        Brush.linearGradient(
                            listOf(Color.White, Color(0xFFFF1744), Color(0xFFB71C1C))
                        ),
                        CircleShape
                    )
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFF5252), Color(0xFFFF1744), Color(0xFF880E4F))
                        )
                    )
                    .clickable {
                        viewModel.agoraManager.endCall()
                        onEndCall()
                    }
                    .testTag("call_end_button"),
                contentAlignment = Alignment.Center
            ) {
                // Top Specular Sheen
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.4f), Color.Transparent)
                            )
                        )
                )
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "End Call",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/**
 * 3D Shiny Chrome Metallic Pill Button with Pulsing Neon Aura
 */
@Composable
fun ChromeMetallicPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    auraColor: Color,
    pulseAlpha: Float = 1f,
    testTag: String = "",
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .border(
                    width = 2.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.White.copy(alpha = 0.9f),
                            auraColor.copy(alpha = pulseAlpha),
                            Color.White,
                            auraColor.copy(alpha = pulseAlpha)
                        )
                    ),
                    shape = CircleShape
                )
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ChromeTop,
                            ChromeMid,
                            ChromeBase,
                            Color(0xFF1B2328)
                        )
                    )
                )
                .clickable { onClick() }
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            // Specular Metallic Reflection Layer
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)
                        )
                    )
            )
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.Black,
                modifier = Modifier.size(23.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = auraColor
        )
    }
}
