package com.example.ui.screens.reels

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.view.ViewGroup
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.Reel
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

@Composable
fun ReelsScreen(
    viewModel: ZentroViewModel,
    onStartAgoraCall: (String) -> Unit
) {
    val reels by viewModel.reels.collectAsState()
    val currentIndex by viewModel.currentReelIndex.collectAsState()
    val settings by viewModel.settingsState.collectAsState()

    if (reels.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().background(ZentroBackground).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.PlayCircleOutline, contentDescription = null, tint = ZentroCyan, modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(16.dp))
            Text("No reels yet", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Create the first video and share it with the community.", color = ZentroTextSecondary, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Button(onClick = { viewModel.navigateTo("camera_video") }, colors = ButtonDefaults.buttonColors(containerColor = ZentroCyan)) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black)
                Spacer(Modifier.width(8.dp))
                Text("Create a reel", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val activeReel = reels.getOrNull(currentIndex) ?: reels.first()

    // Disc rotation animation
    val infiniteTransition = rememberInfiniteTransition(label = "disc_spin")
    val discRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Gesture vertical drag handler
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF240A3E),
                        Color(0xFF140726),
                        Color(0xFF05020D)
                    )
                )
            )
            .pointerInput(currentIndex) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        dragAccumulator += dragAmount
                    },
                    onDragEnd = {
                        if (dragAccumulator < -80f) {
                            // Drag up -> Next reel
                            viewModel.nextReel()
                        } else if (dragAccumulator > 80f) {
                            // Drag down -> Previous reel
                            viewModel.previousReel()
                        }
                        dragAccumulator = 0f
                    }
                )
            }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        // 4K Video Player Card Container with Smooth Rounded Glassmorphic Edges & Shiny Neon Rims
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFFFF007F),
                            Color(0xFF00E5FF),
                            Color(0xFF7C4DFF),
                            Color(0xFFFF2A85)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
        ) {
            // Reel Media View (Animated change with 60FPS fluid feel)
            AnimatedContent(
                targetState = activeReel,
                transitionSpec = {
                    slideInVertically { height -> height } + fadeIn() togetherWith
                            slideOutVertically { height -> -height } + fadeOut()
                },
                label = "reel_transition",
                modifier = Modifier.fillMaxSize()
            ) { reel ->
                Box(modifier = Modifier.fillMaxSize()) {
                    val mediaRes = when (reel.mediaDrawable) {
                        "zentro_vip_hero" -> com.example.R.drawable.zentro_vip_hero
                        "zentro_chat_bg" -> com.example.R.drawable.zentro_chat_bg
                        else -> com.example.R.drawable.zentro_vip_hero
                    }

                    androidx.compose.runtime.LaunchedEffect(reel.id) {
                        if (reel.id.startsWith("cl_")) com.example.data.remote.CloudRepository.viewReel(reel.id)
                    }
                    val videoUrl = reel.videoUrl.ifBlank {
                        reel.mediaDrawable.takeIf { it.startsWith("http") }.orEmpty()
                    }
                    if (videoUrl.isNotBlank()) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val player = remember(reel.id, videoUrl) {
                            ExoPlayer.Builder(context).build().apply {
                                setMediaItem(MediaItem.fromUri(videoUrl))
                                repeatMode = Player.REPEAT_MODE_ONE
                                playWhenReady = reel.id == activeReel.id
                                prepare()
                            }
                        }
                        DisposableEffect(player) { onDispose { player.release() } }
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    this.player = player
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            update = { view -> view.player = player }
                        )
                    } else {
                        Image(
                            painter = painterResource(id = mediaRes),
                            contentDescription = "4K Reel Frame",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    // Deep Purple & Neon Magenta cinematic gradient overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x7018092E),
                                        Color.Transparent,
                                        Color(0xCC0C0318)
                                    )
                                )
                            )
                    )
                }
            }
        }

        // Top Overlay: Voice Control Indicator & 4K 60FPS Badge
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ZentroCyan.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ZentroGreen)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "4K UHD • 60FPS LIVE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ZentroCyan
                        )
                    }
                }

                // High-Fidelity Video Telemetry HUD Strip
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xB50D061C),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF007F).copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HDR10+ • 52Mbps • 24-bit/96kHz",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF80AB)
                        )
                    }
                }

                // Voice Prompt Guide Badge
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (settings.voiceReelsScrollEnabled) ZentroPurple.copy(alpha = 0.7f) else Color(0xFF381010),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (settings.voiceReelsScrollEnabled) ZentroCyan.copy(alpha = 0.5f) else Color(0xFFFF5252))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (settings.voiceReelsScrollEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = null,
                            tint = if (settings.voiceReelsScrollEnabled) ZentroCyan else Color(0xFFFF5252),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (settings.voiceReelsScrollEnabled) "Voice: 'reel upar karo' / 'scroll up'" else "Voice Scroll OFF (enable it in Settings)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Manual reel navigation controls.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        viewModel.previousReel()
                    },
                    modifier = Modifier.testTag("reel_previous_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("↓ Previous reel", fontSize = 11.sp, color = ZentroCyan)
                }

                Spacer(modifier = Modifier.width(4.dp))

                TextButton(
                    onClick = {
                        viewModel.nextReel()
                    },
                    modifier = Modifier.testTag("reel_next_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("↑ Next reel", fontSize = 11.sp, color = ZentroGold)
                }
            }
        }

        // Right Action Bar (Likes, Comments, Share, Call, Audio Disc)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 90.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Like Button
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = { viewModel.toggleLikeCurrentReel() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                        .testTag("reel_like_button")
                ) {
                    Icon(
                        imageVector = if (activeReel.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (activeReel.isLiked) Color(0xFFFF2A85) else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = com.example.data.model.User.formatFollowers(activeReel.likesCount),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (activeReel.viewsCount > 0) {
                    Text(
                        text = "👁 ${com.example.data.model.User.formatFollowers(activeReel.viewsCount)}",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            // Comments Button
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = { viewModel.showToast("Comments: ${activeReel.commentsCount} active discussions") },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                        .testTag("reel_comments_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "${activeReel.commentsCount / 1000}K",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            // Direct 4K Call Creator
            IconButton(
                onClick = { onStartAgoraCall(activeReel.authorName) },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(ZentroCyan.copy(alpha = 0.25f))
                    .border(1.dp, ZentroCyan, CircleShape)
                    .testTag("reel_call_author_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = "Call Creator",
                    tint = ZentroCyan,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Share Button
            IconButton(
                onClick = { viewModel.showToast("Shared 4K HDR Reel to Direct Message") },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.4f))
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Spinning Vinyl Audio Disc
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .rotate(discRotation)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(2.dp, ZentroCardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = com.example.R.drawable.ic_zentro_logo),
                    contentDescription = "Spinning Disc",
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
        }

        // Bottom Left Author Info & Audio
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 90.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { /* View profile */ }
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ZentroSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                        contentDescription = "Author Avatar",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = activeReel.authorName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                if (activeReel.isAuthorVerified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    VipVerifiedBadge()
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = ZentroCyan.copy(alpha = 0.25f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ZentroCyan)
                ) {
                    Text(
                        text = "Follow",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZentroCyan,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = activeReel.caption,
                fontSize = 13.sp,
                color = Color.White,
                lineHeight = 18.sp,
                maxLines = 2
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = ZentroCyan,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = activeReel.audioTitle,
                    fontSize = 11.sp,
                    color = ZentroTextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
