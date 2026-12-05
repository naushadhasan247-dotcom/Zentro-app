package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Color Tokens for Dangerous Cybernetic Core & Glowing Fluid
private val CyberElectricBlue = Color(0xFF00F0FF)
private val CyberNeonPurple = Color(0xFFB026FF)
private val CyberDeepViolet = Color(0xFF7C4DFF)
private val CyberElectricCyan = Color(0xFF00E5FF)
private val CyberHotPink = Color(0xFFFF007F)
private val CyberDarkVoid = Color(0xFF0A0518)

/**
 * Real-time Gyroscopic & Accelerometer Sensor State
 * Captures hardware phone tilts with zero lag, smooth exponential smoothing (EMA),
 * and parallax depth vectors for 3D UI translation and rotation.
 */
class GyroMotionState(
    val tiltXState: State<Float>,
    val tiltYState: State<Float>,
    val shakeIntensityState: State<Float>,
    val isSensorActiveState: State<Boolean>
) {
    val tiltX: Float get() = tiltXState.value
    val tiltY: Float get() = tiltYState.value
    val shakeIntensity: Float get() = shakeIntensityState.value
    val isSensorActive: Boolean get() = isSensorActiveState.value
}

/**
 * Remember and bind the Android SensorManager to hardware gyroscope and accelerometer.
 * Runs with SENSOR_DELAY_GAME for high-frequency 60/120fps motion tracking with zero lag.
 */
@Composable
fun rememberGyroMotionState(): GyroMotionState {
    val context = LocalContext.current
    val rawTiltX = remember { mutableFloatStateOf(0f) }
    val rawTiltY = remember { mutableFloatStateOf(0f) }
    val shakeIntensity = remember { mutableFloatStateOf(0f) }
    val isSensorActive = remember { mutableStateOf(false) }

    // Ambient floating simulation for natural organic sway when phone is resting
    val ambientTransition = rememberInfiniteTransition(label = "ambient_gyro_sway")
    val ambientSwayX by ambientTransition.animateFloat(
        initialValue = -0.15f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_x"
    )
    val ambientSwayY by ambientTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = -0.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(4400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_y"
    )

    // Smooth lerped tilt values to eliminate sensor jitter while maintaining zero lag
    val smoothTiltX = remember { Animatable(0f) }
    val smoothTiltY = remember { Animatable(0f) }

    LaunchedEffect(rawTiltX.floatValue, ambientSwayX) {
        val targetX = (rawTiltX.floatValue + ambientSwayX).coerceIn(-1.5f, 1.5f)
        smoothTiltX.animateTo(
            targetValue = targetX,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
    }

    LaunchedEffect(rawTiltY.floatValue, ambientSwayY) {
        val targetY = (rawTiltY.floatValue + ambientSwayY).coerceIn(-1.5f, 1.5f)
        smoothTiltY.animateTo(
            targetValue = targetY,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
    }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        var lastAccel = 9.8f
        var currentAccel = 9.8f

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null) return
                isSensorActive.value = true

                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        val rotationMatrix = FloatArray(9)
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        val orientation = FloatArray(3)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        // orientation[1] = pitch (tilt around X axis, tilt front/back)
                        // orientation[2] = roll (tilt around Y axis, tilt left/right)
                        val pitch = orientation[1]
                        val roll = orientation[2]

                        // Map radians (-pi/2 to pi/2) to normalized range (-1f to 1f)
                        rawTiltX.floatValue = (roll / (PI / 3.0)).toFloat().coerceIn(-1.2f, 1.2f)
                        rawTiltY.floatValue = (pitch / (PI / 3.0)).toFloat().coerceIn(-1.2f, 1.2f)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]

                        // Map acceleration to tilt normalized (-1f to 1f)
                        rawTiltX.floatValue = (-x / 7.5f).coerceIn(-1.2f, 1.2f)
                        rawTiltY.floatValue = (y / 7.5f).coerceIn(-1.2f, 1.2f)

                        // Shake detection
                        lastAccel = currentAccel
                        currentAccel = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
                        val delta = currentAccel - lastAccel
                        val accelDelta = if (delta < 0) -delta else delta
                        if (accelDelta > 5.5f) {
                            shakeIntensity.floatValue = (accelDelta / 12f).coerceIn(0f, 1f)
                        } else {
                            shakeIntensity.floatValue = maxOf(0f, shakeIntensity.floatValue - 0.05f)
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val rotVectorSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (rotVectorSensor != null) {
            sensorManager.registerListener(sensorListener, rotVectorSensor, SensorManager.SENSOR_DELAY_GAME)
        }
        if (accelSensor != null) {
            sensorManager.registerListener(sensorListener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
        }

        onDispose {
            sensorManager?.unregisterListener(sensorListener)
        }
    }

    return remember(smoothTiltX, smoothTiltY, shakeIntensity, isSensorActive) {
        GyroMotionState(
            tiltXState = smoothTiltX.asState(),
            tiltYState = smoothTiltY.asState(),
            shakeIntensityState = shakeIntensity,
            isSensorActiveState = isSensorActive
        )
    }
}

/**
 * Dangerous 3D Cybernetic Chat Core Card with Real-Time Gyroscopic Parallax Depth
 * Reacts dynamically to physical mobile phone tilts along X and Y axes,
 * shifting the 3D core logo, glowing fluid background, and holographic grid.
 */
@Composable
fun GyroscopicCyberneticChatCard(
    gyroState: GyroMotionState,
    onOpenAiChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tiltX = gyroState.tiltX
    val tiltY = gyroState.tiltY
    val shake = gyroState.shakeIntensity

    // Parallax depth offsets for multi-layer 3D effect
    // Layer 0 (Fluid Background): subtle shift
    val fluidOffsetX = tiltX * 18f
    val fluidOffsetY = tiltY * 18f

    // Layer 1 (Holographic Cyber Grid): medium shift
    val gridOffsetX = tiltX * 30f
    val gridOffsetY = tiltY * 30f

    // Layer 2 (3D Cybernetic Core Icon): intense shift & 3D rotation
    val coreOffsetX = tiltX * 48f
    val coreOffsetY = tiltY * 48f
    val coreRotationX = -tiltY * 22f
    val coreRotationY = tiltX * 26f

    // Animated fluid pulse waves
    val waveTransition = rememberInfiniteTransition(label = "cyber_fluid_wave")
    val fluidPhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fluid_phase"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onOpenAiChat() }
            .testTag("gyroscopic_cyber_chat_card"),
        shape = RoundedCornerShape(22.dp),
        color = CyberDarkVoid,
        border = androidx.compose.foundation.BorderStroke(
            1.8.dp,
            Brush.linearGradient(
                listOf(
                    CyberElectricBlue.copy(alpha = 0.9f),
                    CyberNeonPurple.copy(alpha = 0.85f),
                    CyberHotPink.copy(alpha = 0.75f),
                    CyberElectricCyan.copy(alpha = 0.9f)
                ),
                start = Offset(gridOffsetX, gridOffsetY),
                end = Offset(gridOffsetX + 400f, gridOffsetY + 300f)
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            // ==============================================================
            // LAYER 0: GLOWING 3D NEON FLUID BACKGROUND (PARALLAX 0.4X)
            // ==============================================================
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        translationX = fluidOffsetX
                        translationY = fluidOffsetY
                    }
            ) {
                val w = size.width
                val h = size.height

                // Deep Cyber Void Radial Gradient
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CyberDeepViolet.copy(alpha = 0.35f),
                            Color(0xFF14082B),
                            CyberDarkVoid
                        ),
                        center = Offset(w * 0.5f + fluidOffsetX, h * 0.5f + fluidOffsetY),
                        radius = w * 0.8f
                    )
                )

                // Neon Purple Fluid Wave Current
                val purpleWave = Path().apply {
                    val base = h * 0.55f
                    moveTo(-50f, base)
                    var x = -50f
                    val step = 14f
                    while (x <= w + 50f) {
                        val norm = x / w
                        val wave = sin((norm * 3.5 * PI + fluidPhase).toDouble()).toFloat() * 16f
                        val wave2 = cos((norm * 2.0 * PI + fluidPhase * 0.8).toDouble()).toFloat() * 10f
                        lineTo(x, base + wave + wave2 + fluidOffsetY * 0.5f)
                        x += step
                    }
                    lineTo(w + 50f, h + 50f)
                    lineTo(-50f, h + 50f)
                    close()
                }

                drawPath(
                    path = purpleWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            CyberNeonPurple.copy(alpha = 0.38f + shake * 0.3f),
                            CyberDeepViolet.copy(alpha = 0.20f),
                            Color.Transparent
                        )
                    )
                )

                // Electric Blue Counter-Current Wave
                val blueWave = Path().apply {
                    val base = h * 0.65f
                    moveTo(-50f, base)
                    var x = -50f
                    val step = 14f
                    while (x <= w + 50f) {
                        val norm = x / w
                        val wave = cos((norm * 3.0 * PI + fluidPhase * 1.2).toDouble()).toFloat() * 14f
                        val wave2 = sin((norm * 1.6 * PI - fluidPhase).toDouble()).toFloat() * 8f
                        lineTo(x, base + wave + wave2 - fluidOffsetY * 0.4f)
                        x += step
                    }
                    lineTo(w + 50f, h + 50f)
                    lineTo(-50f, h + 50f)
                    close()
                }

                drawPath(
                    path = blueWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            CyberElectricBlue.copy(alpha = 0.32f + shake * 0.3f),
                            CyberElectricCyan.copy(alpha = 0.15f),
                            Color.Transparent
                        )
                    )
                )

                // Glowing Liquid Crest Streamline
                drawPath(
                    path = purpleWave,
                    brush = Brush.horizontalGradient(
                        listOf(CyberElectricBlue, CyberNeonPurple, CyberHotPink, CyberElectricBlue)
                    ),
                    style = Stroke(width = 2.2f)
                )
            }

            // ==============================================================
            // LAYER 1: HOLOGRAPHIC CYBER GRID & DIGITAL MATRIX (PARALLAX 0.8X)
            // ==============================================================
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        translationX = gridOffsetX
                        translationY = gridOffsetY
                    }
            ) {
                val w = size.width
                val h = size.height
                val gridSpacing = 26.dp.toPx()

                // Perspective grid lines
                var x = 0f
                while (x <= w) {
                    drawLine(
                        color = CyberElectricBlue.copy(alpha = 0.08f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f
                    )
                    x += gridSpacing
                }

                var y = 0f
                while (y <= h) {
                    drawLine(
                        color = CyberNeonPurple.copy(alpha = 0.07f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                    y += gridSpacing
                }

                // Shake energy burst rings
                if (shake > 0.05f) {
                    val ringRadius = shake * (w * 0.45f)
                    drawCircle(
                        color = CyberHotPink.copy(alpha = shake * 0.8f),
                        radius = ringRadius,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = CyberElectricBlue.copy(alpha = shake * 0.6f),
                        radius = ringRadius * 0.65f,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            // ==============================================================
            // LAYER 2: DANGEROUS 3D CYBERNETIC CHAT CORE (PARALLAX 1.6X + 3D TILT)
            // ==============================================================
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left Column: Interactive Cybernetic Readout
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            translationX = tiltX * 12f
                            translationY = tiltY * 12f
                        },
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CyberNeonPurple.copy(alpha = 0.35f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CyberNeonPurple)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (gyroState.isSensorActive) Color(0xFF00FF87) else CyberElectricBlue)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (gyroState.isSensorActive) "GYRO 3D LIVE" else "3D MOTION READY",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CyberElectricBlue.copy(alpha = 0.25f),
                            border = androidx.compose.foundation.BorderStroke(0.8.dp, CyberElectricBlue)
                        ) {
                            Text(
                                text = "PARALLAX V-SYNC",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberElectricBlue,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "3D Cybernetic Chat Core",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 0.5.sp
                    )

                    Text(
                        text = "Hardware Gyroscope & Accelerometer Parallax Depth • Tilt mobile to rotate 3D core in deep space.",
                        fontSize = 10.5.sp,
                        color = Color(0xFFC7CDDE),
                        lineHeight = 14.sp
                    )

                    // Real-time Tilt Coordinate HUD
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0x35002030),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, CyberElectricCyan.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ScreenRotation,
                                contentDescription = null,
                                tint = CyberElectricBlue,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val degX = (tiltX * 30f).toInt()
                            val degY = (tiltY * 30f).toInt()
                            Text(
                                text = "Tilt X: ${if (degX >= 0) "+$degX" else "$degX"}° | Tilt Y: ${if (degY >= 0) "+$degY" else "$degY"}°",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CyberElectricCyan
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                // Right Column: The 3D Cybernetic Chat Core Icon with 3D Depth Perception
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .graphicsLayer {
                            translationX = coreOffsetX
                            translationY = coreOffsetY
                            rotationX = coreRotationX
                            rotationY = coreRotationY
                            cameraDistance = 14f * density
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Radiant Holographic Ambient Halo
                    Box(
                        modifier = Modifier
                            .size(105.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.sweepGradient(
                                    listOf(
                                        CyberElectricBlue.copy(alpha = 0.85f),
                                        CyberNeonPurple.copy(alpha = 0.85f),
                                        CyberHotPink.copy(alpha = 0.70f),
                                        CyberElectricCyan.copy(alpha = 0.85f),
                                        CyberElectricBlue.copy(alpha = 0.85f)
                                    )
                                )
                            )
                            .padding(2.5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(Color.Black)
                        )
                    }

                    // 3D Cybernetic Core Artwork Image
                    Image(
                        painter = painterResource(id = R.drawable.img_cyber_chat_icon_1791127796011),
                        contentDescription = "3D Cybernetic Chat Core",
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                        contentScale = ContentScale.Crop
                    )

                    // 3D Glass Specular Reflection Highlight
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.35f),
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.12f)
                                    ),
                                    start = Offset(coreOffsetX * 2f, 0f),
                                    end = Offset(coreOffsetX * 2f + 100f, 100f)
                                )
                            )
                    )

                    // Holographic Orbital Tag
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp),
                        shape = CircleShape,
                        color = Color(0xFF00FF87),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.Black)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Active Core",
                            tint = Color.Black,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(12.dp)
                        )
                    }
                }
            }
        }
    }
}
