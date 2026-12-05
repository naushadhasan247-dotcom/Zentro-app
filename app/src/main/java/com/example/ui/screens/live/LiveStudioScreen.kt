package com.example.ui.screens.live

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class LiveComment(
    val id: String,
    val author: String,
    val message: String,
    val isVip: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveStudioScreen(
    viewModel: ZentroViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var isFrontCamera by remember { mutableStateOf(true) }
    var isMicMuted by remember { mutableStateOf(false) }
    var viewerCount by remember { mutableIntStateOf(14820) }
    var liveSeconds by remember { mutableIntStateOf(0) }
    var inputComment by remember { mutableStateOf("") }
    var heartCount by remember { mutableIntStateOf(340) }

    // Floating heart reaction trigger
    var showFloatingHeart by remember { mutableStateOf(false) }

    val commentsList = remember {
        mutableStateListOf(
            LiveComment("1", "MD Naushad Alam", "Welcome to Nestroflox 4K Official Live! 🚀", isVip = true),
            LiveComment("2", "Priya Sharma", "Video resolution looks crystal clear 4K 60FPS! ✨"),
            LiveComment("3", "Vikram Patel", "Bhai background audio ultra smooth chal raha hai! 🔥"),
            LiveComment("4", "Kashish Khan", "Love from Delhi ❤️ 100M VIP milestone achieved!"),
            LiveComment("5", "Rahul Verma", "Camera filters are looking insane! 🎥")
        )
    }

    val listState = rememberLazyListState()

    // Live Duration ticker and simulated incoming comments
    LaunchedEffect(Unit) {
        val extraComments = listOf(
            LiveComment("6", "Aman Shaikh", "Sir camera quality 10-bit HDR lag rahi hai!"),
            LiveComment("7", "Rohan Mehta", "4K studio live broadcast is top tier 🚀"),
            LiveComment("8", "Anjali Roy", "Big fan MD Naushad Alam! 👑"),
            LiveComment("9", "Sunil Rajput", "Super stable video, zero shake! 💯")
        )
        var commentIndex = 0

        while (true) {
            delay(1000)
            liveSeconds++
            viewerCount += (-12..25).random()

            if (liveSeconds % 4 == 0 && commentIndex < extraComments.size) {
                commentsList.add(extraComments[commentIndex])
                commentIndex++
                listState.animateScrollToItem(commentsList.size - 1)
            }
        }
    }

    // Camera setup & Permission Request
    var hasCameraPermission by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (isGranted) {
            viewModel.showToast("✅ Camera Access Granted for Live Broadcast")
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var cameraError by remember { mutableStateOf(false) }

    LaunchedEffect(isFrontCamera, hasCameraPermission, lifecycleOwner) {
        if (!hasCameraPermission) {
            cameraError = false
            return@LaunchedEffect
        }
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val cameraSelector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview
                )
                cameraError = false
            } catch (e: Exception) {
                cameraError = true
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {}
        }
    }

    // Live Pulsing Dot Animation
    val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Live Camera Preview Feed
        if (hasCameraPermission && !cameraError) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = com.example.R.drawable.zentro_chat_bg),
                    contentDescription = "4K Live Feed Simulation",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                if (!hasCameraPermission) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.85f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF0055)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = Color(0xFFFF0055),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Camera Permission Required",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "कैमरा लाइव चालू करने के लिए अनुमति (Permission) दें",
                                fontSize = 12.sp,
                                color = Color(0xFF8A94A6),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0055)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("कैमरा चालू करें (Enable Camera)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Gradient overlay for contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.55f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.8f)
                        )
                    )
                )
        )

        // TOP BAR HUD: LIVE Badge, Viewer Count, Host Profile, End Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Host Avatar
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color(0xFFFF2A85), CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                        contentDescription = "Host",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "MD Naushad Alam",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        VipVerifiedBadge()
                    }
                    val minutes = liveSeconds / 60
                    val secs = liveSeconds % 60
                    Text(
                        text = "LIVE %02d:%02d • 4K HDR".format(minutes, secs),
                        fontSize = 10.sp,
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Medium
                    )
                }

                // 🔴 LIVE BADGE
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFF2A85).copy(alpha = pulseAlpha)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LIVE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                }

                // Viewer Count Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF382D55))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Viewers",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "%,d".format(viewerCount),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // End Live Button
            IconButton(
                onClick = {
                    viewModel.showToast("🔴 Live Broadcast Ended. Total Viewers: %,d".format(viewerCount))
                    onBack()
                },
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Red.copy(alpha = 0.8f))
                    .testTag("end_live_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "End Live",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // FLOATING HEART ANIMATION
        if (showFloatingHeart) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 90.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color(0xFFFF2A85),
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // BOTTOM HUD: Live Comments Stream & Interactive Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Live Comments Stream (Scrollable)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(commentsList) { comment ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E2248))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${comment.author}: ",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (comment.isVip) Color(0xFFFFD54F) else Color(0xFF00E5FF)
                            )
                            Text(
                                text = comment.message,
                                fontSize = 11.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Input Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Comment Field
                TextField(
                    value = inputComment,
                    onValueChange = { inputComment = it },
                    placeholder = { Text("Say something live...", fontSize = 12.sp, color = Color(0xFF8A93B2)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_comment_input"),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Black.copy(alpha = 0.7f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.7f),
                        focusedIndicatorColor = Color(0xFF00E5FF),
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(22.dp),
                    singleLine = true
                )

                // Send Comment Button
                if (inputComment.isNotBlank()) {
                    IconButton(
                        onClick = {
                            commentsList.add(LiveComment(id = "user_${System.currentTimeMillis()}", author = "You", message = inputComment))
                            inputComment = ""
                            coroutineScope.launch {
                                listState.animateScrollToItem(commentsList.size - 1)
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF))
                    ) {
                        Icon(imageVector = Icons.Default.Send, contentDescription = "Send", tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                }

                // Heart Button
                IconButton(
                    onClick = {
                        heartCount++
                        showFloatingHeart = true
                        coroutineScope.launch {
                            delay(600)
                            showFloatingHeart = false
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF2A85).copy(alpha = 0.85f))
                        .testTag("live_heart_button")
                ) {
                    Icon(imageVector = Icons.Default.Favorite, contentDescription = "Heart", tint = Color.White, modifier = Modifier.size(20.dp))
                }

                // Flip Camera Button
                IconButton(
                    onClick = { isFrontCamera = !isFrontCamera },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.7f))
                        .border(1.dp, Color(0xFF382D55), CircleShape)
                        .testTag("live_flip_camera")
                ) {
                    Icon(imageVector = Icons.Default.FlipCameraAndroid, contentDescription = "Flip", tint = Color.White, modifier = Modifier.size(20.dp))
                }

                // Mic Mute Button
                IconButton(
                    onClick = {
                        isMicMuted = !isMicMuted
                        viewModel.showToast(if (isMicMuted) "🔇 Mic Muted" else "🎙️ Mic Active")
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isMicMuted) Color.Red else Color.Black.copy(alpha = 0.7f))
                        .border(1.dp, Color(0xFF382D55), CircleShape)
                        .testTag("live_mic_toggle")
                ) {
                    Icon(
                        imageVector = if (isMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Mic",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
