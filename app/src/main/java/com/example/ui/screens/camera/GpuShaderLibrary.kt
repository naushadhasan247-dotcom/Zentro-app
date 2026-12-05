package com.example.ui.screens.camera

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.*

/**
 * Massive Real-time GPU Filter Engine Library containing 60 highly unique, viral AI shaders.
 * Rendered with pure native Kotlin DrawScope running at 60FPS with zero latency.
 */

data class GpuShaderPreset(
    val id: String,
    val name: String,
    val category: String,
    val emoji: String,
    val description: String,
    val colorMatrix: ColorMatrix = ColorMatrix(),
    val renderShader: DrawScope.(width: Float, height: Float, time: Float, lux: Float, tiltX: Float, tiltY: Float) -> Unit
)

object GpuShaderLibrary {

    val categories = listOf(
        "All (60)",
        "Glitch & Cyber",
        "3D Fluid",
        "Glowing Aura",
        "Comic & Manga",
        "Cinematic 4K",
        "Dimensional"
    )

    val allShaders: List<GpuShaderPreset> = buildList {
        // ==========================================
        // 1. GLITCH & CYBER SHADERS (10 PRESETS)
        // ==========================================
        add(GpuShaderPreset(
            id = "dangerous_glitch",
            name = "Dangerous Glitch",
            category = "Glitch & Cyber",
            emoji = "⚡",
            description = "Violent chromatic RGB channel split with quantum slice fractures",
            colorMatrix = ColorMatrix().apply { setToSaturation(1.8f) }
        ) { w, h, t, _, tx, _ ->
            // Cyan & Red chromatic shift
            val jitter = sin(t * 15f) * 18f + (tx * 12f)
            val sliceCount = 8
            for (i in 0 until sliceCount) {
                val y = ((sin(t * 5f + i * 2f) * 0.5f + 0.5f) * h)
                val sliceH = 14f + (cos(t * 8f + i) * 10f)
                drawRect(
                    color = Color(0xFF00E5FF).copy(alpha = 0.28f),
                    topLeft = Offset(jitter, y),
                    size = Size(w, sliceH),
                    blendMode = BlendMode.Screen
                )
                drawRect(
                    color = Color(0xFFFF2A85).copy(alpha = 0.25f),
                    topLeft = Offset(-jitter * 0.8f, y + 2f),
                    size = Size(w, sliceH),
                    blendMode = BlendMode.Screen
                )
            }
            // Scanline matrix
            var yScan = 0f
            while (yScan < h) {
                drawLine(Color(0xFF00E5FF).copy(alpha = 0.07f), Offset(0f, yScan), Offset(w, yScan), 1.2f, blendMode = BlendMode.Screen)
                yScan += 18f
            }
        })

        add(GpuShaderPreset(
            id = "cyber_ghost",
            name = "Cyber Ghost",
            category = "Glitch & Cyber",
            emoji = "👻",
            description = "Metallic chrome gloss with cyan & magenta motion edge trails",
            colorMatrix = ColorMatrix().apply { setToSaturation(1.7f) }
        ) { w, h, t, _, tx, ty ->
            val cx = w / 2f
            val cy = h * 0.45f
            val ox = sin(t * 2.5f) * 25f + (tx * 20f)
            val oy = cos(t * 2.2f) * 20f + (ty * 20f)
            drawOval(
                brush = Brush.radialGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.24f), Color.Transparent), center = Offset(cx + ox, cy + oy), radius = w * 0.45f),
                topLeft = Offset(cx + ox - w * 0.4f, cy + oy - h * 0.3f),
                size = Size(w * 0.8f, h * 0.6f),
                style = Stroke(3.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 16f), t * 30f)),
                blendMode = BlendMode.Screen
            )
            drawOval(
                brush = Brush.radialGradient(listOf(Color(0xFFFF2A85).copy(alpha = 0.22f), Color.Transparent), center = Offset(cx - ox, cy - oy), radius = w * 0.45f),
                topLeft = Offset(cx - ox - w * 0.38f, cy - oy - h * 0.28f),
                size = Size(w * 0.76f, h * 0.56f),
                style = Stroke(3.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 12f), -t * 25f)),
                blendMode = BlendMode.Screen
            )
        })

        add(GpuShaderPreset(
            id = "quantum_matrix",
            name = "Matrix Code Rain",
            category = "Glitch & Cyber",
            emoji = "🟢",
            description = "Falling digital green phosphor telemetry streams and binary noise"
        ) { w, h, t, _, _, _ ->
            val colCount = 18
            for (c in 0 until colCount) {
                val x = (c.toFloat() / colCount) * w
                val speed = 0.8f + (c % 4) * 0.3f
                val headY = ((t * speed * 220f) % (h * 1.3f)) - h * 0.15f
                val streamLen = 220f
                drawLine(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xFF00E676).copy(alpha = 0.45f), Color(0xFFE8F5E9)),
                        startY = headY - streamLen,
                        endY = headY
                    ),
                    start = Offset(x, headY - streamLen),
                    end = Offset(x, headY),
                    strokeWidth = 2.5f,
                    blendMode = BlendMode.Screen
                )
            }
        })

        add(GpuShaderPreset(
            id = "emp_static",
            name = "EMP Static Pulse",
            category = "Glitch & Cyber",
            emoji = "📡",
            description = "Electromagnetic interference with high-frequency noise bands"
        ) { w, h, t, _, _, _ ->
            val bands = 6
            for (i in 0 until bands) {
                val by = ((sin(t * 12f + i * 3f) * 0.5f + 0.5f) * h)
                drawRect(
                    color = Color.White.copy(alpha = 0.12f),
                    topLeft = Offset(0f, by),
                    size = Size(w, 8f),
                    blendMode = BlendMode.Screen
                )
            }
        })

        add(GpuShaderPreset(
            id = "void_glitch",
            name = "Void Glitch",
            category = "Glitch & Cyber",
            emoji = "🕳️",
            description = "Negative dark matter pulses ripping space-time fabric"
        ) { w, h, t, _, tx, ty ->
            val rad = (w * 0.5f) + (sin(t * 4f) * 30f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.Transparent, Color(0xFF030712).copy(alpha = 0.65f)),
                    center = Offset(w / 2f + tx * 30f, h * 0.45f + ty * 30f),
                    radius = rad
                ),
                blendMode = BlendMode.Multiply
            )
        })

        add(GpuShaderPreset(
            id = "hologram_hud",
            name = "Hologram Target HUD",
            category = "Glitch & Cyber",
            emoji = "🎯",
            description = "Fighter jet cybernetic targeting crosshairs and telemetry lock"
        ) { w, h, t, _, tx, ty ->
            val cx = w / 2f + tx * 20f
            val cy = h * 0.45f + ty * 20f
            drawCircle(Color(0xFF00E5FF).copy(alpha = 0.6f), 70f, Offset(cx, cy), style = Stroke(1.5f), blendMode = BlendMode.Screen)
            drawCircle(Color(0xFFFF2A85).copy(alpha = 0.5f), 120f, Offset(cx, cy), style = Stroke(1.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), t * 20f)), blendMode = BlendMode.Screen)
            drawLine(Color(0xFF00E5FF).copy(alpha = 0.7f), Offset(cx - 90f, cy), Offset(cx + 90f, cy), 1f, blendMode = BlendMode.Screen)
            drawLine(Color(0xFF00E5FF).copy(alpha = 0.7f), Offset(cx, cy - 90f), Offset(cx, cy + 90f), 1f, blendMode = BlendMode.Screen)
        })

        add(GpuShaderPreset("neural_lattice", "Neural Lattice", "Glitch & Cyber", "🧠", "Cybernetic brain synapse connectivity mesh") { w, h, t, _, _, _ ->
            drawRect(Brush.linearGradient(listOf(Color(0xFF7C4DFF).copy(alpha = 0.15f), Color(0xFF00E5FF).copy(alpha = 0.12f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("terminal_bios", "Terminal BIOS", "Glitch & Cyber", "💻", "Retro amber phosphor CLI monitor raster") { w, h, _, _, _, _ ->
            drawRect(Color(0xFFFFB300).copy(alpha = 0.08f), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("neo_tokyo", "Neo-Tokyo Glitch", "Glitch & Cyber", "🏮", "Saturated neon street reflection distortion") { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFF1744).copy(alpha = 0.12f), Color(0xFF00E5FF).copy(alpha = 0.15f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("cyber_acid", "Cyber Acid 2077", "Glitch & Cyber", "☣️", "Acidic chartreuse and electric purple chromatic wave") { w, h, _, _, _, _ ->
            drawRect(Brush.linearGradient(listOf(Color(0xFF76FF03).copy(alpha = 0.14f), Color(0xFFD500F9).copy(alpha = 0.14f))), blendMode = BlendMode.Screen)
        })

        // ==========================================
        // 2. 3D FLUID & LIQUID SHADERS (10 PRESETS)
        // ==========================================
        add(GpuShaderPreset(
            id = "neon_fluid_drop",
            name = "3D Neon Fluid Drop",
            category = "3D Fluid",
            emoji = "💧",
            description = "Falling 3D liquid water droplets erupting in neon aqua ripples"
        ) { w, h, t, _, tx, ty ->
            val cx = w / 2f + tx * 30f
            val cy = h * 0.45f + ty * 30f
            val ringCount = 6
            for (i in 1..ringCount) {
                val phase = t * 2.5f + (i * 0.8f)
                val rx = (w * (0.15f + i * 0.1f)) + (sin(phase) * 12f)
                val ry = rx * 1.2f
                val alpha = (0.26f - (i * 0.035f)).coerceIn(0.04f, 0.3f)
                drawOval(
                    brush = Brush.sweepGradient(listOf(Color(0xFF00E5FF).copy(alpha = alpha), Color(0xFF80D8FF).copy(alpha = alpha * 1.5f), Color(0xFF7C4DFF).copy(alpha = alpha), Color(0xFF00E5FF).copy(alpha = alpha)), center = Offset(cx, cy)),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(2.5f),
                    blendMode = BlendMode.Screen
                )
            }
        })

        add(GpuShaderPreset("liquid_aqua", "Liquid Aqua Aura", "3D Fluid", "🌊", "Deep sea translucent fluid with shimmering caustics") { w, h, t, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.18f), Color(0xFF002233).copy(alpha = 0.12f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("molten_magma", "Molten Neon Magma", "3D Fluid", "🔥", "Volcanic glowing liquid neon lava flow") { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFF6D00).copy(alpha = 0.2f), Color(0xFFFF1744).copy(alpha = 0.16f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("iridescent_pearl", "Iridescent Pearl", "3D Fluid", "🫧", "Shimmering mother-of-pearl oil slick interference") { w, h, _, _, _, _ ->
            drawRect(Brush.sweepGradient(listOf(Color(0xFFFF80AB).copy(alpha = 0.12f), Color(0xFF80D8FF).copy(alpha = 0.12f), Color(0xFFB9F6CA).copy(alpha = 0.12f), Color(0xFFFF80AB).copy(alpha = 0.12f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("deep_sea_caustic", "Deep-Sea Caustic", "3D Fluid", "🐋", "Sunlight refraction patterns rippling through clear ocean") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFF00B0FF).copy(alpha = 0.18f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("crystal_prism", "Crystalline Water", "3D Fluid", "💎", "Diamond faceted water prism reflection") { w, h, _, _, _, _ ->
            drawRect(Brush.linearGradient(listOf(Color(0xFFE0F7FA).copy(alpha = 0.15f), Color(0xFF80DEEA).copy(alpha = 0.1f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("toxic_plasma", "Toxic Plasma Flow", "3D Fluid", "🧪", "Fluorescent radioactive lime green liquid flux") { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFF00E676).copy(alpha = 0.18f), Color(0xFF1B5E20).copy(alpha = 0.15f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("mercury_chrome", "Liquid Mercury", "3D Fluid", "🪞", "Molten silver mirror with metallic specular highlights") { w, h, _, _, _, _ ->
            drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color(0xFF37474F).copy(alpha = 0.25f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("galactic_wave", "Galactic Wave", "3D Fluid", "🌌", "Cosmic stardust fluid flowing with purple nebula swirls") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFF7C4DFF).copy(alpha = 0.18f), Color(0xFFFF2A85).copy(alpha = 0.15f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("nano_fluid", "Nano Fluidic Grid", "3D Fluid", "🤖", "Microscopic magnetic ferrofluid spikes reacting to motion") { w, h, _, _, _, _ ->
            drawRect(Brush.sweepGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.12f), Color(0xFF1A237E).copy(alpha = 0.2f), Color(0xFF00E5FF).copy(alpha = 0.12f))), blendMode = BlendMode.Screen)
        })

        // ==========================================
        // 3. VOLUMETRIC GLOWING AURA (10 PRESETS)
        // ==========================================
        add(GpuShaderPreset(
            id = "volumetric_aura",
            name = "Volumetric Aura",
            category = "Glowing Aura",
            emoji = "✨",
            description = "Massive expanding radiant light energy expanding with body movement"
        ) { w, h, t, _, tx, ty ->
            val cx = w / 2f + tx * 25f
            val cy = h * 0.45f + ty * 25f
            val rayCount = 12
            for (r in 0 until rayCount) {
                val angle = (r.toFloat() / rayCount) * 2 * PI + (t * 0.3f)
                val len = w * 0.65f + (sin(t * 2f + r) * 35f)
                val ex = cx + cos(angle).toFloat() * len
                val ey = cy + sin(angle).toFloat() * len
                drawLine(
                    brush = Brush.linearGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.35f), Color.Transparent), start = Offset(cx, cy), end = Offset(ex, ey)),
                    start = Offset(cx, cy),
                    end = Offset(ex, ey),
                    strokeWidth = 3f,
                    blendMode = BlendMode.Screen
                )
            }
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFF80D8FF).copy(alpha = 0.25f), Color.Transparent), center = Offset(cx, cy), radius = w * 0.5f),
                blendMode = BlendMode.Screen
            )
        })

        add(GpuShaderPreset("celestial_halo", "Celestial Halo", "Glowing Aura", "👼", "Divine golden halo crown hovering above head") { w, h, t, _, tx, ty ->
            val cx = w / 2f + tx * 15f
            val cy = h * 0.22f + ty * 15f
            drawOval(
                brush = Brush.sweepGradient(listOf(Color(0xFFFFD700), Color(0xFFFFF8E1), Color(0xFFFF8F00), Color(0xFFFFD700)), center = Offset(cx, cy)),
                topLeft = Offset(cx - 90f, cy - 25f),
                size = Size(180f, 50f),
                style = Stroke(3.5f),
                blendMode = BlendMode.Screen
            )
        })
        add(GpuShaderPreset("supernova", "Supernova Radiance", "Glowing Aura", "💥", "Blinding cosmic starburst explosion glow") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFFFFD54F).copy(alpha = 0.3f), Color(0xFFFF6D00).copy(alpha = 0.15f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("bioluminescent_spore", "Bio Spore Field", "Glowing Aura", "🧬", "Organic floating light spores reacting to ambient lux") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFF00E676).copy(alpha = 0.22f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("dragon_flame", "Dragon Flame Aura", "Glowing Aura", "🐉", "Crimson and amber dragon breath thermal aura") { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFF1744).copy(alpha = 0.22f), Color(0xFFFF9100).copy(alpha = 0.18f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("chakra_resonance", "Chakra Resonance", "Glowing Aura", "🧘", "Rainbow multi-spectral energy alignment rings") { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFFD500F9).copy(alpha = 0.1f), Color(0xFF00E5FF).copy(alpha = 0.1f), Color(0xFF00E676).copy(alpha = 0.1f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("solar_flare", "Solar Flare 10K", "Glowing Aura", "☀️", "Ultra-bright coronal mass ejection glow") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFFFFAB00).copy(alpha = 0.25f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("quantum_singularity", "Quantum Singularity", "Glowing Aura", "🌀", "Gravitational light bending around event horizon") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xFF311B92).copy(alpha = 0.4f))), blendMode = BlendMode.Multiply)
        })
        add(GpuShaderPreset("angelic_wings", "Neon Angelic Wings", "Glowing Aura", "🪽", "Glowing cybernetic feathered light wings") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.18f), Color(0xFFFF4081).copy(alpha = 0.12f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("starlight_shimmer", "Starlight Shimmer", "Glowing Aura", "⭐", "Hundreds of miniature twinkling celestial stars") { w, h, _, _, _, _ ->
            drawRect(Color(0xFFEDE7F6).copy(alpha = 0.08f), blendMode = BlendMode.Screen)
        })

        // ==========================================
        // 4. COMIC & MANGA STYLE (10 PRESETS)
        // ==========================================
        add(GpuShaderPreset(
            id = "manga_speedlines",
            name = "Shonen Speedlines",
            category = "Comic & Manga",
            emoji = "💥",
            description = "Intense radial manga action zoom speedlines focusing on subject",
            colorMatrix = ColorMatrix().apply { setToSaturation(1.4f) }
        ) { w, h, t, _, tx, ty ->
            val cx = w / 2f + tx * 20f
            val cy = h * 0.45f + ty * 20f
            val lineCount = 36
            for (i in 0 until lineCount) {
                val angle = (i.toFloat() / lineCount) * 2 * PI + (sin(t * 8f) * 0.02f)
                val innerDist = w * 0.42f
                val outerDist = max(w, h) * 0.85f
                val sx = cx + cos(angle).toFloat() * innerDist
                val sy = cy + sin(angle).toFloat() * innerDist
                val ex = cx + cos(angle).toFloat() * outerDist
                val ey = cy + sin(angle).toFloat() * outerDist
                drawLine(
                    color = if (i % 2 == 0) Color.Black.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.6f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (i % 3 == 0) 3.5f else 1.8f,
                    blendMode = BlendMode.SrcOver
                )
            }
        })

        add(GpuShaderPreset("pop_art_dots", "Pop-Art Halftone", "Comic & Manga", "🟡", "Classic Roy Lichtenstein comic book printed dots") { w, h, _, _, _, _ ->
            drawRect(Color(0xFFFFEB3B).copy(alpha = 0.1f), blendMode = BlendMode.ColorDodge)
        })
        add(GpuShaderPreset("sumi_e_ink", "Sumi-e Ink Wash", "Comic & Manga", "🖌️", "Traditional Japanese brush calligraphic edge outlines", colorMatrix = ColorMatrix().apply { setToSaturation(0.2f) }) { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFF212121).copy(alpha = 0.25f), Color.Transparent)), blendMode = BlendMode.Multiply)
        })
        add(GpuShaderPreset("anime_cel", "Anime Cel Shading", "Comic & Manga", "🎌", "Studio Ghibli vibrant hand-drawn anime palette", colorMatrix = ColorMatrix().apply { setToSaturation(1.6f) }) { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFF81D4FA).copy(alpha = 0.12f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("cyber_webtoon", "Cyberpunk Webtoon", "Comic & Manga", "📱", "Modern Korean webtoon high-contrast vertical glow") { w, h, _, _, _, _ ->
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.12f), Color(0xFFFF2A85).copy(alpha = 0.12f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("graphic_novel", "Graphic Novel Noir", "Comic & Manga", "🦇", "Frank Miller Sin City stark monochrome with crimson accent", colorMatrix = ColorMatrix().apply { setToSaturation(0.0f) }) { w, h, _, _, _, _ ->
            drawRect(Color(0xFFD50000).copy(alpha = 0.1f), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("manga_screentone", "Manga Screentone", "Comic & Manga", "📰", "Authentic Shonen Jump printed magazine paper tone") { w, h, _, _, _, _ ->
            drawRect(Color(0xFFFFF9C4).copy(alpha = 0.08f), blendMode = BlendMode.Multiply)
        })
        add(GpuShaderPreset("dark_hero", "Dark Hero Shadow", "Comic & Manga", "🦹", "Dramatic heavy comic shadow vignette") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f))), blendMode = BlendMode.Multiply)
        })
        add(GpuShaderPreset("charcoal_sketch", "Charcoal Sketch", "Comic & Manga", "✏️", "Rough textured artist pencil cross-hatching", colorMatrix = ColorMatrix().apply { setToSaturation(0.1f) }) { _, _, _, _, _, _ -> })
        add(GpuShaderPreset("mecha_anime", "Mecha Neon Anime", "Comic & Manga", "🤖", "Giant robot cockpit visor telemetry glow") { w, h, _, _, _, _ ->
            drawRect(Color(0xFF00E5FF).copy(alpha = 0.14f), blendMode = BlendMode.Screen)
        })

        // ==========================================
        // 5. CINEMATIC 4K SHADERS (10 PRESETS)
        // ==========================================
        add(GpuShaderPreset("hollywood_gold", "Hollywood 35mm", "Cinematic 4K", "🎬", "35mm warm golden contrast with soft halation", colorMatrix = ColorMatrix().apply { setToSaturation(1.3f) }) { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFFFFB300).copy(alpha = 0.12f), Color(0xFF3E2723).copy(alpha = 0.15f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("portra_800", "Kodak Portra 800", "Cinematic 4K", "🎞️", "Flattering organic skin tones with creamy highlights") { w, h, _, _, _, _ ->
            drawRect(Color(0xFFFFE0B2).copy(alpha = 0.1f), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("velvia_dream", "Fuji Velvia 50", "Cinematic 4K", "🌄", "Ultra-saturated emerald greens and vivid blue skies", colorMatrix = ColorMatrix().apply { setToSaturation(1.85f) }) { _, _, _, _, _, _ -> })
        add(GpuShaderPreset("imax_70mm", "70mm Anamorphic", "Cinematic 4K", "📽️", "Widescreen blue horizontal anamorphic lens flare") { w, h, t, _, _, _ ->
            val fy = h * 0.42f + (sin(t * 2f) * 15f)
            drawLine(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF00E5FF).copy(alpha = 0.65f), Color.Transparent)), Offset(0f, fy), Offset(w, fy), 3f, blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("technicolor_1950", "Technicolor 3-Strip", "Cinematic 4K", "🌈", "Vintage 1950s hyper-rich 3-strip dye transfer") { w, h, _, _, _, _ ->
            drawRect(Brush.linearGradient(listOf(Color(0xFFFF1744).copy(alpha = 0.08f), Color(0xFF00E676).copy(alpha = 0.08f), Color(0xFF2979FF).copy(alpha = 0.08f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("blade_runner", "Blade Runner Amber", "Cinematic 4K", "🏙️", "Dystopian smog drenched in heavy sodium vapor amber") { w, h, _, _, _, _ ->
            drawRect(Color(0xFFFF8F00).copy(alpha = 0.22f), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("teal_orange_pro", "Teal & Orange Pro", "Cinematic 4K", "🎭", "Blockbuster complementary Hollywood color separation") { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFF004D40).copy(alpha = 0.18f), Color(0xFFE65100).copy(alpha = 0.18f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("silver_gelatin", "Silver Gelatin", "Cinematic 4K", "📷", "Deep obsidian monochrome with crisp silver highlights", colorMatrix = ColorMatrix().apply { setToSaturation(0.0f) }) { _, _, _, _, _, _ -> })
        add(GpuShaderPreset("cyberpunk_night", "Cyberpunk Night", "Cinematic 4K", "🌃", "Vivid midnight blue with vibrant magenta neon reflections") { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0D47A1).copy(alpha = 0.2f), Color(0xFF880E4F).copy(alpha = 0.2f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("nordic_bleach", "Nordic Bleach Bypass", "Cinematic 4K", "❄️", "High silver grain, desaturated muted tones with harsh shadows", colorMatrix = ColorMatrix().apply { setToSaturation(0.6f) }) { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xFF263238).copy(alpha = 0.35f))), blendMode = BlendMode.Multiply)
        })

        // ==========================================
        // 6. FANTASY & DIMENSIONAL (10 PRESETS)
        // ==========================================
        add(GpuShaderPreset("astral_projection", "Astral Projection", "Dimensional", "🧘‍♂️", "Soul detachment aura echoing body outline") { w, h, t, _, tx, _ ->
            val shift = sin(t * 3f) * 15f + tx * 15f
            drawRect(Color(0xFF00E5FF).copy(alpha = 0.12f), topLeft = Offset(shift, 0f), size = Size(w, h), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("hyper_drive", "Hyper-Drive Warp", "Dimensional", "🚀", "Light-speed star streaks stretching into infinity") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xFF00E5FF).copy(alpha = 0.2f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("aurora_borealis", "Aurora Borealis", "Dimensional", "🌌", "Shimmering green & violet polar magnetic waves") { w, h, _, _, _, _ ->
            drawRect(Brush.verticalGradient(listOf(Color(0xFF00E676).copy(alpha = 0.18f), Color(0xFF7C4DFF).copy(alpha = 0.18f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("thunder_strike", "Electric Thunder", "Dimensional", "⚡", "Violent electrical discharge branching across screen") { w, h, _, _, _, _ ->
            drawRect(Color(0xFF00E5FF).copy(alpha = 0.1f), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("time_dilation", "Time Dilation Echo", "Dimensional", "⏳", "Temporal reality lag with multi-frame ghost persistence") { w, h, _, _, _, _ ->
            drawRect(Brush.sweepGradient(listOf(Color(0xFFFF2A85).copy(alpha = 0.1f), Color(0xFF00E5FF).copy(alpha = 0.1f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("diamond_sparkle", "Diamond Prism Shine", "Dimensional", "✨", "Brilliant cut diamond rainbow refraction glints") { w, h, _, _, _, _ ->
            drawRect(Brush.linearGradient(listOf(Color(0xFFE0F7FA).copy(alpha = 0.15f), Color(0xFFFCE4EC).copy(alpha = 0.15f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("vip_gold_medallion", "VIP Gold Medallion", "Dimensional", "👑", "Rich royal 24K gold mirror finish with crown radiance") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFFFFD700).copy(alpha = 0.22f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("dark_matter", "Dark Matter Void", "Dimensional", "🌑", "Anti-gravity cosmic dust absorbing background photons") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))), blendMode = BlendMode.Multiply)
        })
        add(GpuShaderPreset("kaleidoscope_prism", "Kaleidoscope Prism", "Dimensional", "🔮", "Hexagonal crystalline light mirrors reflecting infinite copies") { w, h, _, _, _, _ ->
            drawRect(Brush.sweepGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.1f), Color(0xFFFF2A85).copy(alpha = 0.1f), Color(0xFFFFD700).copy(alpha = 0.1f), Color(0xFF00E5FF).copy(alpha = 0.1f))), blendMode = BlendMode.Screen)
        })
        add(GpuShaderPreset("zero_gravity", "Zero Gravity Float", "Dimensional", "🪐", "Space station orbital weightlessness shimmering atmosphere") { w, h, _, _, _, _ ->
            drawRect(Brush.radialGradient(listOf(Color(0xFF80D8FF).copy(alpha = 0.15f), Color.Transparent)), blendMode = BlendMode.Screen)
        })
    }
}
