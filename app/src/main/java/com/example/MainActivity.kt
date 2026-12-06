package com.example

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.call.WebRtcCallScreen
import com.example.ui.screens.camera.CameraStudioScreen
import com.example.ui.screens.chat.ChatConversationScreen
import com.example.ui.screens.chat.ChatListScreen
import com.example.ui.screens.explore.ExploreSearchScreen
import com.example.ui.screens.faceswap.FaceSwapStudioScreen
import com.example.ui.screens.feed.FeedScreen
import com.example.ui.screens.live.LiveStudioScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.settings.InstagramSettingsScreen
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: ZentroViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        viewModel.adManager.attachActivity(this)
        viewModel.adManager.onAppSessionStarted()
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            viewModel.adManager.onAppSessionEnded()
        }
        viewModel.adManager.attachActivity(null)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        intent?.data?.let { viewModel.handleAuthRedirect(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.adManager.initialize(this)
        handleOAuthIntent(intent)

        setContent {
            val settings by viewModel.settingsState.collectAsState()
            ZentroTheme(themeName = settings.appTheme) {
                // Cloud gates (force update / maintenance / ban) replace the whole app and cannot be dismissed.
                val cloudGate by viewModel.cloud.gate.collectAsState()
                if (cloudGate != com.example.ui.viewmodel.AppGate.OPEN) {
                    com.example.ui.screens.system.SystemGateHost(cloudGate, viewModel.cloud)
                    return@ZentroTheme
                }
                com.example.ui.screens.system.BroadcastDialogHost(viewModel.cloud)

                val currentScreen by viewModel.currentScreen.collectAsState()
                val callState by viewModel.callManager.callState.collectAsState()
                val snackbarMessage by viewModel.snackbarMessage.collectAsState()
                val activeSession by viewModel.activeChatSession.collectAsState()

                val snackbarHostState = remember { SnackbarHostState() }

                // Request Camera, Audio & Media Images Permissions (User requirement: Camera, Record Audio, Media Images)
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { permissions ->
                    val camGranted = permissions[Manifest.permission.CAMERA] ?: false
                    val micGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false
                    viewModel.updateSettings {
                        it.copy(
                            cameraPermissionGranted = camGranted,
                            micPermissionGranted = micGranted
                        )
                    }
                    if (micGranted) {
                        viewModel.speechManager.startListening()
                    }
                }

                LaunchedEffect(Unit) {
                    val permissionsList = mutableListOf(
                        Manifest.permission.CAMERA,
                        Manifest.permission.RECORD_AUDIO
                    )
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        permissionsList.add(Manifest.permission.READ_MEDIA_IMAGES)
                    } else {
                        permissionsList.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                    permissionLauncher.launch(permissionsList.toTypedArray())
                }

                // Show Snackbar toasts
                LaunchedEffect(snackbarMessage) {
                    snackbarMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearToast()
                    }
                }

                // BackHandler
                BackHandler(enabled = currentScreen != "feed") {
                    when (currentScreen) {
                        "search" -> viewModel.navigateTo("feed")
                        "chat_detail" -> viewModel.navigateTo("chats")
                        "settings" -> viewModel.navigateTo("profile")
                        "admin_panel" -> viewModel.navigateTo("profile")
                        "auth" -> viewModel.navigateTo("profile")
                        "faceswap" -> viewModel.navigateTo("feed")
                        "camera" -> viewModel.navigateTo("feed")
                        "camera_video" -> viewModel.navigateTo("feed")
                        "camera_story" -> viewModel.navigateTo("feed")
                        "live" -> viewModel.navigateTo("feed")
                        "call" -> {
                            viewModel.callManager.endCall()
                            viewModel.navigateTo("feed")
                        }
                        else -> viewModel.navigateTo("feed")
                    }
                }

                val isRtlLanguage = settings.appLanguage.startsWith("Urdu", ignoreCase = true) ||
                    settings.appLanguage.startsWith("Arabic", ignoreCase = true)
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtlLanguage) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        // Hide bottom bar in auth, camera, in-call, chat detail, faceswap
                        if (currentScreen in listOf("feed", "search", "reels", "chats", "profile")) {
                            ZentroBottomNavBar(
                                currentScreen = currentScreen,
                                onTabSelect = { tab -> viewModel.navigateTo(tab) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = if (currentScreen in listOf("feed", "search", "reels", "chats", "profile")) innerPadding.calculateBottomPadding() else 0.dp)
                    ) {
                        // Screen Routing
                        when (currentScreen) {
                            "feed" -> FeedScreen(
                                viewModel = viewModel,
                                onCreateVideo = { viewModel.navigateTo("camera_video") },
                                onAddStory = { viewModel.navigateTo("camera_story") }
                            )
                            "search" -> ExploreSearchScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") }
                            )
                            "live" -> LiveStudioScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") }
                            )
                            "reels" -> com.example.ui.screens.reels.ReelsScreen(
                                viewModel = viewModel,
                                onStartAgoraCall = { peerName ->
                                    viewModel.verifyMutualFollowForCall(peerName, isVideo = false) { target ->
                                        viewModel.callManager.startCall(peerName = peerName, peerId = target.id)
                                        viewModel.navigateTo("call")
                                    }
                                }
                            )
                            "camera" -> CameraStudioScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") }
                            )
                            "camera_video" -> CameraStudioScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") },
                                initialMode = com.example.ui.screens.camera.CameraCaptureMode.VIDEO
                            )
                            "camera_story" -> CameraStudioScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") }
                            )
                            "chats" -> ChatListScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") },
                                onStartCall = { peerName, isVideo ->
                                    viewModel.verifyMutualFollowForCall(peerName, isVideo) { target ->
                                        viewModel.callManager.startCall(
                                            peerName = peerName,
                                            peerId = target.id,
                                            isVideo = isVideo
                                        )
                                        viewModel.navigateTo("call")
                                    }
                                }
                            )
                            "chat_detail" -> {
                                activeSession?.let { session ->
                                    ChatConversationScreen(
                                        viewModel = viewModel,
                                        session = session,
                                        onBack = { viewModel.navigateTo("chats") },
                                        onStartCall = { peerName, isVideo ->
                                            viewModel.verifyMutualFollowForCall(
                                                peerName = peerName,
                                                isVideo = isVideo,
                                                peerHandle = session.participantHandle
                                            ) { target ->
                                                viewModel.callManager.startCall(
                                                    peerName = peerName,
                                                    peerId = target.id,
                                                    isVideo = isVideo,
                                                )
                                                viewModel.navigateTo("call")
                                            }
                                        }
                                    )
                                } ?: run {
                                    ChatListScreen(
                                        viewModel = viewModel,
                                        onBack = { viewModel.navigateTo("feed") },
                                        onStartCall = { peerName, isVideo ->
                                            viewModel.verifyMutualFollowForCall(peerName, isVideo) { target ->
                                                viewModel.callManager.startCall(
                                                    peerName = peerName,
                                                    peerId = target.id,
                                                    isVideo = isVideo
                                                )
                                                viewModel.navigateTo("call")
                                            }
                                        }
                                    )
                                }
                            }
                            "profile" -> ProfileScreen(
                                viewModel = viewModel,
                                onNavigateToSettings = { viewModel.navigateTo("settings") },
                                onStartAgoraCall = {
                                    viewModel.verifyMutualFollowForCall("MD Naushad Alam", isVideo = false) { target ->
                                        viewModel.callManager.startCall(
                                            peerName = target.fullName,
                                            peerId = target.id,
                                            isVideo = false
                                        )
                                        viewModel.navigateTo("call")
                                    }
                                },
                                onOpenStoryCamera = { viewModel.navigateTo("camera") }
                            )
                            "settings" -> InstagramSettingsScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("profile") },
                                onNavigateToAuth = {
                                    viewModel.logout()
                                    viewModel.navigateTo("auth")
                                }
                            )
                            "admin_panel" -> com.example.ui.screens.admin.AdminControlPanelScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("profile") }
                            )
                            "auth" -> AuthScreen(
                                viewModel = viewModel
                            )
                            "call" -> WebRtcCallScreen(
                                viewModel = viewModel,
                                onEndCall = { viewModel.navigateTo("feed") }
                            )
                            "faceswap" -> FaceSwapStudioScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") }
                            )
                        }

                        // Floating call HUD if a call is active in background
                        if (callState.isInCall && currentScreen != "call") {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 10.dp, end = 12.dp)
                                    .clickable { viewModel.navigateTo("call") },
                                shape = RoundedCornerShape(20.dp),
                                color = ZentroGreen.copy(alpha = 0.9f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Videocam, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("${callState.engine.name} Call Active", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.adManager.attachActivity(null)
        viewModel.speechManager.stopListening()
    }
}

@Composable
fun ZentroBottomNavBar(
    currentScreen: String,
    onTabSelect: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = androidx.compose.foundation.BorderStroke(
            1.2.dp,
            Brush.horizontalGradient(
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.70f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.50f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                )
            )
        ),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Home / Feed
            NavBarCyberItem(
                label = "Home",
                isSelected = currentScreen == "feed",
                tag = "nav_home",
                activeColor = MaterialTheme.colorScheme.primary,
                glowColor = MaterialTheme.colorScheme.secondary,
                onClick = { onTabSelect("feed") }
            ) { tint, glow ->
                CyberHomeIcon(isSelected = currentScreen == "feed", tint = tint, glowColor = glow)
            }

            // 2. Search / Explore
            NavBarCyberItem(
                label = "Search",
                isSelected = currentScreen == "search",
                tag = "nav_search",
                activeColor = MaterialTheme.colorScheme.primary,
                glowColor = MaterialTheme.colorScheme.secondary,
                onClick = { onTabSelect("search") }
            ) { tint, glow ->
                CyberSearchIcon(isSelected = currentScreen == "search", tint = tint, glowColor = glow)
            }

            // 3. Video / Reels
            NavBarCyberItem(
                label = "Reels",
                isSelected = currentScreen == "reels",
                tag = "nav_reels",
                activeColor = MaterialTheme.colorScheme.primary,
                glowColor = MaterialTheme.colorScheme.secondary,
                onClick = { onTabSelect("reels") }
            ) { tint, glow ->
                CyberVideoIcon(isSelected = currentScreen == "reels", tint = tint, glowColor = glow)
            }

            // 4. Chats
            NavBarCyberItem(
                label = "Chats",
                isSelected = currentScreen == "chats",
                tag = "nav_chats",
                activeColor = MaterialTheme.colorScheme.primary,
                glowColor = MaterialTheme.colorScheme.secondary,
                onClick = { onTabSelect("chats") }
            ) { tint, glow ->
                CyberChatIcon(isSelected = currentScreen == "chats", tint = tint, glowColor = glow)
            }

            // 5. Profile
            NavBarCyberItem(
                label = "Profile",
                isSelected = currentScreen == "profile",
                tag = "nav_profile",
                activeColor = MaterialTheme.colorScheme.primary,
                glowColor = MaterialTheme.colorScheme.secondary,
                onClick = { onTabSelect("profile") }
            ) { tint, glow ->
                CyberProfileIcon(isSelected = currentScreen == "profile", tint = tint, glowColor = glow)
            }
        }
    }
}

@Composable
private fun NavBarCyberItem(
    label: String,
    isSelected: Boolean,
    tag: String,
    activeColor: Color,
    glowColor: Color,
    badgeCount: Int? = null,
    onClick: () -> Unit,
    iconContent: @Composable (tint: Color, glowColor: Color) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clickRipple = remember { Animatable(1f) }
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.18f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "nav_scale"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (isSelected) 22.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "indicator_width"
    )
    val animatedTextColor by animateColorAsState(
        targetValue = if (isSelected) activeColor else Color(0xFF7A869E),
        animationSpec = tween(200),
        label = "nav_text_color"
    )

    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 54.dp, minHeight = 48.dp)
            .clickable {
                scope.launch {
                    clickRipple.snapTo(0f)
                    clickRipple.animateTo(1f, animationSpec = tween(560, easing = FastOutSlowInEasing))
                }
                onClick()
            }
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.TopEnd,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val progress = clickRipple.value
                    if (progress < 1f) {
                        drawCircle(
                            color = activeColor.copy(alpha = (1f - progress) * 0.26f),
                            radius = size.minDimension * (0.12f + progress * 0.45f)
                        )
                        drawCircle(
                            color = glowColor.copy(alpha = (1f - progress) * 0.14f),
                            radius = size.minDimension * (0.20f + progress * 0.48f),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) activeColor.copy(alpha = 0.12f) else Color.Transparent
                        )
                        .border(
                            width = if (isSelected) 1.2.dp else 0.dp,
                            brush = Brush.radialGradient(
                                listOf(activeColor.copy(alpha = 0.8f), activeColor.copy(alpha = 0.1f))
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    iconContent(
                        if (isSelected) activeColor else Color(0xFF8895AD),
                        glowColor
                    )
                }
            }

            badgeCount?.let { count ->
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF00E5FF),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.Black),
                    modifier = Modifier.offset(x = 6.dp, y = (-4).dp)
                ) {
                    Text(
                        text = count.toString(),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
            color = animatedTextColor
        )

        Spacer(modifier = Modifier.height(2.dp))
        // Smooth micro-animated glowing indicator bar
        Box(
            modifier = Modifier
                .width(indicatorWidth)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(activeColor.copy(alpha = 0.3f), activeColor, activeColor.copy(alpha = 0.3f))
                    )
                )
        )
    }
}

@Composable
fun CyberHomeIcon(isSelected: Boolean, tint: Color, glowColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = if (isSelected) 2.2f.dp.toPx() else 1.8f.dp.toPx()

        if (isSelected) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(w / 2f, h / 2f),
                    radius = w * 0.85f
                )
            )
        }

        val roofPath = Path().apply {
            moveTo(w * 0.12f, h * 0.46f)
            lineTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.88f, h * 0.46f)
        }
        drawPath(path = roofPath, color = tint, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val basePath = Path().apply {
            moveTo(w * 0.22f, h * 0.42f)
            lineTo(w * 0.22f, h * 0.86f)
            lineTo(w * 0.40f, h * 0.86f)
            lineTo(w * 0.40f, h * 0.60f)
            lineTo(w * 0.60f, h * 0.60f)
            lineTo(w * 0.60f, h * 0.86f)
            lineTo(w * 0.78f, h * 0.86f)
            lineTo(w * 0.78f, h * 0.42f)
        }
        drawPath(path = basePath, color = tint, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))

        if (isSelected) {
            val diamondPath = Path().apply {
                moveTo(w * 0.50f, h * 0.42f)
                lineTo(w * 0.56f, h * 0.49f)
                lineTo(w * 0.50f, h * 0.56f)
                lineTo(w * 0.44f, h * 0.49f)
                close()
            }
            drawPath(path = diamondPath, color = glowColor, style = Fill)
        }
    }
}

@Composable
fun CyberVideoIcon(isSelected: Boolean, tint: Color, glowColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = if (isSelected) 2.2f.dp.toPx() else 1.8f.dp.toPx()

        if (isSelected) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(w / 2f, h / 2f),
                    radius = w * 0.85f
                )
            )
        }

        val bodyPath = Path().apply {
            moveTo(w * 0.12f, h * 0.24f)
            lineTo(w * 0.70f, h * 0.24f)
            lineTo(w * 0.70f, h * 0.76f)
            lineTo(w * 0.12f, h * 0.76f)
            close()
        }
        drawPath(path = bodyPath, color = tint, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val lensPath = Path().apply {
            moveTo(w * 0.70f, h * 0.38f)
            lineTo(w * 0.90f, h * 0.26f)
            lineTo(w * 0.90f, h * 0.74f)
            lineTo(w * 0.70f, h * 0.62f)
            close()
        }
        drawPath(path = lensPath, color = tint, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val playPath = Path().apply {
            moveTo(w * 0.34f, h * 0.38f)
            lineTo(w * 0.52f, h * 0.50f)
            lineTo(w * 0.34f, h * 0.62f)
            close()
        }
        drawPath(path = playPath, color = if (isSelected) glowColor else tint, style = if (isSelected) Fill else Stroke(width = 1.5f.dp.toPx()))
    }
}

@Composable
fun CyberCreateOrb(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "create_orb_pulse")
    val pulseRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_rotation"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable { onClick() }
            .testTag("nav_create_center")
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFFF2A85),
                            Color(0xFF7C4DFF),
                            Color(0xFF00E5FF),
                            Color(0xFFFF9E0B),
                            Color(0xFFFF2A85)
                        )
                    )
                )
                .graphicsLayer {
                    rotationZ = pulseRotation
                }
                .padding(2.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF1B1130),
                                Color(0xFF090614)
                            )
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "+ Create",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "+ Create",
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            letterSpacing = 0.4.sp
        )
    }
}

@Composable
fun CyberSearchIcon(isSelected: Boolean, tint: Color, glowColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = if (isSelected) 2.2f.dp.toPx() else 1.8f.dp.toPx()

        if (isSelected) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(w * 0.42f, h * 0.42f),
                    radius = w * 0.85f
                )
            )
        }

        // Search magnifying lens
        drawCircle(
            color = tint,
            radius = w * 0.28f,
            center = Offset(w * 0.42f, h * 0.42f),
            style = Stroke(width = strokeW)
        )

        // Search handle
        val handlePath = Path().apply {
            moveTo(w * 0.62f, h * 0.62f)
            lineTo(w * 0.86f, h * 0.86f)
        }
        drawPath(path = handlePath, color = tint, style = Stroke(width = strokeW + 0.6f.dp.toPx(), cap = StrokeCap.Round))

        if (isSelected) {
            drawCircle(
                color = glowColor,
                radius = 2.dp.toPx(),
                center = Offset(w * 0.42f, h * 0.42f)
            )
        }
    }
}

@Composable
fun CyberChatIcon(isSelected: Boolean, tint: Color, glowColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = if (isSelected) 2.2f.dp.toPx() else 1.8f.dp.toPx()

        if (isSelected) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(w / 2f, h / 2f),
                    radius = w * 0.85f
                )
            )
        }

        val bubblePath = Path().apply {
            moveTo(w * 0.15f, h * 0.20f)
            lineTo(w * 0.85f, h * 0.20f)
            lineTo(w * 0.85f, h * 0.68f)
            lineTo(w * 0.52f, h * 0.68f)
            lineTo(w * 0.30f, h * 0.85f)
            lineTo(w * 0.32f, h * 0.68f)
            lineTo(w * 0.15f, h * 0.68f)
            close()
        }
        drawPath(path = bubblePath, color = tint, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val dotRadius = 1.4f.dp.toPx()
        drawCircle(color = if (isSelected) glowColor else tint, radius = dotRadius, center = Offset(w * 0.34f, h * 0.44f))
        drawCircle(color = if (isSelected) glowColor else tint, radius = dotRadius, center = Offset(w * 0.50f, h * 0.44f))
        drawCircle(color = if (isSelected) glowColor else tint, radius = dotRadius, center = Offset(w * 0.66f, h * 0.44f))
    }
}

@Composable
fun CyberProfileIcon(isSelected: Boolean, tint: Color, glowColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = if (isSelected) 2.2f.dp.toPx() else 1.8f.dp.toPx()

        if (isSelected) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(w / 2f, h / 2f),
                    radius = w * 0.85f
                )
            )
        }

        val headRadius = w * 0.20f
        drawCircle(
            color = tint,
            radius = headRadius,
            center = Offset(w * 0.50f, h * 0.34f),
            style = Stroke(width = strokeW)
        )

        if (isSelected) {
            val crownPath = Path().apply {
                moveTo(w * 0.34f, h * 0.16f)
                lineTo(w * 0.42f, h * 0.10f)
                lineTo(w * 0.50f, h * 0.15f)
                lineTo(w * 0.58f, h * 0.10f)
                lineTo(w * 0.66f, h * 0.16f)
            }
            drawPath(path = crownPath, color = Color(0xFFFFD700), style = Stroke(width = 1.6f.dp.toPx(), cap = StrokeCap.Round))
        }

        val armorPath = Path().apply {
            moveTo(w * 0.18f, h * 0.84f)
            cubicTo(
                w * 0.22f, h * 0.60f,
                w * 0.78f, h * 0.60f,
                w * 0.82f, h * 0.84f
            )
        }
        drawPath(path = armorPath, color = tint, style = Stroke(width = strokeW, cap = StrokeCap.Round))
    }
}
