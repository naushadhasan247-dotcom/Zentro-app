package com.example.data.model

import android.net.Uri
import com.example.R

/**
 * AI Video Face-Swap Template definition (Snapx Viral Celebrity & Reel Styles)
 */
data class FaceSwapTemplate(
    val id: String,
    val title: String,
    val category: String,
    val characterRole: String,
    val durationText: String = "15s",
    val resolutionText: String = "4K 60FPS",
    val description: String,
    val thumbnailDrawableRes: Int,
    val previewVideoRes: Int? = null,
    val popularityBadge: String = "Trending 🔥",
    val styleThemeColorHex: Long = 0xFF00E5FF,
    val celebrityTag: String = ""
) {
    companion object {
        fun getDefaultTemplates(): List<FaceSwapTemplate> = listOf(
            FaceSwapTemplate(
                id = "tpl_salman_khan_action",
                title = "Salman Khan (Tiger & Kick Action)",
                category = "Bollywood",
                characterRole = "Tiger / Devil Action Hero",
                durationText = "15s",
                resolutionText = "4K 60FPS",
                description = "Explosive slow-motion helicopter entry, leather jacket, military scarf, and high-impact kick combat.",
                thumbnailDrawableRes = R.drawable.zentro_chat_bg,
                popularityBadge = "🔥 Salman Tiger 25M+",
                styleThemeColorHex = 0xFFFF9100,
                celebrityTag = "Salman Khan"
            ),
            FaceSwapTemplate(
                id = "tpl_srk_pathaan_swag",
                title = "Shah Rukh Khan (Pathaan Swag)",
                category = "Bollywood",
                characterRole = "RAW Agent Pathaan",
                durationText = "18s",
                resolutionText = "4K HDR 60FPS",
                description = "High-voltage machine gun firing on ice, ponytail swag, aviator shades, and iconic King Khan smile.",
                thumbnailDrawableRes = R.drawable.zentro_vip_hero,
                popularityBadge = "⚡ SRK Pathaan Viral",
                styleThemeColorHex = 0xFF00E5FF,
                celebrityTag = "Shah Rukh Khan"
            ),
            FaceSwapTemplate(
                id = "tpl_allu_arjun_pushpa",
                title = "Allu Arjun (Pushpa 2 Mass Entry)",
                category = "South Cinema",
                characterRole = "Pushpa Raj Mass Ruler",
                durationText = "20s",
                resolutionText = "4K Dolby Vision",
                description = "Sandalwood axe over the shoulder, iconic chin rub 'Jhukega Nahi', flying red dust, and mass thunder walk.",
                thumbnailDrawableRes = R.drawable.zentro_vip_hero_1790793652110,
                popularityBadge = "👑 Pushpa 2 Mass King",
                styleThemeColorHex = 0xFFFF3D00,
                celebrityTag = "Allu Arjun"
            ),
            FaceSwapTemplate(
                id = "tpl_trending_insta_reels",
                title = "Trending Instagram Reels (Glossy Neon Beats)",
                category = "Viral Reels",
                characterRole = "Glossy Cyber Dance Sensation",
                durationText = "12s",
                resolutionText = "4K 60FPS Ultra",
                description = "Ultra-glossy studio lighting, viral pop dance beats, chromatic aberration zoom, and glossy neon prism lens flare.",
                thumbnailDrawableRes = R.drawable.zentro_chat_bg_neon_1790793635683,
                popularityBadge = "📈 Trending on Reels",
                styleThemeColorHex = 0xFFFF2A85,
                celebrityTag = "Instagram Reels"
            ),
            FaceSwapTemplate(
                id = "tpl_south_heavy_action",
                title = "South Indian Blockbuster Heavy Action",
                category = "South Cinema",
                characterRole = "Gold Mine Dynasty Warrior",
                durationText = "16s",
                resolutionText = "4K IMAX 60FPS",
                description = "Heavy sledgehammer spark clash, blazing golden rain, flying vintage jeeps, and earth-rattling slow motion.",
                thumbnailDrawableRes = R.drawable.img_cyber_video_icon_1791127814355,
                popularityBadge = "💥 Heavy Mass Action",
                styleThemeColorHex = 0xFFFFD700,
                celebrityTag = "KGF & RRR Style"
            ),
            FaceSwapTemplate(
                id = "tpl_cyber_samurai",
                title = "Cyberpunk 2099 Neon Samurai",
                category = "Cyberpunk",
                characterRole = "Cyber Katana Legend",
                durationText = "15s",
                resolutionText = "4K Ultra-HD",
                description = "Wield dual laser katanas through a rain-slicked neo-Tokyo skyline with dynamic neon reflections.",
                thumbnailDrawableRes = R.drawable.img_cyber_feed_icon_1791127829256,
                popularityBadge = "⚡ Snapx Cyber Top",
                styleThemeColorHex = 0xFF00E5FF,
                celebrityTag = "Cyberpunk"
            ),
            FaceSwapTemplate(
                id = "tpl_red_carpet_celebrity",
                title = "Met Gala Luxury Red Carpet",
                category = "Hollywood",
                characterRole = "A-List Fashion Icon",
                durationText = "15s",
                resolutionText = "4K Studio Master",
                description = "Paparazzi camera flashes illuminate your bespoke haute-couture diamond outfit on the grand staircase.",
                thumbnailDrawableRes = R.drawable.img_cyber_profile_icon_1791127845449,
                popularityBadge = "✨ Glamour Royalty",
                styleThemeColorHex = 0xFFE040FB,
                celebrityTag = "Met Gala"
            ),
            FaceSwapTemplate(
                id = "tpl_vip_founder",
                title = "Silicon Valley VIP Architect",
                category = "VIP Imperial",
                characterRole = "Tech Keynote Visionary",
                durationText = "20s",
                resolutionText = "4K HDR 60FPS",
                description = "Step onto the global Nestroflox launch stage with holographic presentations and standing ovations.",
                thumbnailDrawableRes = R.drawable.ic_zentro_logo,
                popularityBadge = "👑 VIP Exclusive",
                styleThemeColorHex = 0xFFFFD700,
                celebrityTag = "Keynote VIP"
            )
        )
    }
}

enum class FaceSwapStep {
    SELECT_TEMPLATE,
    UPLOAD_PHOTO,
    SERVICE_UNAVAILABLE,
    PROCESSING,
    RESULT_PREVIEW
}

data class GeneratedFaceSwapVideo(
    val id: String,
    val templateId: String,
    val templateTitle: String,
    val characterRole: String,
    val sourcePhotoUri: String? = null,
    val sampleAvatarRes: Int? = null,
    val previewDrawableRes: Int,
    val renderCoinsEarned: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val isDownloaded: Boolean = false,
    val videoQuality: String = "4K 60FPS"
)

data class FaceSwapUiState(
    val templates: List<FaceSwapTemplate> = FaceSwapTemplate.getDefaultTemplates(),
    val selectedCategory: String = "All",
    val selectedTemplate: FaceSwapTemplate? = null,
    val selectedUserPhotoUri: Uri? = null,
    val selectedSampleAvatarRes: Int? = null,
    val deviceGalleryPhotos: List<Uri> = emptyList(),
    val isStoragePermissionGranted: Boolean = false,
    val currentStep: FaceSwapStep = FaceSwapStep.SELECT_TEMPLATE,
    val isAdWatched: Boolean = false,
    val isProcessing: Boolean = false,
    val processingProgress: Float = 0f,
    val processingStage: String = "",
    val generatedVideo: GeneratedFaceSwapVideo? = null,
    val recentCreations: List<GeneratedFaceSwapVideo> = emptyList(),
    val isDownloaded: Boolean = false,
    val showAdDialog: Boolean = false,
    val errorMessage: String? = null
)
