package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stories")
data class Story(
    @PrimaryKey val id: String,
    val authorName: String,
    val authorAvatar: String,
    val isVerified: Boolean = false,
    val isVipAdmin: Boolean = false,
    val mediaDrawable: String,
    val filterName: String = "Cinematic 4K LUT",
    val timestamp: Long = System.currentTimeMillis(),
    val hasUnseen: Boolean = true,
    val rotationAngle: Float = 0f
)

enum class CameraFilter(val displayName: String, val description: String) {
    LIQUID_NEON_AURA("Liquid Neon Aura", "Floating 3D reflective water shimmer & ripple aura over skin"),
    CYBERPUNK_GHOST("Cyberpunk Ghost", "Dark metallic chrome gloss with cyan & magenta motion edge trails"),
    BIOLUMINESCENT_GLITCH("Bio-Luminescent", "Glowing organic particle sparkles with ambient lighting glitch"),
    RAW_4K("4K Pro Raw", "Direct sensor capture with 10-bit wide dynamic range"),
    CINEMATIC("Cinematic 4K", "Hollywood movie look with deep shadows & film contrast"),
    VINTAGE("Vintage 35mm", "Retro analog film grain, warm halation & nostalgic tones"),
    AI_BEAUTY("AI Beauty Glow", "Intelligent skin smoothing and radiant portrait glow"),
    TEAL_ORANGE("Teal & Orange", "Blockbuster complementary color separation"),
    CYBERPUNK("Cyberpunk Neon", "High saturation cyan & vivid electric magenta glow"),
    GOLDEN_HOUR("Golden Hour", "Radiant sunset amber tones with warm diffused highlights"),
    NOIR_CHROMA("Cinema Noir", "Deep obsidian monochrome with crisp silver highlights"),
    KODAK_PORTRA("Kodak Portra", "Classic warm organic portrait tones with soft falloff")
}
