package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.*
import kotlin.random.Random

/**
 * Native Kotlin 3D Liquid Water Upload Sheet with Floating Glassmorphic Buttons
 * and spectacular fluid splash animation for successful video/story posts.
 */

enum class UploadPostType(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    VIDEO_STORY("4K Video Story", Icons.Default.Videocam),
    PHOTO_POST("4K Pro Photo", Icons.Default.CameraAlt),
    STORY_3D("360° 3D Mesh", Icons.Default.ViewInAr)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiquidWaterUploadSheet(
    onDismiss: () -> Unit,
    onPostSuccess: (mediaRes: Int, caption: String, type: UploadPostType) -> Unit
) {
    var selectedType by remember { mutableStateOf(UploadPostType.PHOTO_POST) }
    var captionText by remember { mutableStateOf("") }
    var selectedMediaRes by remember { mutableIntStateOf(com.example.R.drawable.zentro_vip_hero) }

    // Splash animation triggering
    var isSplashing by remember { mutableStateOf(false) }

    val sampleMediaOptions = listOf(
        com.example.R.drawable.zentro_vip_hero to "VIP 4K Studio",
        com.example.R.drawable.zentro_chat_bg to "Cyber Neon 4K",
        com.example.R.drawable.ic_zentro_logo to "Gold Emblem"
    )

    // Continuous 3D Liquid Fluid Phase
    val infiniteTransition = rememberInfiniteTransition(label = "water_upload_time")
    val waterPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat() * 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "water_phase"
    )

    // Splash expansion animation
    val splashProgress = remember { Animatable(0f) }

    LaunchedEffect(isSplashing) {
        if (isSplashing) {
            splashProgress.snapTo(0f)
            splashProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(750, easing = FastOutSlowInEasing)
            )
            delay(150)
            onPostSuccess(
                selectedMediaRes,
                captionText.ifBlank { "New 4K Ultra-HD Liquid Story on Zentro! 🌊✨" },
                selectedType
            )
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSplashing) onDismiss() },
        containerColor = Color.Transparent,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color(0xFF070B14))
        ) {
            // Background Layer: 3D Dynamic Liquid Water Simulation Surface
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height

                // Deep sea neon fluid gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF031625),
                            Color(0xFF062B3F),
                            Color(0xFF0B1426)
                        )
                    )
                )

                // Render continuous flowing 3D water waves
                renderUploadWaterWaves(w, h, waterPhase)
            }

            // Foreground Content: Floating Glassmorphic Crystalline UI
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Handle Pill
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5FF).copy(alpha = 0.5f))
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Title Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Waves,
                                contentDescription = null,
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "3D Liquid Upload Studio",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                        Text(
                            text = "4K / 8K Zero-Blur Studio Post Engine",
                            fontSize = 11.sp,
                            color = Color(0xFF80D8FF)
                        )
                    }

                    // Water Sparkle Badge
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF00E5FF).copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF))
                    ) {
                        Text(
                            text = "💧 60FPS FLUID",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5FF),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Floating Glassmorphic Post Type Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UploadPostType.values().forEach { type ->
                        val isSelected = type == selectedType
                        val bgModifier = if (isSelected) {
                            Modifier.background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF00E5FF).copy(alpha = 0.35f),
                                        Color(0xFF006064).copy(alpha = 0.25f)
                                    )
                                )
                            )
                        } else {
                            Modifier.background(Color.White.copy(alpha = 0.06f))
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .then(bgModifier)
                                .border(
                                    1.2.dp,
                                    if (isSelected) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.15f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { selectedType = type }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = type.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color(0xFF00E5FF) else Color(0xFFC7CDDE),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = type.title,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else Color(0xFF9EA7C4)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Media Selector Floating Prism Row
                Text(
                    text = "Select 4K Studio Media Asset:",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF80D8FF),
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(sampleMediaOptions) { (res, label) ->
                        val isMediaSelected = selectedMediaRes == res
                        Box(
                            modifier = Modifier
                                .size(width = 96.dp, height = 96.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    2.dp,
                                    if (isMediaSelected) Color(0xFFFF2A85) else Color.White.copy(alpha = 0.15f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedMediaRes = res }
                        ) {
                            Image(
                                painter = painterResource(id = res),
                                contentDescription = label,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )

                            // Glass overlay label
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth(),
                                color = Color.Black.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 9.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Floating Glassmorphic Caption Field
                OutlinedTextField(
                    value = captionText,
                    onValueChange = { captionText = it },
                    placeholder = {
                        Text(
                            text = "Write your 4K liquid story caption...",
                            fontSize = 12.sp,
                            color = Color(0xFF80D8FF).copy(alpha = 0.6f)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0A1526).copy(alpha = 0.65f))
                        .testTag("upload_sheet_caption_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF00E5FF),
                        unfocusedBorderColor = Color(0xFF00E5FF).copy(alpha = 0.25f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Floating Glassmorphic Publish Button
                Button(
                    onClick = {
                        isSplashing = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("upload_sheet_publish_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF00E5FF),
                                        Color(0xFF7C4DFF),
                                        Color(0xFFFF2A85)
                                    )
                                )
                            )
                            .border(1.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Publish,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "पब्लिश करें • Publish 4K Story",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // Fluid Splash Animation Overlay upon publication!
            if (isSplashing) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    renderSplashAnimation(size.width, size.height, splashProgress.value)
                }
            }
        }
    }
}

private fun DrawScope.renderUploadWaterWaves(width: Float, height: Float, phase: Float) {
    val wavePath = Path()
    val waveCount = 4

    for (wIndex in 0 until waveCount) {
        val yBase = height * (0.35f + wIndex * 0.18f)
        val waveFreq = 0.008f + (wIndex * 0.003f)
        val waveSpeed = phase * (1.2f + wIndex * 0.4f)
        val amplitude = 12f + (wIndex * 6f)

        wavePath.reset()
        wavePath.moveTo(0f, yBase)

        var x = 0f
        while (x <= width) {
            val y = yBase + sin(x * waveFreq + waveSpeed) * amplitude + cos(x * waveFreq * 0.5f + waveSpeed) * (amplitude * 0.5f)
            wavePath.lineTo(x, y)
            x += 10f
        }

        wavePath.lineTo(width, height)
        wavePath.lineTo(0f, height)
        wavePath.close()

        val waveColor = when (wIndex) {
            0 -> Color(0xFF00E5FF).copy(alpha = 0.08f)
            1 -> Color(0xFF00B0FF).copy(alpha = 0.06f)
            2 -> Color(0xFF7C4DFF).copy(alpha = 0.05f)
            else -> Color(0xFFFF2A85).copy(alpha = 0.04f)
        }

        drawPath(wavePath, color = waveColor, blendMode = BlendMode.Screen)
    }
}

private fun DrawScope.renderSplashAnimation(width: Float, height: Float, progress: Float) {
    val cx = width / 2f
    val cy = height / 2f

    // Concentric expanding shockwaves
    val maxRadius = max(width, height) * 0.75f
    val currentRadius = maxRadius * progress
    val alpha = (1f - progress).coerceIn(0f, 1f)

    // Outer ripple ring
    drawCircle(
        color = Color(0xFF00E5FF).copy(alpha = alpha * 0.65f),
        radius = currentRadius,
        center = Offset(cx, cy),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6f * (1f - progress) + 2f),
        blendMode = BlendMode.Screen
    )

    // Secondary ripple ring
    drawCircle(
        color = Color(0xFFFF2A85).copy(alpha = alpha * 0.5f),
        radius = currentRadius * 0.7f,
        center = Offset(cx, cy),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f),
        blendMode = BlendMode.Screen
    )

    // 3D Liquid Splash Droplets Bursting Outward
    val dropletCount = 36
    for (i in 0 until dropletCount) {
        val angle = (i.toFloat() / dropletCount) * 2 * PI
        val speed = (180f + (i % 7) * 45f) * progress
        val dx = cx + cos(angle).toFloat() * speed
        val dy = cy + sin(angle).toFloat() * speed - (sin(progress * PI.toFloat()) * 30f) // parabolic droplet arc

        val dropletRadius = (6f * (1f - progress * 0.7f)).coerceAtLeast(1.5f)

        drawCircle(
            color = if (i % 2 == 0) Color(0xFF00E5FF).copy(alpha = alpha) else Color(0xFFFF2A85).copy(alpha = alpha),
            radius = dropletRadius,
            center = Offset(dx, dy),
            blendMode = BlendMode.Screen
        )
    }
}
