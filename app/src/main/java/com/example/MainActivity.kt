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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.SupabaseClient
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.call.Agora4KCallScreen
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
import java.net.URLDecoder

class MainActivity : ComponentActivity() {

    private val viewModel: ZentroViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.adMobManager.initialize(this)
        handleOAuthIntent(intent)

        setContent {
            ZentroTheme {
                val cloudGate by viewModel.cloud.gate.collectAsState()
                if (cloudGate != com.example.ui.viewmodel.AppGate.OPEN) {
                    com.example.ui.screens.system.SystemGateHost(cloudGate, viewModel.cloud)
                    return@ZentroTheme
                }
                com.example.ui.screens.system.BroadcastDialogHost(viewModel.cloud)

                val currentScreen by viewModel.currentScreen.collectAsState()
                val agoraState by viewModel.agoraManager.callState.collectAsState()
                val snackbarMessage by viewModel.snackbarMessage.collectAsState()
                val activeSession by viewModel.activeChatSession.collectAsState()

                val snackbarHostState = remember { SnackbarHostState() }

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

                LaunchedEffect(snackbarMessage) {
                    snackbarMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearToast()
                    }
                }

                BackHandler(enabled = currentScreen != "feed") {
                    when (currentScreen) {
                        "search" -> viewModel.navigateTo("feed")
                        "chat_detail" -> viewModel.navigateTo("chats")
                        "settings" -> viewModel.navigateTo("profile")
                        "admin_panel" -> viewModel.navigateTo("profile")
                        "auth" -> viewModel.navigateTo("profile")
                        "faceswap" -> viewModel.navigateTo("feed")
                        "camera" -> viewModel.navigateTo("feed")
                        "live" -> viewModel.navigateTo("feed")
                        "call" -> {
                            viewModel.agoraManager.endCall()
                            viewModel.navigateTo("feed")
                        }
                        else -> viewModel.navigateTo("feed")
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = ZentroBackground,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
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
                        when (currentScreen) {
                            "feed" -> FeedScreen(
                                viewModel = viewModel,
                                onOpenStoryCamera = { viewModel.navigateTo("camera") },
                                onOpenLive = { viewModel.navigateTo("live") },
                                onOpenChats = { viewModel.navigateTo("chats") },
                                onOpenSettings = { viewModel.navigateTo("settings") },
                                onOpenFaceSwap = { viewModel.navigateTo("faceswap") },
                                onStartAgoraCall = { peerName ->
                                    viewModel.agoraManager.startCall(peerName = peerName)
                                    viewModel.navigateTo("call")
                                }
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
                                    viewModel.agoraManager.startCall(peerName = peerName)
                                    viewModel.navigateTo("call")
                                }
                            )
                            "camera" -> CameraStudioScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") }
                            )
                            "chats" -> ChatListScreen(
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo("feed") }
                            )
                            "chat_detail" -> {
                                activeSession?.let { session ->
                                    ChatConversationScreen(
                                        viewModel = viewModel,
                                        session = session,
                                        onBack = { viewModel.navigateTo("chats") },
                                        onStartCall = { peerName, isVideo ->
                                            viewModel.agoraManager.startCall(
                                                peerName = peerName,
                                                isVideo = isVideo,
                                                peerHandle = session.participantHandle
                                            )
                                            viewModel.navigateTo("call")
                                        }
