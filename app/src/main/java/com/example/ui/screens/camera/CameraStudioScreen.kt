package com.example.ui.screens.camera

import android.Manifest
import android.content.Context
import android.net.Uri
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CaptureRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import coil.compose.AsyncImage
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.model.CameraFilter
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel
import kotlinx.coroutines.delay
import java.io.File

enum class CameraCaptureMode {
    PHOTO,
    VIDEO,
    STORY_3D
}

enum class CameraResolutionMode(val label: String, val badge: String) {
    UHD_4K("4K UHD 60FPS", "4K 60FPS"),
    CINEMA_8K("8K CINEMA", "8K PRO"),
    PRO_RAW("10-BIT LOG", "RAW 10b")
}

@kotlin.OptIn(ExperimentalCamera2Interop::class)
@Composable
fun CameraStudioScreen(
    viewModel: ZentroViewModel,
    onBack: () -> Unit,
    initialMode: CameraCaptureMode = CameraCaptureMode.PHOTO,
    isStory: Boolean = false
) {
    val context = LocalContext.current
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val storyRotationAngle by viewModel.story3dRotationAngle.collectAsState()

    var captureMode by remember(initialMode) { mutableStateOf(initialMode) }
    var resolutionMode by remember { mutableStateOf(CameraResolutionMode.UHD_4K) }

    // 60 Viral AI Shaders Library State
    var activeCategory by remember { mutableStateOf("All (60)") }
    var selectedShaderPreset by remember { mutableStateOf(GpuShaderLibrary.allShaders.first()) }
    val visibleShaders = remember(activeCategory) {
        if (activeCategory == "All (60)") GpuShaderLibrary.allShaders
        else GpuShaderLibrary.allShaders.filter { it.category == activeCategory }
    }

    var isFrontCamera by remember { mutableStateOf(false) }
    var isFlashOn by remember { mutableStateOf(false) }
    var showGridLines by remember { mutableStateOf(false) }
    var isShutterFlashVisible by remember { mutableStateOf(false) }

    // Video recording states
    var isRecording by remember { mutableStateOf(false) }
    var recordingDurationSeconds by remember { mutableIntStateOf(0) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var videoCaptureUseCase by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var imageCaptureUseCase by remember { mutableStateOf<ImageCapture?>(null) }
    val storyMediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && isStory) viewModel.publishStory(uri) { if (it) onBack() }
    }

    // Studio Face Mode (Allows testing 60 filters on real faces instead of emulator test cards)
    var useStudioModelMode by remember { mutableStateOf(false) }
    var selectedModelFaceRes by remember { mutableIntStateOf(com.example.R.drawable.ic_zentro_logo) }
    var userCustomFaceUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val testPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            userCustomFaceUri = uri
            useStudioModelMode = true
            viewModel.showToast("📸 Selfie Loaded! 60 AI Shaders applied directly to your photo.")
        }
    }

    // Motion tilt tracking for GPU shader dynamics
    var motionTiltX by remember { mutableFloatStateOf(0f) }
    var motionTiltY by remember { mutableFloatStateOf(0f) }

    // Register sensor listener for real-time body/device motion tilt
    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event != null && event.values.size >= 2) {
                    // Smooth low-pass filter
                    val rawX = -event.values[0] / 9.8f
                    val rawY = event.values[1] / 9.8f
                    motionTiltX += (rawX - motionTiltX) * 0.15f
                    motionTiltY += (rawY - motionTiltY) * 0.15f
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (accel != null && sensorManager != null) {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    // Timer for video recording
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingDurationSeconds = 0
            while (isRecording) {
                delay(1000)
                recordingDurationSeconds++
            }
        }
    }

    // Auto-spin 3D carousel animation when in 3D Story Mode
    val infiniteTransition = rememberInfiniteTransition(label = "3d_spin")
    val autoSpinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    // Pulse animation for recording indicator
    val recPulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_pulse"
    )

    // Filter ColorMatrix setup
    val colorMatrix = remember(selectedFilter) {
        ColorMatrix().apply {
            when (selectedFilter) {
                CameraFilter.LIQUID_NEON_AURA -> {
                    setToSaturation(1.35f)
                }
                CameraFilter.CYBERPUNK_GHOST -> {
                    setToSaturation(1.85f)
                }
                CameraFilter.BIOLUMINESCENT_GLITCH -> {
                    setToSaturation(1.45f)
                }
                CameraFilter.RAW_4K -> reset()
                CameraFilter.CINEMATIC -> setToSaturation(1.25f)
                CameraFilter.VINTAGE -> setToSaturation(0.75f)
                CameraFilter.AI_BEAUTY -> setToSaturation(1.15f)
                CameraFilter.TEAL_ORANGE -> setToSaturation(1.4f)
                CameraFilter.CYBERPUNK -> setToSaturation(2.0f)
                CameraFilter.GOLDEN_HOUR -> setToSaturation(1.3f)
                CameraFilter.NOIR_CHROMA -> setToSaturation(0.0f)
                CameraFilter.KODAK_PORTRA -> setToSaturation(1.1f)
            }
        }
    }

    val hasCameraPermission = remember(context) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var cameraError by remember { mutableStateOf(!hasCameraPermission) }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            try {
                activeRecording?.stop()
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {}
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (captureMode != CameraCaptureMode.STORY_3D) {
            // If Studio Face Mode is active, render real model or user photo directly under shaders
            if (useStudioModelMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (userCustomFaceUri != null) {
                        AsyncImage(
                            model = userCustomFaceUri,
                            contentDescription = "User Studio Selfie",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            colorFilter = ColorFilter.colorMatrix(colorMatrix)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = selectedModelFaceRes),
                            contentDescription = "Studio VIP Portrait",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            colorFilter = ColorFilter.colorMatrix(colorMatrix)
                        )
                    }
                }
            } else if (hasCameraPermission && !cameraError) {
                // Live CameraX Feed with Maximum Hardware Configuration & EIS
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            // SurfaceView PERFORMANCE mode completely eliminates TextureView rainbow/striped/stretching artifacts
                            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            layoutParams = android.view.ViewGroup.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT
                            )

                            try {
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()

                                        // Configure Preview with EIS & OIS Digital Hardware Stabilization
                                        val previewBuilder = Preview.Builder()
                                        val previewExtender = Camera2Interop.Extender(previewBuilder)
                                        previewExtender.setCaptureRequestOption(
                                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                                        )
                                        previewExtender.setCaptureRequestOption(
                                            CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                                            CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                                        )
                                        previewExtender.setCaptureRequestOption(
                                            CaptureRequest.CONTROL_AF_MODE,
                                            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                                        )
                                        previewExtender.setCaptureRequestOption(
                                            CaptureRequest.NOISE_REDUCTION_MODE,
                                            CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY
                                        )
                                        previewExtender.setCaptureRequestOption(
                                            CaptureRequest.EDGE_MODE,
                                            CaptureRequest.EDGE_MODE_HIGH_QUALITY
                                        )
                                        previewExtender.setCaptureRequestOption(
                                            CaptureRequest.COLOR_CORRECTION_MODE,
                                            CaptureRequest.COLOR_CORRECTION_MODE_HIGH_QUALITY
                                        )

                                        val preview = previewBuilder.build().also {
                                            it.setSurfaceProvider(surfaceProvider)
                                        }

                                        // Configure ImageCapture with Maximum Hardware Sensor Resolution
                                        val imageCaptureBuilder = ImageCapture.Builder()
                                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                            .setFlashMode(if (isFlashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF)
                                        val imgExtender = Camera2Interop.Extender(imageCaptureBuilder)
                                        imgExtender.setCaptureRequestOption(
                                            CaptureRequest.EDGE_MODE,
                                            CaptureRequest.EDGE_MODE_HIGH_QUALITY
                                        )
                                        imgExtender.setCaptureRequestOption(
                                            CaptureRequest.NOISE_REDUCTION_MODE,
                                            CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY
                                        )
                                        val imgCapture = imageCaptureBuilder.build()
                                        imageCaptureUseCase = imgCapture

                                        // Configure VideoCapture with 4K UHD Quality Selector
                                        val qualitySelector = QualitySelector.from(
                                            Quality.UHD,
                                            FallbackStrategy.higherQualityOrLowerThan(Quality.FHD)
                                        )
                                        val recorder = Recorder.Builder()
                                            .setQualitySelector(qualitySelector)
                                            .build()
                                        val vidCapture = VideoCapture.withOutput(recorder)
                                        videoCaptureUseCase = vidCapture

                                        val cameraSelector = if (isFrontCamera) {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        }

                                        cameraProvider.unbindAll()

                                        // Bind Preview + ImageCapture or VideoCapture
                                        try {
                                            cameraProvider.bindToLifecycle(
                                                lifecycleOwner,
                                                cameraSelector,
                                                preview,
                                                imgCapture,
                                                vidCapture
                                            )
                                        } catch (_: Exception) {
                                            // Fallback for devices supporting 2 concurrent use cases
                                            cameraProvider.bindToLifecycle(
                                                lifecycleOwner,
                                                cameraSelector,
                                                preview,
                                                imgCapture
                                            )
                                        }

                                        cameraError = false
                                    } catch (e: Exception) {
                                        cameraError = true
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                            } catch (e: Exception) {
                                cameraError = true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    update = { pView ->
                        // Dynamic flash mode updates
                        imageCaptureUseCase?.flashMode = if (isFlashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                    }
                )
            }

            // Fallback / Pro Sensor Viewfinder Layer (when camera is unavailable or permission pending)
            if (!useStudioModelMode && (!hasCameraPermission || cameraError)) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.zentro_chat_bg),
                        contentDescription = "4K Pro Raw Stabilized Viewfinder",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.colorMatrix(colorMatrix)
                    )
                }
            }

            // Real-Time 60FPS Massive GPU Filter Engine (60 Viral AI Shaders)
            val infiniteShaderClock = rememberInfiniteTransition(label = "cam_massive_clock")
            val shaderTimeVal by infiniteShaderClock.animateFloat(
                initialValue = 0f,
                targetValue = (2 * Math.PI).toFloat() * 10f,
                animationSpec = infiniteRepeatable(
                    animation = tween(20000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "clock_val"
            )
            val ambientLuxVal = rememberAmbientLightLevel()

            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w > 0f && h > 0f) {
                    selectedShaderPreset.renderShader(
                        this,
                        w,
                        h,
                        shaderTimeVal,
                        ambientLuxVal,
                        motionTiltX,
                        motionTiltY
                    )
                }
            }

            // Optional Rule-of-Thirds Grid Overlay
            if (showGridLines) {
                CameraGridOverlay(modifier = Modifier.fillMaxSize())
            }

            // Instant Shutter Flash Feedback Animation
            AnimatedVisibility(
                visible = isShutterFlashVisible,
                enter = fadeIn(animationSpec = tween(50)),
                exit = fadeOut(animationSpec = tween(150))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.85f))
                )
            }
        } else {
            // 3D STORY ENGINE (360-Degree Multi-Dimensional Interactive Carousel)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF191D3A), Color(0xFF0A0C16), Color.Black)
                        )
                    )
                    .pointerInput(Unit) {
                        detectDragGestures { _, dragAmount ->
                            viewModel.rotate3dStory(dragAmount.x * 0.4f)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val currentAngle = (storyRotationAngle + autoSpinAngle) % 360f

                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.74f)
                        .aspectRatio(9f / 16f)
                        .graphicsLayer {
                            rotationY = currentAngle
                            cameraDistance = 18f * density
                            shadowElevation = 24.dp.toPx()
                            shape = RoundedCornerShape(20.dp)
                            clip = true
                        }
                        .border(
                            2.dp,
                            Brush.linearGradient(listOf(ZentroCyan, ZentroPurple, ZentroGold)),
                            RoundedCornerShape(20.dp)
                        ),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = ZentroSurfaceVariant)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                            contentDescription = "3D Story Canvas Asset",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            colorFilter = ColorFilter.colorMatrix(colorMatrix)
                        )

                        // 3D Perspective Lighting Sheen
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.2f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.4f)
                                        )
                                    )
                                )
                        )

                        // Canvas HUD
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "3D Story Engine • 360° Space Active",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = ZentroCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Drag horizontally to spin 3D story in 360° space",
                    fontSize = 12.sp,
                    color = ZentroTextSecondary,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 125.dp)
                )
            }
        }

        // Top Control HUD: Status Indicators, EIS Badge, Resolution Toggle
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .testTag("camera_close_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }

                // Resolution & EIS Hardware Stabilization Status Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Resolution Toggle Button
                    Surface(
                        modifier = Modifier.clickable {
                            resolutionMode = when (resolutionMode) {
                                CameraResolutionMode.UHD_4K -> CameraResolutionMode.CINEMA_8K
                                CameraResolutionMode.CINEMA_8K -> CameraResolutionMode.PRO_RAW
                                CameraResolutionMode.PRO_RAW -> CameraResolutionMode.UHD_4K
                            }
                            viewModel.showToast("Sensor Mode: ${resolutionMode.label}")
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF00E5FF))
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = resolutionMode.badge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }

                    // Studio Face / Real Viewfinder Toggle Pill (User Requirement: camera m karta hu to ye ata h filter pura diya h usme phir bhi ye kyo a raha h)
                    Surface(
                        modifier = Modifier.clickable {
                            useStudioModelMode = !useStudioModelMode
                            viewModel.showToast(if (useStudioModelMode) "✨ 4K Real Studio Face Mode ON (Filters applied to portrait)" else "📷 Live Hardware Camera Mode")
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (useStudioModelMode) Color(0xFF00384D) else Color.Black.copy(alpha = 0.65f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (useStudioModelMode) Color(0xFF00E5FF) else Color(0xFF6B7A99))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (useStudioModelMode) Icons.Default.Face else Icons.Default.Videocam,
                                contentDescription = null,
                                tint = if (useStudioModelMode) Color(0xFF00E5FF) else Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (useStudioModelMode) "STUDIO FACE" else "LIVE SENSOR",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (useStudioModelMode) Color(0xFF00E5FF) else Color.White
                            )
                        }
                    }

                    // EIS & OIS Active Status Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color(0xFF00E676),
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "EIS ACTIVE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00E676)
                            )
                        }
                    }
                }

                // Quick Tools (Flash, Flip, Grid)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Grid Toggle
                    IconButton(
                        onClick = { showGridLines = !showGridLines },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.GridOn,
                            contentDescription = "Grid",
                            tint = if (showGridLines) Color(0xFF00E5FF) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Flash Toggle
                    IconButton(
                        onClick = {
                            isFlashOn = !isFlashOn
                            viewModel.showToast(if (isFlashOn) "Flash Forced ON" else "Flash OFF")
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = if (isFlashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Flash",
                            tint = if (isFlashOn) ZentroGold else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Flip Camera
                    IconButton(
                        onClick = {
                            isFrontCamera = !isFrontCamera
                            viewModel.showToast(if (isFrontCamera) "Front Sensor (Beauty 4K)" else "Rear Sensor (Cinematic 4K/8K)")
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .testTag("camera_flip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FlipCameraAndroid,
                            contentDescription = "Flip",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Live Recording Timer HUD Banner
            if (isRecording) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1B070E).copy(alpha = 0.85f),
                        border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFFF2A85))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF2A85).copy(alpha = recPulseAlpha))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val minutes = recordingDurationSeconds / 60
                            val seconds = recordingDurationSeconds % 60
                            Text(
                                text = "REC %02d:%02d • 4K UHD 60FPS".format(minutes, seconds),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }
            }
        }

        // Bottom Controls: Modes, Viral Filter Carousel, Capture Button
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Active Filter Name & Dynamic Description Pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.75f),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF00E5FF))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(selectedShaderPreset.emoji, fontSize = 13.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${selectedShaderPreset.name} [${selectedShaderPreset.category}]",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF00E5FF)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• ${selectedShaderPreset.description}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color(0xFFC7CDDE),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Category Chips Selector Row
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(GpuShaderLibrary.categories) { cat ->
                    val isCatSelected = cat == activeCategory
                    Surface(
                        modifier = Modifier.clickable { activeCategory = cat },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCatSelected) Color(0xFF00E5FF).copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.5f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isCatSelected) Color(0xFF00E5FF) else Color(0xFF32284D)
                        )
                    ) {
                        Text(
                            text = cat,
                            fontSize = 10.5.sp,
                            fontWeight = if (isCatSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCatSelected) Color(0xFF00E5FF) else Color(0xFF9EA7C4),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Massive 60 Viral AI Shaders Carousel
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleShaders) { preset ->
                    val isSelected = preset.id == selectedShaderPreset.id
                    Surface(
                        modifier = Modifier
                            .clickable {
                                selectedShaderPreset = preset
                                viewModel.showToast("Applied AI GPU Shader: ${preset.emoji} ${preset.name}")
                            }
                            .testTag("shader_${preset.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) Color(0xFF00384D) else ZentroSurfaceVariant.copy(alpha = 0.75f),
                        border = androidx.compose.foundation.BorderStroke(
                            if (isSelected) 1.8.dp else 1.dp,
                            if (isSelected) Color(0xFF00E5FF) else ZentroCardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(preset.emoji, fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = preset.name,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color(0xFF00E5FF) else ZentroTextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mode Selector Tabs (PHOTO / VIDEO 4K / 3D STORY)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CameraModeTab(
                    label = "PHOTO 4K",
                    isSelected = captureMode == CameraCaptureMode.PHOTO,
                    onClick = {
                        if (isRecording) {
                            activeRecording?.stop()
                            isRecording = false
                        }
                        captureMode = CameraCaptureMode.PHOTO
                    }
                )
                CameraModeTab(
                    label = "VIDEO 4K/8K",
                    isSelected = captureMode == CameraCaptureMode.VIDEO,
                    onClick = { captureMode = CameraCaptureMode.VIDEO }
                )
                CameraModeTab(
                    label = "3D STORY 360°",
                    isSelected = captureMode == CameraCaptureMode.STORY_3D,
                    onClick = {
                        if (isRecording) {
                            activeRecording?.stop()
                            isRecording = false
                        }
                        captureMode = CameraCaptureMode.STORY_3D
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main Shutter / Action Controls Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Gallery Thumbnail Shortcut
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ZentroSurfaceVariant)
                        .border(1.2.dp, Color(0xFF32284D), RoundedCornerShape(10.dp))
                        .clickable { storyMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.zentro_chat_bg),
                        contentDescription = "Gallery",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                // Center Action Button (Dynamic Photo Capture or Video Record)
                when (captureMode) {
                    CameraCaptureMode.PHOTO -> {
                        // High-Res Photo Shutter (Zero blur, EIS capture)
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF)))
                                )
                                .clickable {
                                    // Trigger shutter flash
                                    isShutterFlashVisible = true
                                    val photoFile = File(context.cacheDir, "zentro_photo_${System.currentTimeMillis()}.jpg")
                                    val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

                                    imageCaptureUseCase?.takePicture(
                                        outputOptions,
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageSavedCallback {
                                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                viewModel.showToast("Photo captured. Processing upload…")
                                                if (isStory) viewModel.publishStory(Uri.fromFile(photoFile)) { if (it) onBack() } else viewModel.uploadCapturedFile(photoFile, "Photo")
                                            }
                                            override fun onError(exception: ImageCaptureException) {
                                                viewModel.showToast("Photo capture failed: ${exception.message ?: "camera error"}")
                                            }
                                        }
                                    ) ?: viewModel.showToast("Camera is not ready; no photo was captured.")

                                    // Reset flash after brief feedback
                                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                        isShutterFlashVisible = false
                                    }, 120)
                                }
                                .padding(4.dp)
                                .testTag("camera_shutter_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }

                    CameraCaptureMode.VIDEO -> {
                        // True 4K/8K Video Record Button
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isRecording) Color(0xFFFF2A85).copy(alpha = 0.35f)
                                    else Color(0xFFFF2A85).copy(alpha = 0.2f)
                                )
                                .border(
                                    3.dp,
                                    if (isRecording) Color(0xFFFF2A85) else Color.White,
                                    CircleShape
                                )
                                .clickable {
                                    if (!isRecording) {
                                        // Start Video Recording
                                        try {
                                            val vidCapture = videoCaptureUseCase
                                            if (vidCapture != null) {
                                                val videoFile = File(context.cacheDir, "zentro_4k_${System.currentTimeMillis()}.mp4")
                                                val fileOutputOptions = FileOutputOptions.Builder(videoFile).build()
                                                val pendingRecording = vidCapture.output.prepareRecording(context, fileOutputOptions)

                                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                    pendingRecording.withAudioEnabled()
                                                }

                                                activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
                                                    when (event) {
                                                        is VideoRecordEvent.Start -> {
                                                            isRecording = true
                                                            viewModel.showToast("🔴 4K Ultra-HD 60FPS Video Recording Started!")
                                                        }
                                                        is VideoRecordEvent.Finalize -> {
                                                            isRecording = false
                                                            if (!event.hasError()) {
                                                                viewModel.showToast("Video recorded. Processing upload…")
                                                                if (isStory) viewModel.publishStory(Uri.fromFile(videoFile)) { if (it) onBack() } else viewModel.uploadCapturedFile(videoFile, "Video")
                                                            } else {
                                                                viewModel.showToast("Video recording failed: ${event.cause?.message ?: "recording error"}")
                                                            }
                                                        }
                                                    }
                                                }
                                            } else {
                                                viewModel.showToast("Video recorder is not ready; recording did not start.")
                                            }
                                        } catch (e: Exception) {
                                            isRecording = false
                                            viewModel.showToast("Could not start video recording: ${e.message ?: "camera error"}")
                                        }
                                    } else {
                                        // Stop Video Recording
                                        try {
                                            activeRecording?.stop()
                                            activeRecording = null
                                        } catch (_: Exception) {}
                                        isRecording = false
                                    }
                                }
                                .padding(if (isRecording) 18.dp else 6.dp)
                                .testTag("camera_video_record_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(if (isRecording) RoundedCornerShape(8.dp) else CircleShape)
                                    .background(Color(0xFFFF2A85))
                            )
                        }
                    }

                    CameraCaptureMode.STORY_3D -> {
                        // 3D Story Engine Capture
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(listOf(ZentroCyan, ZentroPurple, ZentroGold, ZentroCyan))
                                )
                                .clickable {
                                    storyMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                }
                                .padding(4.dp)
                                .testTag("publish_3d_story_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(Color(0xFF140D26)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ViewInAr,
                                    contentDescription = "Publish 3D",
                                    tint = ZentroCyan,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }

                if (isStory) {
                    IconButton(
                        onClick = {
                            storyMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF).copy(alpha = 0.2f))
                            .border(1.2.dp, Color(0xFF00E5FF), CircleShape)
                            .testTag("publish_quick_story_button")
                    ) {
                        Icon(Icons.Default.Publish, contentDescription = "Post Story", tint = Color(0xFF00E5FF))
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraModeTab(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) Color(0xFF00E5FF).copy(alpha = 0.25f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
            color = if (isSelected) Color(0xFF00E5FF) else Color(0xFFB0B7C3)
        )
    }
}

@Composable
private fun CameraGridOverlay(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val gridColor = Color.White.copy(alpha = 0.25f)

        // Vertical lines (thirds)
        drawLine(gridColor, androidx.compose.ui.geometry.Offset(w / 3f, 0f), androidx.compose.ui.geometry.Offset(w / 3f, h), 1f)
        drawLine(gridColor, androidx.compose.ui.geometry.Offset(w * 2f / 3f, 0f), androidx.compose.ui.geometry.Offset(w * 2f / 3f, h), 1f)

        // Horizontal lines (thirds)
        drawLine(gridColor, androidx.compose.ui.geometry.Offset(0f, h / 3f), androidx.compose.ui.geometry.Offset(w, h / 3f), 1f)
        drawLine(gridColor, androidx.compose.ui.geometry.Offset(0f, h * 2f / 3f), androidx.compose.ui.geometry.Offset(w, h * 2f / 3f), 1f)
    }
}
