package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LockType(val label: String) {
    PIN("PIN Code"),
    PATTERN("Pattern Lock"),
    FACE("Face ID Lock"),
    FINGERPRINT("Fingerprint Lock")
}

data class PrivateVaultItem(
    val id: String,
    val title: String,
    val mediaUrl: String, // Resource name, file URI or web url
    val isVideo: Boolean = false,
    val senderName: String = "Chat Media",
    val dateAdded: String = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date()),
    val sizeText: String = "2.4 MB 4K HDR"
)

data class PrivateVaultState(
    val isUnlocked: Boolean = false,
    val lockType: LockType = LockType.PIN,
    val pinCode: String = "1234",
    val patternCode: List<Int> = listOf(0, 1, 2, 4, 6), // 0-8 for 3x3 pattern grid
    val isFaceLockEnrolled: Boolean = true,
    val isFingerprintEnrolled: Boolean = true,
    val items: List<PrivateVaultItem> = listOf(
        PrivateVaultItem(
            id = "pv_1",
            title = "VIP 4K Studio Portrait",
            mediaUrl = "zentro_vip_hero",
            isVideo = false,
            senderName = "Chat Transfer",
            sizeText = "4.2 MB • 4K UHD"
        ),
        PrivateVaultItem(
            id = "pv_2",
            title = "Pushpa 2 Action Cut",
            mediaUrl = "zentro_vip_hero",
            isVideo = true,
            senderName = "AI Face-Swap",
            sizeText = "18.6 MB • 60FPS"
        ),
        PrivateVaultItem(
            id = "pv_3",
            title = "Pathaan Swag Slowmo",
            mediaUrl = "zentro_chat_bg",
            isVideo = true,
            senderName = "Chat Attachment",
            sizeText = "14.1 MB • 1080p"
        ),
        PrivateVaultItem(
            id = "pv_4",
            title = "Neon Beat Studio Frame",
            mediaUrl = "zentro_vip_hero",
            isVideo = true,
            senderName = "Direct Camera",
            sizeText = "9.8 MB • 4K"
        )
    )
)
