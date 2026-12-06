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
    val pinCode: String = "",
    val patternCode: List<Int> = emptyList(),
    val items: List<PrivateVaultItem> = emptyList()
)
