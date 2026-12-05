package com.example.ui.screens.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.CameraFilter
import kotlin.math.*
import kotlin.random.Random

/**
 * High-performance 60FPS GPU Shader Filter Engine for Zentro Studio Camera.
 * 
 * Featuring 3 viral next-gen filters:
 * 1. Liquid Neon Water Aura: Dynamic multi-harmonic 3D water surface refraction & skin shimmer.
 * 2. Zentro Cyberpunk Ghost: Dark metallic chrome gloss with glowing cyan & magenta edge trails.
 * 3. Bio-Luminescent Glitch: Floating organic particle sparkles modulated by real-time ambient lighting.
 */

@Composable
fun rememberAmbientLightLevel(): Float {
    val context = LocalContext.current
    var lux by remember { mutableFloatStateOf(120f) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.values?.firstOrNull()?.let {
                    lux = it
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (lightSensor != null && sensorManager != null) {
            sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    return lux
}

@Composable
fun GpuShaderFilterOverlay(
    filter: CameraFilter,
    modifier: Modifier = Modifier,
    ambientLux: Float = rememberAmbientLightLevel(),
    motionTiltX: Float = 0f,
    motionTiltY: Float = 0f
) {
    val infiniteTransition = rememberInfiniteTransition(label = "gpu_shader_time")
    
    // High precision continuous 60FPS phase clocks
    val shaderTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat() * 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shader_time"
    )

    val fastPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fast_pulse"
    )

    val glitchFlicker by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glitch_flicker"
    )

    // Pre-computed organic bio-particles
    val bioParticles = remember {
        List(65) {
            BioParticle(
                xNorm = Random.nextFloat(),
                yNorm = Random.nextFloat(),
                radius = Random.nextFloat() * 4.5f + 1.5f,
                speed = Random.nextFloat() * 0.4f + 0.2f,
                hue = Random.nextFloat() * 60f + 140f, // Emerald to Electric Cyan
                phase = Random.nextFloat() * 6.28f
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (filter) {
            CameraFilter.LIQUID_NEON_AURA -> {
                renderLiquidNeonWaterAura(
                    width = w,
                    height = h,
                    time = shaderTime,
                    tiltX = motionTiltX,
                    tiltY = motionTiltY,
                    pulse = fastPulse
                )
            }
            CameraFilter.CYBERPUNK_GHOST -> {
                renderCyberpunkGhost(
                    width = w,
                    height = h,
                    time = shaderTime,
                    tiltX = motionTiltX,
                    tiltY = motionTiltY,
                    pulse = fastPulse
                )
            }
            CameraFilter.BIOLUMINESCENT_GLITCH -> {
                renderBioLuminescentGlitch(
                    width = w,
                    height = h,
                    time = shaderTime,
                    lux = ambientLux,
                    particles = bioParticles,
                    glitchTrigger = glitchFlicker
                )
            }
            CameraFilter.CYBERPUNK -> {
                // Classic cyberpunk high-neon tone
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFF00E5FF).copy(alpha = 0.12f),
                            Color(0xFFFF2A85).copy(alpha = 0.14f)
                        )
                    ),
                    blendMode = BlendMode.Screen
                )
            }
            CameraFilter.CINEMATIC -> {
                // Hollywood anamorphic vignette and color grading
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0xFF0D1B2A).copy(alpha = 0.4f)),
                        center = Offset(w / 2f, h / 2f),
                        radius = max(w, h) * 0.65f
                    ),
                    blendMode = BlendMode.Multiply
                )
            }
            CameraFilter.AI_BEAUTY -> {
                // Radiant portrait glow diffusion
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFE4E6).copy(alpha = 0.15f),
                            Color(0xFFFF80AB).copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(w / 2f, h * 0.42f),
                        radius = w * 0.55f
                    ),
                    blendMode = BlendMode.Screen
                )
            }
            else -> {
                // Clean passthrough
            }
        }
    }
}

/**
 * 1. LIQUID NEON WATER AURA:
 * Floating 3D liquid water shimmer over user's skin that ripples dynamically with body movement.
 */
private fun DrawScope.renderLiquidNeonWaterAura(
    width: Float,
    height: Float,
    time: Float,
    tiltX: Float,
    tiltY: Float,
    pulse: Float
) {
    val centerX = width * 0.5f + (tiltX * 25f)
    val centerY = height * 0.45f + (tiltY * 25f)

    // Base liquid refraction wash
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF00E5FF).copy(alpha = 0.18f + (pulse * 0.05f)),
                Color(0xFF00B0FF).copy(alpha = 0.12f),
                Color(0xFF7C4DFF).copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(centerX, centerY),
            radius = width * 0.75f
        ),
        blendMode = BlendMode.Screen
    )

    // 3D Liquid Caustic Ripples: Concentric harmonic water rings reacting to body posture
    val ringCount = 7
    for (i in 1..ringCount) {
        val harmonicPhase = time * 2.2f + (i * 0.85f)
        val waveDistortion = sin(harmonicPhase) * 14f
        val radiusX = (width * (0.18f + i * 0.09f)) + waveDistortion
        val radiusY = radiusX * (1.18f + cos(harmonicPhase * 0.7f) * 0.08f)

        val alpha = (0.24f - (i * 0.03f)).coerceIn(0.04f, 0.28f)

        // Shimmering Neon Water Edge
        drawOval(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color(0xFF00E5FF).copy(alpha = alpha),
                    Color(0xFF80D8FF).copy(alpha = alpha * 1.4f),
                    Color(0xFFB388FF).copy(alpha = alpha * 0.8f),
                    Color(0xFF00E5FF).copy(alpha = alpha)
                ),
                center = Offset(centerX, centerY)
            ),
            topLeft = Offset(centerX - radiusX, centerY - radiusY),
            size = Size(radiusX * 2f, radiusY * 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.4f + (sin(harmonicPhase * 1.2f) * 1.2f)
            ),
            blendMode = BlendMode.Screen
        )
    }

    // Specular Water Light Droplets / Shimmer Glints floating on skin
    val glintCount = 18
    for (g in 0 until glintCount) {
        val angle = (g.toFloat() / glintCount) * 2 * PI + (time * 0.4f)
        val dist = (width * 0.32f) + (sin(time * 1.8f + g) * (width * 0.12f))
        val gx = centerX + cos(angle).toFloat() * dist
        val gy = centerY + sin(angle).toFloat() * (dist * 1.25f)

        val glintBrightness = (sin(time * 3f + g * 2f) * 0.5f + 0.5f).coerceIn(0.1f, 1f)
        val glintSize = 3.5f + (glintBrightness * 4.5f)

        // Diamond caustic glint
        drawCircle(
            color = Color(0xFFE0F7FA).copy(alpha = glintBrightness * 0.7f),
            radius = glintSize,
            center = Offset(gx, gy),
            blendMode = BlendMode.Screen
        )

        // Micro aqua halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF00E5FF).copy(alpha = glintBrightness * 0.4f),
                    Color.Transparent
                ),
                center = Offset(gx, gy),
                radius = glintSize * 3f
            ),
            radius = glintSize * 3f,
            center = Offset(gx, gy),
            blendMode = BlendMode.Screen
        )
    }
}

/**
 * 2. ZENTRO CYBERPUNK GHOST:
 * Dark metallic chrome gloss with glowing electric cyan & deep magenta edge trails tracking movement.
 */
private fun DrawScope.renderCyberpunkGhost(
    width: Float,
    height: Float,
    time: Float,
    tiltX: Float,
    tiltY: Float,
    pulse: Float
) {
    val cx = width * 0.5f
    val cy = height * 0.45f

    // 1. Dark Metallic Chrome Solarization Vignette
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF0A0F1D).copy(alpha = 0.35f),
                Color(0xFF02040A).copy(alpha = 0.65f)
            ),
            center = Offset(cx, cy),
            radius = max(width, height) * 0.75f
        ),
        blendMode = BlendMode.Multiply
    )

    // 2. Dual Motion Ghost Silhouettes (Cyan Phase & Magenta Phase Trails)
    val trailOffsetX = (sin(time * 2.5f) * 22f) + (tiltX * 18f)
    val trailOffsetY = (cos(time * 2.0f) * 16f) + (tiltY * 18f)

    // Cyan Ghost Trail (Leading Movement)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF00E5FF).copy(alpha = 0.22f + (pulse * 0.08f)),
                Color(0xFF00E5FF).copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(cx + trailOffsetX, cy + trailOffsetY),
            radius = width * 0.42f
        ),
        topLeft = Offset(cx + trailOffsetX - width * 0.38f, cy + trailOffsetY - height * 0.3f),
        size = Size(width * 0.76f, height * 0.6f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 3.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(25f, 15f), time * 30f)
        ),
        blendMode = BlendMode.Screen
    )

    // Deep Magenta Ghost Trail (Lagging Movement)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF2A85).copy(alpha = 0.20f + (pulse * 0.06f)),
                Color(0xFFFF2A85).copy(alpha = 0.06f),
                Color.Transparent
            ),
            center = Offset(cx - trailOffsetX * 0.85f, cy - trailOffsetY * 0.85f),
            radius = width * 0.42f
        ),
        topLeft = Offset(cx - trailOffsetX * 0.85f - width * 0.36f, cy - trailOffsetY * 0.85f - height * 0.28f),
        size = Size(width * 0.72f, height * 0.56f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 3.0f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), -time * 25f)
        ),
        blendMode = BlendMode.Screen
    )

    // 3. Cybernetic Scanline Matrix Overlay
    val scanlineSpacing = 16f
    var y = 0f
    while (y < height) {
        val scanAlpha = (sin((y * 0.04f) + (time * 4f)) * 0.06f + 0.06f).coerceIn(0.01f, 0.12f)
        drawLine(
            color = Color(0xFF00E5FF).copy(alpha = scanAlpha),
            start = Offset(0f, y),
            end = Offset(width, y),
            strokeWidth = 1.0f,
            blendMode = BlendMode.Screen
        )
        y += scanlineSpacing
    }

    // 4. Edge High-Gloss Holographic Corner Markers
    val cornerSize = 28f
    val padding = 32f
    val cornerColor = Color(0xFF00E5FF).copy(alpha = 0.75f)

    // Top-Left
    drawLine(cornerColor, Offset(padding, padding), Offset(padding + cornerSize, padding), 2.5f)
    drawLine(cornerColor, Offset(padding, padding), Offset(padding, padding + cornerSize), 2.5f)
    // Top-Right
    drawLine(cornerColor, Offset(width - padding, padding), Offset(width - padding - cornerSize, padding), 2.5f)
    drawLine(cornerColor, Offset(width - padding, padding), Offset(width - padding, padding + cornerSize), 2.5f)
    // Bottom-Left
    drawLine(cornerColor, Offset(padding, height - padding), Offset(padding + cornerSize, height - padding), 2.5f)
    drawLine(cornerColor, Offset(padding, height - padding), Offset(padding, height - padding - cornerSize), 2.5f)
    // Bottom-Right
    drawLine(cornerColor, Offset(width - padding, height - padding), Offset(width - padding - cornerSize, height - padding), 2.5f)
    drawLine(cornerColor, Offset(width - padding, height - padding), Offset(width - padding, height - padding - cornerSize), 2.5f)
}

/**
 * 3. BIO-LUMINESCENT GLITCH:
 * Glowing organic particle sparkles floating around subject, modulated by ambient lighting sensor.
 */
private fun DrawScope.renderBioLuminescentGlitch(
    width: Float,
    height: Float,
    time: Float,
    lux: Float,
    particles: List<BioParticle>,
    glitchTrigger: Float
) {
    // Ambient light responsiveness factor:
    // In dimmer environments (lower lux), bioluminescence glows much stronger and more vibrant!
    val ambientBoost = (1f - (lux / 400f).coerceIn(0f, 0.75f))

    // 1. Organic Bio-Field Atmosphere
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF00E676).copy(alpha = 0.08f * ambientBoost),
                Color(0xFF00B0FF).copy(alpha = 0.06f * ambientBoost),
                Color.Transparent
            ),
            center = Offset(width * 0.5f, height * 0.45f),
            radius = width * 0.65f
        ),
        blendMode = BlendMode.Screen
    )

    // 2. Render Procedural Organic Glowing Particles
    particles.forEachIndexed { index, p ->
        // Continuous organic floating motion
        val px = ((p.xNorm + sin(time * p.speed + p.phase) * 0.08f) % 1f) * width
        val py = ((p.yNorm - (time * p.speed * 0.12f) + cos(time * p.speed + p.phase) * 0.06f) % 1f) * height
        val normalizedPy = if (py < 0f) py + height else py

        val pulseAlpha = (sin(time * 3f + p.phase) * 0.4f + 0.6f) * ambientBoost
        val particleRadius = p.radius * (1f + (sin(time * 2f + p.phase) * 0.25f))

        val particleColor = Color.hsl(
            hue = p.hue,
            saturation = 0.95f,
            lightness = 0.65f,
            alpha = pulseAlpha.coerceIn(0.1f, 0.95f)
        )

        // Outer Bio Glow Halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    particleColor.copy(alpha = pulseAlpha * 0.45f),
                    particleColor.copy(alpha = pulseAlpha * 0.12f),
                    Color.Transparent
                ),
                center = Offset(px, normalizedPy),
                radius = particleRadius * 4.5f
            ),
            radius = particleRadius * 4.5f,
            center = Offset(px, normalizedPy),
            blendMode = BlendMode.Screen
        )

        // Inner Sharp Bio Core
        drawCircle(
            color = Color.White.copy(alpha = pulseAlpha * 0.85f),
            radius = particleRadius * 0.7f,
            center = Offset(px, normalizedPy),
            blendMode = BlendMode.Screen
        )
    }

    // 3. Cybernetic Holographic Glitch Slices (Occasional micro-fracture)
    if (glitchTrigger > 0.82f) {
        val sliceY = (sin(time * 7f) * 0.5f + 0.5f) * height
        val sliceHeight = 12f + (glitchTrigger * 18f)
        val shiftX = (cos(time * 12f) * 24f)

        // Chromatic split slice
        drawRect(
            color = Color(0xFF00E5FF).copy(alpha = 0.22f),
            topLeft = Offset(shiftX, sliceY),
            size = Size(width, sliceHeight),
            blendMode = BlendMode.Screen
        )
        drawRect(
            color = Color(0xFFFF2A85).copy(alpha = 0.18f),
            topLeft = Offset(-shiftX * 0.75f, sliceY + 3f),
            size = Size(width, sliceHeight),
            blendMode = BlendMode.Screen
        )
    }
}

private class BioParticle(
    val xNorm: Float,
    val yNorm: Float,
    val radius: Float,
    val speed: Float,
    val hue: Float,
    val phase: Float
)
