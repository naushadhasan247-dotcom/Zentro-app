package com.example.ui.screens.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.Manifest
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.model.RemoteChatMessage
import com.example.data.model.ChatSession
import com.example.data.remote.ChatRealtimeRepository
import com.example.data.remote.SupabaseClient
import com.example.data.model.LockType
import com.example.ui.components.BiometricFaceScanView
import com.example.ui.components.BiometricFingerprintScanView
import com.example.ui.components.InteractivePatternView
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatConversationScreen(
    viewModel: ZentroViewModel,
    session: ChatSession,
    onBack: () -> Unit,
    onStartCall: (String, Boolean) -> Unit
) {
    val isChatUnlocked by viewModel.isChatUnlocked.collectAsState()
    val isCamouflageActive by viewModel.isCamouflageActive.collectAsState()
    val isGeminiTyping by viewModel.isGeminiTyping.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var conversationId by remember(session.id) { mutableStateOf<String?>(null) }
    var remoteMessages by remember(session.id) { mutableStateOf<List<RemoteChatMessage>>(emptyList()) }
    var chatError by remember(session.id) { mutableStateOf<String?>(null) }
    var isChatLoading by remember(session.id) { mutableStateOf(true) }
    var isEmojiPickerVisible by remember { mutableStateOf(false) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var voiceRecordingFile by remember { mutableStateOf<File?>(null) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var typedText by remember { mutableStateOf("") }
    val activeConversationId by rememberUpdatedState(conversationId)
    val recorderForDispose by rememberUpdatedState(mediaRecorder)
    val recordingFileForDispose by rememberUpdatedState(voiceRecordingFile)
    val userId = SupabaseClient.currentUserId.orEmpty()
    val messages = remember(remoteMessages, userId, session.participantName) {
        remoteMessages.map { it.toChatMessage(userId, session.participantName) }
    }

    fun reportChatError(message: String) {
        chatError = message
        viewModel.showToast(message)
    }

    fun sendRemoteText() {
        val activeId = activeConversationId
        val body = typedText.trim()
        if (body.isBlank()) return
        if (activeId == null) {
            reportChatError("The live chat is not connected yet.")
            return
        }
        scope.launch {
            ChatRealtimeRepository.sendMessage(activeId, body = body)
                .onSuccess {
                    typedText = ""
                    refreshRemoteMessages(activeId)
                }
                .onFailure { reportChatError(it.message ?: "Message could not be sent.") }
        }
    }

    fun deleteRemoteMessage(messageId: String) {
        val activeId = activeConversationId ?: return
        scope.launch {
            ChatRealtimeRepository.deleteForEveryone(activeId, messageId)
                .onSuccess { refreshRemoteMessages(activeId) }
                .onFailure { reportChatError(it.message ?: "Message could not be deleted for everyone.") }
        }
    }

    suspend fun refreshRemoteMessages(activeConversationId: String) {
        ChatRealtimeRepository.loadMessages(activeConversationId)
            .onSuccess { remoteMessages = it; chatError = null }
            .onFailure { reportChatError(it.message ?: "Could not load messages from Supabase.") }
    }

    DisposableEffect(session.id) {
        onDispose {
            recorderForDispose?.let { recorder ->
                runCatching { recorder.stop() }
                recorder.release()
            }
            recordingFileForDispose?.delete()
        }
    }

    LaunchedEffect(session.id, session.participantHandle, isChatUnlocked, isCamouflageActive, session.isMutualFollow) {
        if (isCamouflageActive || (session.isAntiIntruderLocked && !isChatUnlocked) || !session.isMutualFollow) {
            isChatLoading = false
            return@LaunchedEffect
        }
        isChatLoading = true
        chatError = null
        val resolved = ChatRealtimeRepository.resolveConversation(session.participantHandle)
        if (resolved.isFailure) {
            isChatLoading = false
            reportChatError(resolved.exceptionOrNull()?.message ?: "Unable to connect this chat.")
            return@LaunchedEffect
        }
        val activeConversationId = resolved.getOrThrow()
        conversationId = activeConversationId
        refreshRemoteMessages(activeConversationId)
        isChatLoading = false
        val subscription = ChatRealtimeRepository.subscribe(
            activeConversationId,
            onChange = { scope.launch { refreshRemoteMessages(activeConversationId) } },
            onError = { message -> scope.launch { reportChatError(message) } }
        )
        try {
            awaitCancellation()
        } finally {
            subscription.close()
        }
    }

    var showWallpaperDialog by remember { mutableStateOf(false) }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    // In-Chat Message Search State (User Requirement: chat m bhi search ka option do)
    var isSearchInChatActive by remember { mutableStateOf(false) }
    var chatSearchQuery by remember { mutableStateOf("") }

    val filteredMessages = remember(messages, chatSearchQuery) {
        val q = chatSearchQuery.trim().lowercase()
        if (q.isEmpty()) messages
        else messages.filter { it.content.lowercase().contains(q) }
    }

    // Dialog state for custom wallpaper & brightness
    var customWallpaperUri by remember { mutableStateOf(session.customWallpaperPath) }
    var selectedPreset by remember { mutableStateOf(session.wallpaperKey) }
    var is3dEnabled by remember { mutableStateOf(session.is3dWallpaper) }
    var brightnessLevel by remember { mutableFloatStateOf(session.wallpaperBrightness) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            customWallpaperUri = uri.toString()
            viewModel.showToast("📸 फोटो गैलरी से चुनी गई! अब यह 3D में घूमेगी।")
        }
    }

    // Gallery media is uploaded to the authenticated Supabase Storage bucket before creating a message.
    val chatSendMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val activeId = activeConversationId
            if (activeId == null) {
                reportChatError("The live chat is not connected yet. Wait for it to finish loading.")
            } else {
                scope.launch {
                    runCatching {
                        val mimeType = context.contentResolver.getType(uri)
                            ?: throw IllegalStateException("Could not determine the selected media type.")
                        val messageType = when {
                            mimeType.startsWith("image/") -> "image"
                            mimeType.startsWith("video/") -> "video"
                            else -> throw IllegalArgumentException("Only image and video attachments are supported.")
                        }
                        val bytes = withContext(kotlinx.coroutines.Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                val data = input.readBytes()
                                require(data.size <= 50 * 1024 * 1024) { "Choose media smaller than 50 MB." }
                                data
                            } ?: throw IllegalStateException("Could not read the selected media file.")
                        }
                        val name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
                            ?: "chat-media.${if (messageType == "video") "mp4" else "jpg"}"
                        val upload = ChatRealtimeRepository.uploadMedia(
                            userId = userId,
                            fileName = name,
                            mimeType = mimeType,
                            bytes = bytes
                        ).getOrThrow()
                        ChatRealtimeRepository.sendMessage(activeId, mediaUrl = upload, messageType = messageType)
                            .getOrThrow()
                        refreshRemoteMessages(activeId)
                    }.onFailure { reportChatError(it.message ?: "Media upload failed.") }
                }
            }
        }
    }

    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            reportChatError("Microphone permission is required to record a voice message.")
        } else {
            val output = File(context.cacheDir, "chat_voice_${System.currentTimeMillis()}.m4a")
            runCatching {
                val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(context)
                } else {
                    @Suppress("DEPRECATION")
                    MediaRecorder()
                }
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioEncodingBitRate(96_000)
                recorder.setAudioSamplingRate(44_100)
                recorder.setOutputFile(output.absolutePath)
                recorder.prepare()
                recorder.start()
                mediaRecorder = recorder
                voiceRecordingFile = output
                isRecordingVoice = true
                chatError = null
            }.onFailure {
                output.delete()
                reportChatError(it.message ?: "Could not start microphone recording.")
            }
        }
    }

    fun toggleVoiceRecording() {
        if (!isRecordingVoice) {
            microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        val output = voiceRecordingFile
        val recorder = mediaRecorder
        mediaRecorder = null
        isRecordingVoice = false
        runCatching { recorder?.stop() }
            .onFailure { reportChatError("Voice recording was too short or could not be finalized.") }
        recorder?.release()
        val activeId = activeConversationId
        if (output == null || activeId == null || !output.exists() || output.length() == 0L) {
            output?.delete()
            return
        }
        scope.launch {
            runCatching {
                val data = withContext(kotlinx.coroutines.Dispatchers.IO) { output.readBytes() }
                val mediaUrl = ChatRealtimeRepository.uploadMedia(
                    userId = userId,
                    fileName = output.name,
                    mimeType = "audio/mp4",
                    bytes = data
                ).getOrThrow()
                ChatRealtimeRepository.sendMessage(activeId, mediaUrl = mediaUrl, messageType = "audio").getOrThrow()
                refreshRemoteMessages(activeId)
            }.onFailure { reportChatError(it.message ?: "Voice message upload failed.") }
                .also { output.delete() }
        }
    }

    // 3D Rotating Animation for Chat Wallpaper
    val infiniteTransition = rememberInfiniteTransition(label = "chat_3d_spin")
    val autoSpin3d by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chat_spin"
    )

    // If camouflage is active, show the system calculator
    if (isCamouflageActive) {
        CamouflageCalculatorScreen(
            expectedPin = session.customPin,
            onPinCorrect = { viewModel.unlockChatWithPin(session.customPin) },
            onVoiceUnlockTriggered = { viewModel.unlockChatWithVoice() },
            onEmergencyExit = onBack
        )
        return
    }

    // If chat is locked (Parent Privacy Mode), require PIN, Pattern, Face, Fingerprint or voice
    val chatLockType by viewModel.chatLockType.collectAsState()

    if (!isChatUnlocked && session.isAntiIntruderLocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZentroBackground)
                .statusBarsPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(ZentroPurple.copy(alpha = 0.2f))
                        .border(1.5.dp, Brush.sweepGradient(listOf(ZentroCyan, ZentroPurple, ZentroCyan)), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (chatLockType) {
                            LockType.PIN -> Icons.Default.Lock
                            LockType.PATTERN -> Icons.Default.Pattern
                            LockType.FACE -> Icons.Default.Face
                            LockType.FINGERPRINT -> Icons.Default.Fingerprint
                        },
                        contentDescription = "Chat Locked",
                        tint = ZentroCyan,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = "चैट सुरक्षा लॉक (${session.participantName})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = ZentroTextPrimary
                )

                Text(
                    text = "PIN, पैटर्न, फेस लॉक या फिंगरप्रिंट से सुरक्षित",
                    fontSize = 12.sp,
                    color = ZentroTextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                // Mode Selector Pills (PIN, Pattern, Face, Fingerprint)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    LockType.values().forEach { mode ->
                        val isSelected = mode == chatLockType
                        Surface(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .clickable { viewModel.setChatLockType(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) ZentroPurple.copy(alpha = 0.7f) else Color(0xFF1E1735),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) ZentroCyan else Color(0xFF33274D))
                        ) {
                            Text(
                                text = mode.label.replace(" Lock", "").replace(" Code", ""),
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) ZentroCyan else Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                when (chatLockType) {
                    LockType.PIN -> {
                        // 4-digit PIN Dots
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            repeat(4) { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (enteredPin.length > idx) ZentroCyan else ZentroSurfaceVariant
                                        )
                                        .border(1.dp, ZentroCardBorder, CircleShape)
                                )
                            }
                        }

                        if (pinError) {
                            Text("गलत पिन! डिफ़ॉल्ट: 1234", color = Color(0xFFFF5252), fontSize = 12.sp)
                        }

                        // PIN Keypad
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(0.85f)
                        ) {
                            val digits = listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf("Emergency", "0", "⌫")
                            )
                            digits.forEach { row ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    row.forEach { key ->
                                        Button(
                                            onClick = {
                                                when (key) {
                                                    "⌫" -> if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                                    "Emergency" -> viewModel.triggerEmergencyChatLock()
                                                    else -> {
                                                        if (enteredPin.length < 4) {
                                                            enteredPin += key
                                                            if (enteredPin.length == 4) {
                                                                if (viewModel.unlockChatWithPin(enteredPin)) {
                                                                    pinError = false
                                                                } else {
                                                                    pinError = true
                                                                    enteredPin = ""
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                                .testTag("pin_btn_$key"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = ZentroSurfaceVariant)
                                        ) {
                                            Text(
                                                text = key,
                                                fontSize = if (key.length > 2) 11.sp else 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (key == "Emergency") Color(0xFFFF5252) else ZentroTextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LockType.PATTERN -> {
                        InteractivePatternView(onPatternComplete = {
                            viewModel.unlockChatWithPattern(listOf(0, 1, 2, 4))
                        })
                    }

                    LockType.FACE -> {
                        BiometricFaceScanView(onScanSuccess = {
                            viewModel.unlockChatWithFace()
                        })
                    }

                    LockType.FINGERPRINT -> {
                        BiometricFingerprintScanView(onScanSuccess = {
                            viewModel.unlockChatWithFingerprint()
                        })
                    }
                }

                // Voice simulation unlock trigger button
                TextButton(
                    onClick = { viewModel.unlockChatWithVoice() },
                    modifier = Modifier.testTag("voice_unlock_button")
                ) {
                    Icon(imageVector = Icons.Default.Mic, contentDescription = "Voice Unlock", tint = ZentroCyan)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Unlock with Voice Print ('chat unlock')", color = ZentroCyan, fontSize = 12.sp)
                }
            }
        }
        return
    }

    // UNLOCKED ACTIVE CHAT INTERFACE
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZentroBackground)
    ) {
        // Chat Wallpaper Background (3D Rotating or Static Normal)
        if (session.is3dWallpaper) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(280.dp)
                        .graphicsLayer {
                            rotationY = autoSpin3d
                            cameraDistance = 14f * density
                            shadowElevation = 24.dp.toPx()
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .border(
                            2.5.dp,
                            Brush.linearGradient(
                                listOf(Color(0xFF00E5FF), Color(0xFFFF2A85), Color(0xFFFFD54F))
                            ),
                            RoundedCornerShape(28.dp)
                        )
                ) {
                    if (!session.customWallpaperPath.isNullOrBlank()) {
                        AsyncImage(
                            model = session.customWallpaperPath,
                            contentDescription = "Custom 3D Wallpaper",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alpha = session.wallpaperBrightness
                        )
                    } else {
                        val wallpaperRes = when (session.wallpaperKey) {
                            "custom_3d", "vip" -> com.example.R.drawable.zentro_vip_hero
                            "logo_3d", "logo" -> com.example.R.drawable.ic_zentro_logo
                            else -> com.example.R.drawable.zentro_chat_bg
                        }
                        Image(
                            painter = painterResource(id = wallpaperRes),
                            contentDescription = "3D Rotating Wallpaper",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alpha = session.wallpaperBrightness
                        )
                    }
                }
            }
        } else {
            if (!session.customWallpaperPath.isNullOrBlank()) {
                AsyncImage(
                    model = session.customWallpaperPath,
                    contentDescription = "Static Custom Wallpaper",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = session.wallpaperBrightness
                )
            } else {
                when (session.wallpaperKey) {
                    "neon_studio" -> {
                        Image(
                            painter = painterResource(id = com.example.R.drawable.zentro_chat_bg),
                            contentDescription = "Chat Wallpaper",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alpha = session.wallpaperBrightness
                        )
                    }
                    "obsidian_matrix" -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF060814), Color(0xFF140D2B), Color(0xFF04050A))
                                    )
                                )
                        )
                    }
                    else -> {
                        val wallpaperRes = when (session.wallpaperKey) {
                            "custom_3d", "vip" -> com.example.R.drawable.zentro_vip_hero
                            "logo_3d", "logo" -> com.example.R.drawable.ic_zentro_logo
                            else -> com.example.R.drawable.zentro_chat_bg
                        }
                        Image(
                            painter = painterResource(id = wallpaperRes),
                            contentDescription = "Chat Wallpaper",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alpha = session.wallpaperBrightness
                        )
                    }
                }
            }
        }

        // Main Chat Column
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            // Top Bar
            Surface(
                color = ZentroSurface.copy(alpha = 0.92f),
                border = androidx.compose.foundation.BorderStroke(1.dp, ZentroCardBorder.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = ZentroTextPrimary)
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ZentroSurfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                            contentDescription = "Participant Avatar",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = session.participantName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = ZentroTextPrimary,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (session.isVerified) {
                                Spacer(modifier = Modifier.width(4.dp))
                                VipVerifiedBadge()
                            }
                        }
                        Text(
                            text = "${session.statusTime} • 4K Encrypted",
                            fontSize = 11.sp,
                            color = ZentroCyan,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    // Search / Emergency hide / Wallpaper live in a single overflow menu so the
                    // header never runs out of width on a portrait phone.
                    var showHeaderMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(
                            onClick = { showHeaderMenu = true },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E1735))
                                .border(1.2.dp, Color(0xFF3B2D5C), CircleShape)
                                .testTag("chat_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isSearchInChatActive) "Close search" else "Search messages") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    isSearchInChatActive = !isSearchInChatActive
                                    if (!isSearchInChatActive) chatSearchQuery = ""
                                },
                                modifier = Modifier.testTag("chat_search_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Emergency hide") },
                                leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = Color(0xFFFF5252)) },
                                onClick = {
                                    showHeaderMenu = false
                                    viewModel.triggerEmergencyChatLock()
                                },
                                modifier = Modifier.testTag("emergency_hide_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Chat wallpaper") },
                                leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null, tint = Color(0xFF00E5FF)) },
                                onClick = {
                                    showHeaderMenu = false
                                    showWallpaperDialog = true
                                },
                                modifier = Modifier.testTag("wallpaper_picker_button")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // 1. SHINY 3D CHROME METALLIC PILL AUDIO CALL ACTION (PULSING CYAN AURA)
                    IconButton(
                        onClick = {
                            if (!viewModel.verifyRestrictedAction()) {
                                return@IconButton
                            }
                            if (!session.isMutualFollow) {
                                viewModel.showToast("🔒 Follow Back आवश्यक है! ${session.participantName} के साथ दोनों तरफ से रिक्रूट होने पर ही ऑडियो कॉल अनलॉक होगी।")
                            } else {
                                onStartCall(session.participantName, false)
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(
                                2.dp,
                                if (session.isMutualFollow) {
                                    Brush.sweepGradient(
                                        listOf(Color(0xFF00F0FF), Color.White, Color(0xFF0066FF), Color(0xFF00F0FF))
                                    )
                                } else {
                                    Brush.linearGradient(listOf(Color(0xFF553355), Color(0xFF2E243A)))
                                },
                                CircleShape
                            )
                            .background(
                                if (session.isMutualFollow) {
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFFFFFFF), Color(0xFFCFD8DC), Color(0xFF78909C), Color(0xFF263238))
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF2E243A), Color(0xFF1B1626))
                                    )
                                }
                            )
                            .testTag("webrtc_audio_call_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            // Specular chrome metallic highlight reflection
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.5f), Color.Transparent)
                                        )
                                    )
                            )
                            Icon(
                                imageVector = if (session.isMutualFollow) Icons.Default.Call else Icons.Default.Lock,
                                contentDescription = "Native WebRTC 4K Audio Call",
                                tint = if (session.isMutualFollow) Color.Black else Color(0xFFFF2A85),
                                modifier = Modifier.size(if (session.isMutualFollow) 21.dp else 17.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // 2. SHINY 3D CHROME METALLIC PILL VIDEO CALL ACTION (PULSING PINK AURA)
                    IconButton(
                        onClick = {
                            if (!viewModel.verifyRestrictedAction()) {
                                return@IconButton
                            }
                            if (!session.isMutualFollow) {
                                viewModel.showToast("🔒 Follow Back आवश्यक है! ${session.participantName} के साथ दोनों तरफ से रिक्रूट होने पर ही 4K वीडियो कॉल अनलॉक होगी।")
                            } else {
                                onStartCall(session.participantName, true)
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(
                                2.dp,
                                if (session.isMutualFollow) {
                                    Brush.sweepGradient(
                                        listOf(Color(0xFFFF007F), Color.White, Color(0xFFFF2A85), Color(0xFFFF007F))
                                    )
                                } else {
                                    Brush.linearGradient(listOf(Color(0xFF553355), Color(0xFF2E243A)))
                                },
                                CircleShape
                            )
                            .background(
                                if (session.isMutualFollow) {
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFFFFFFF), Color(0xFFCFD8DC), Color(0xFF78909C), Color(0xFF263238))
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF2E243A), Color(0xFF1B1626))
                                    )
                                }
                            )
                            .testTag("webrtc_call_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            // Specular chrome metallic highlight reflection
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.5f), Color.Transparent)
                                        )
                                    )
                            )
                            Icon(
                                imageVector = if (session.isMutualFollow) Icons.Default.Videocam else Icons.Default.Lock,
                                contentDescription = "Native WebRTC 4K Video Call",
                                tint = if (session.isMutualFollow) Color.Black else Color(0xFFFF2A85),
                                modifier = Modifier.size(if (session.isMutualFollow) 23.dp else 17.dp)
                            )
                        }
                    }
                }
            }

            if (chatError != null || isChatLoading) {
                Surface(
                    color = if (chatError != null) Color(0xFF4A1722).copy(alpha = 0.94f) else Color(0xFF171129),
                    modifier = Modifier.fillMaxWidth(),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (chatError != null) Color(0xFFFF6B6B) else Color(0xFF00E5FF).copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isChatLoading && chatError == null) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = ZentroCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = chatError ?: "Connecting to Supabase chat…",
                            color = if (chatError != null) Color(0xFFFFC5C5) else ZentroCyan,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // In-Chat Search Input Banner (when active)
            AnimatedVisibility(visible = isSearchInChatActive) {
                Surface(
                    color = Color(0xFF130F24),
                    modifier = Modifier.fillMaxWidth(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextField(
                            value = chatSearchQuery,
                            onValueChange = { chatSearchQuery = it },
                            placeholder = { Text("Search messages in this chat...", fontSize = 12.sp, color = Color(0xFF8E9BB3)) },
                            modifier = Modifier.weight(1f),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true
                        )
                        if (chatSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { chatSearchQuery = "" }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // Voice Phrase Spotter Status Banner
            Surface(
                color = ZentroSurfaceVariant.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Mic Spotter",
                            tint = ZentroGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Voice Spotter: Say 'chat lock' or 'emergency hide'",
                            fontSize = 11.sp,
                            color = ZentroTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    TextButton(
                        onClick = { viewModel.triggerEmergencyChatLock() },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Text("Test Trigger", fontSize = 10.sp, color = ZentroNeonPink, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Messages List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                reverseLayout = false,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                if (chatSearchQuery.isNotEmpty() && filteredMessages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No messages found for \"$chatSearchQuery\"",
                                color = Color(0xFF8E9BB3),
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
                items(filteredMessages) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        mediaType = remoteMessages.firstOrNull { it.id == msg.id }?.messageType ?: "text",
                        onUnsend = if (msg.isFromMe) ({ deleteRemoteMessage(msg.id) }) else null
                    )
                }
            }

            // Chat Input Bar / Mutual Follow Lock Barrier
            Surface(
                color = ZentroSurface.copy(alpha = 0.95f),
                border = androidx.compose.foundation.BorderStroke(1.dp, ZentroCardBorder.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                if (!session.isMutualFollow) {
                    // MUTUAL FOLLOW MANDATORY BAR (User requirement: जब दोनों एक-दूसरे को फॉलो करेंगे सिर्फ तभी चैट और कॉल अनलॉक होगा)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color(0xFFFF2A85),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "🔒 Follow Back Required",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Text(
                            text = if (!session.isFollowing)
                                "${session.participantName} को Follow करें। जब वे आपको Follow Back करेंगे, तभी चैट, वॉयस कॉल और वीडियो कॉल अनलॉक होंगे."
                            else
                                "आपने Follow कर लिया है। ${session.participantName} के Follow Back करते ही चैट और कॉल अनलॉक हो जाएंगे.",
                            fontSize = 10.5.sp,
                            color = Color(0xFF9EA7C4),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Button(
                            onClick = {
                                viewModel.toggleFollowBackSession(session.id)
                            },
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(38.dp),
                            shape = RoundedCornerShape(19.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2A85))
                        ) {
                            Text(
                                text = if (session.isFollowing) "Following ✓ (Unfollow)" else "Follow ${session.participantName}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Gemini AI Live Status Bar
                        if (isGeminiTyping) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF13102B),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF00E5FF)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "✨ Google Gemini 3.5 Flash is thinking...",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF00E5FF)
                                    )
                                }
                            }
                        }

                        // Gemini AI Quick Prompts Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier.clickable {
                                    viewModel.askGeminiInActiveChat("Suggest a creative 4K reel caption for this chat")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF181230),
                                border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFF7C4DFF).copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("✨ Gemini Smart Reply", fontSize = 10.sp, color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                                }
                            }

                            Surface(
                                modifier = Modifier.clickable {
                                    viewModel.askGeminiInActiveChat("Summarize our discussion and next steps")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF181230),
                                border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFFFF2A85).copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("💡 Summarize", fontSize = 10.sp, color = Color(0xFFFF80AB), fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        // PHOTO ATTACHMENT (+) BUTTON (User requirement: प्लस (+) या Photo Icon)
                        IconButton(
                            onClick = {
                                if (!viewModel.verifyRestrictedAction()) return@IconButton
                                chatSendMediaLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E1735))
                                .border(1.2.dp, Color(0xFF00E5FF), CircleShape)
                                .testTag("chat_attach_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Attach Photo",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        TextField(
                            value = typedText,
                            onValueChange = { typedText = it },
                            placeholder = { Text("4K Encrypted message...", fontSize = 12.sp, color = Color(0xFF9EA7C4)) },
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, Color(0xFF3D2B5E), RoundedCornerShape(24.dp))
                                .testTag("chat_input_field"),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF171129),
                                unfocusedContainerColor = Color(0xFF171129),
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 3
                        )

                        IconButton(
                            onClick = { isEmojiPickerVisible = true },
                            modifier = Modifier.size(36.dp).testTag("chat_emoji_picker_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEmotions,
                                contentDescription = "Choose emoji",
                                tint = ZentroCyan,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Tap once to record and again to upload/send the voice message.
                        IconButton(
                            onClick = { if (viewModel.verifyRestrictedAction()) toggleVoiceRecording() },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isRecordingVoice) Color(0xFF7B173F) else Color(0xFF261334))
                                .border(1.2.dp, if (isRecordingVoice) Color(0xFFFF5252) else Color(0xFFFF2A85), CircleShape)
                                .testTag("chat_voice_mic_button")
                        ) {
                            Icon(
                                imageVector = if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (isRecordingVoice) "Stop and send voice message" else "Record voice message",
                                tint = if (isRecordingVoice) Color(0xFFFF5252) else Color(0xFFFF2A85),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // SHINY SEND BUTTON
                        IconButton(
                            onClick = { if (viewModel.verifyRestrictedAction()) sendRemoteText() },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF00F0FF), Color(0xFF0066FF))
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                .testTag("send_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "Send",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Wallpaper Selection Dialog (Gallery Pick, 3D Rotating, Samples, Brightness/Darkness Slider)
    if (showWallpaperDialog) {
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ViewInAr,
                        contentDescription = null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "3D वॉलपेपर व गैलरी फोटो सेटिंग्स",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. LIVE 3D PREVIEW CARD (Real-time live 3D rotation in dialog)
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✨ 3D लाइव रोटेशन प्रीव्यू:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00E5FF)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .graphicsLayer {
                                        if (is3dEnabled) {
                                            rotationY = autoSpin3d
                                            cameraDistance = 12f * density
                                        }
                                    }
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(
                                        2.dp,
                                        Brush.sweepGradient(
                                            listOf(Color(0xFF00E5FF), Color(0xFFFF2A85), Color(0xFFFFD54F), Color(0xFF00E5FF))
                                        ),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!customWallpaperUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = customWallpaperUri,
                                        contentDescription = "Gallery Preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        alpha = brightnessLevel
                                    )
                                } else {
                                    val previewRes = when (selectedPreset) {
                                        "vip" -> com.example.R.drawable.zentro_vip_hero
                                        "logo" -> com.example.R.drawable.ic_zentro_logo
                                        else -> com.example.R.drawable.zentro_chat_bg
                                    }
                                    Image(
                                        painter = painterResource(id = previewRes),
                                        contentDescription = "Sample Preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        alpha = brightnessLevel
                                    )
                                }
                            }
                        }
                    }

                    // 2. PICK FROM PHONE GALLERY BUTTON (User requirement: अपना बंदा गैलरी से फोटो डालेगा तो वो 3D में घूमने लगेगा)
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("pick_gallery_wallpaper_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF281C48),
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFFF2A85))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = Color(0xFFFF2A85),
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "+ अपनी गैलरी से फोटो चुनें (Pick Gallery Photo)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (customWallpaperUri != null) "गैलरी फोटो चुनी हुई है (Active)" else "फोन की गैलरी से कोई भी फोटो 3D में लगाएं",
                                        fontSize = 10.sp,
                                        color = Color(0xFF00E5FF)
                                    )
                                }
                            }
                        }
                    }

                    // 3. 4K STUDIO SAMPLE PHOTOS ROW
                    item {
                        Text(
                            text = "या 4K स्टूडियो सैंपल फोटो चुनें:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF8A93B2)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val samples = listOf(
                                Triple("VIP", "vip", com.example.R.drawable.zentro_vip_hero),
                                Triple("Cyber", "neon_studio", com.example.R.drawable.zentro_chat_bg),
                                Triple("Logo", "logo", com.example.R.drawable.ic_zentro_logo)
                            )
                            samples.forEach { (label, key, res) ->
                                val isChosen = customWallpaperUri == null && selectedPreset == key
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        customWallpaperUri = null
                                        selectedPreset = key
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                2.dp,
                                                if (isChosen) Color(0xFF00E5FF) else Color(0xFF382D55),
                                                RoundedCornerShape(10.dp)
                                            )
                                    ) {
                                        Image(
                                            painter = painterResource(id = res),
                                            contentDescription = label,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(label, fontSize = 10.sp, color = if (isChosen) Color(0xFF00E5FF) else Color.Gray)
                                }
                            }
                        }
                    }

                    // 4. 3D CONTINUOUS ROTATION SWITCH
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1B162C),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF32284D))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "🌀 3D Continuous 360° Rotation",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (is3dEnabled) "3D में लगातार घूमेगा" else "स्थिर (Normal Static HD)",
                                        fontSize = 10.sp,
                                        color = Color(0xFF00E5FF)
                                    )
                                }
                                Switch(
                                    checked = is3dEnabled,
                                    onCheckedChange = { is3dEnabled = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = Color(0xFFFF2A85)
                                    )
                                )
                            }
                        }
                    }

                    // 5. DARKNESS / BRIGHTNESS SLIDER (User requirement: मैनेज करने के लिए दो कि डार्क कितना सही है, ब्राइटनेस वगैरह रखूं)
                    item {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "वॉलपेपर ब्राइटनेस / डार्कनेस:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${(brightnessLevel * 100).toInt()}%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00E5FF)
                                )
                            }
                            Slider(
                                value = brightnessLevel,
                                onValueChange = { brightnessLevel = it },
                                valueRange = 0.15f..0.85f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF00E5FF),
                                    activeTrackColor = Color(0xFFFF2A85),
                                    inactiveTrackColor = Color(0xFF382D55)
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("डार्क (मैसेज साफ दिखेंगे)", fontSize = 9.sp, color = Color.Gray)
                                Text("ब्राइट (चमकीला)", fontSize = 9.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setChatWallpaper(
                            sessionId = session.id,
                            wallpaperKey = selectedPreset,
                            is3d = is3dEnabled,
                            customPath = customWallpaperUri,
                            brightness = brightnessLevel
                        )
                        showWallpaperDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2A85))
                ) {
                    Text("वॉलपेपर सेट करें (Apply)", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWallpaperDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            },
            containerColor = Color(0xFF140E26)
        )
    }
}
}

@Composable
private fun ChatMessageBubble(message: ChatMessage, onUnsend: (() -> Unit)? = null) {
    val isMe = message.isFromMe

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
    ) {
        if (isMe) {
            // Sent Message (Vibrant Neon Rose/Purple Gradient with Cyan glow)
            Box(
                modifier = Modifier
                    .widthIn(max = 285.dp)
                    .then(
                        if (onUnsend != null) Modifier.combinedClickable(
                            onClick = {},
                            onLongClick = onUnsend
                        ) else Modifier
                    )
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = 18.dp,
                            bottomEnd = 4.dp
                        )
                    )
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFFF007F), Color(0xFF7928CA), Color(0xFF4A00E0))
                        )
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(Color(0xFFFF80BF), Color(0xFF00E5FF))
                        ),
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = 18.dp,
                            bottomEnd = 4.dp
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Column {
                    if (message.mediaUrl != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.4f))
                        ) {
                            ChatMediaImage(
                                mediaUrl = message.mediaUrl,
                                fallbackRes = com.example.R.drawable.zentro_vip_hero
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Text(
                        text = message.content,
                        fontSize = 14.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "4K • Encrypted",
                            fontSize = 9.sp,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "✓✓",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5FF)
                        )
                    }
                }
            }
        } else {
            // Received Message (Deep Obsidian Violet with Neon Cyan Rim)
            Box(
                modifier = Modifier
                    .widthIn(max = 285.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = 4.dp,
                            bottomEnd = 18.dp
                        )
                    )
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF21183B), Color(0xFF140D26))
                        )
                    )
                    .border(
                        1.2.dp,
                        Brush.linearGradient(
                            listOf(Color(0xFF00E5FF).copy(alpha = 0.6f), Color(0xFFFF2A85).copy(alpha = 0.35f))
                        ),
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = 4.dp,
                            bottomEnd = 18.dp
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Column {
                    if (message.mediaUrl != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.4f))
                        ) {
                            ChatMediaImage(
                                mediaUrl = message.mediaUrl,
                                fallbackRes = com.example.R.drawable.zentro_chat_bg
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Text(
                        text = message.content,
                        fontSize = 14.sp,
                        color = Color(0xFFF0EDF6),
                        fontWeight = FontWeight.Normal,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "4K • Verified",
                            fontSize = 9.sp,
                            color = Color(0xFF00E5FF)
                        )
                    }
                }
            }
        }
    }
}


/** Shows the real photo when the message holds a URL/Uri (Cloudinary https or local), else a bundled placeholder. */
@Composable
private fun ChatMediaImage(mediaUrl: String?, fallbackRes: Int) {
    val isRealMedia = mediaUrl != null &&
        (mediaUrl.startsWith("http") || mediaUrl.startsWith("content:") || mediaUrl.startsWith("file:"))
    if (isRealMedia) {
        AsyncImage(
            model = mediaUrl,
            contentDescription = "Attached Media",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            error = painterResource(id = fallbackRes)
        )
    } else {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = "Attached Media",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}
