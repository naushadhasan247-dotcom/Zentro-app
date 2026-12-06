package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.LockType
import com.example.data.model.PrivateVaultItem
import com.example.data.model.PrivateVaultState
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

@Composable
fun PrivateVaultDialog(
    viewModel: ZentroViewModel,
    onDismiss: () -> Unit
) {
    val vaultState by viewModel.privateVaultState.collectAsState()
    var showSecuritySettingsDialog by remember { mutableStateOf(false) }
    var selectedMediaItem by remember { mutableStateOf<PrivateVaultItem?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0F0B18),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Brush.linearGradient(listOf(ZentroCyan, ZentroPurple)))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2A1B4E)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (vaultState.isUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (vaultState.isUnlocked) Color(0xFF00E676) else ZentroCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "प्राइवेट फाइल (Private Vault)",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Zero-Knowledge Hardware Encrypted",
                                fontSize = 11.sp,
                                color = ZentroTextSecondary
                            )
                        }
                    }

                    Row {
                        if (vaultState.isUnlocked) {
                            IconButton(onClick = { showSecuritySettingsDialog = true }) {
                                Icon(Icons.Default.Security, contentDescription = "Security Settings", tint = ZentroCyan)
                            }
                            IconButton(onClick = { viewModel.lockPrivateVault() }) {
                                Icon(Icons.Default.Lock, contentDescription = "Lock", tint = Color(0xFFFF5252))
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFF292042))

                if (!vaultState.isUnlocked) {
                    // Lock Screen for Vault
                    VaultUnlockView(
                        vaultState = vaultState,
                        onUnlockPin = { pin -> viewModel.unlockPrivateVault(pin) },
                        onUnlockPattern = { pattern -> viewModel.unlockPrivateVaultPattern(pattern) },
                        onChangeLockMode = { type -> viewModel.setPrivateVaultLockType(type) }
                    )
                } else {
                    // Unlocked Vault Content: Grid of Photos/Videos
                    VaultContentView(
                        items = vaultState.items,
                        onSelectItem = { selectedMediaItem = it },
                        onLock = { viewModel.lockPrivateVault() }
                    )
                }
            }
        }
    }

    if (showSecuritySettingsDialog) {
        VaultSecurityConfigDialog(
            vaultState = vaultState,
            onDismiss = { showSecuritySettingsDialog = false },
            onUpdateLockType = { type -> viewModel.setPrivateVaultLockType(type) },
            onUpdatePin = { pin -> viewModel.setPrivateVaultPin(pin) },
            onUpdatePattern = { pat -> viewModel.setPrivateVaultPattern(pat) }
        )
    }

    if (selectedMediaItem != null) {
        val item = selectedMediaItem!!
        AlertDialog(
            onDismissRequest = { selectedMediaItem = null },
            title = {
                Text(item.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        if (item.mediaUrl.startsWith("content://") || item.mediaUrl.startsWith("file://") || item.mediaUrl.startsWith("http")) {
                            AsyncImage(
                                model = item.mediaUrl,
                                contentDescription = item.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            val drawableRes = when (item.mediaUrl) {
                                "zentro_chat_bg" -> com.example.R.drawable.zentro_chat_bg
                                "ic_zentro_logo" -> com.example.R.drawable.ic_zentro_logo
                                else -> com.example.R.drawable.zentro_vip_hero
                            }
                            Image(
                                painter = painterResource(id = drawableRes),
                                contentDescription = item.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        if (item.isVideo) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = Color.White)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("स्रोत: ${item.senderName} • ${item.dateAdded}", fontSize = 12.sp, color = ZentroTextSecondary)
                    Text("क्वालिटी: ${item.sizeText}", fontSize = 11.5.sp, color = ZentroCyan)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMediaItem = null }) {
                    Text("Close", color = ZentroCyan)
                }
            },
            containerColor = Color(0xFF1B142D)
        )
    }
}

@Composable
private fun VaultUnlockView(
    vaultState: PrivateVaultState,
    onUnlockPin: (String) -> Boolean,
    onUnlockPattern: (List<Int>) -> Unit,
    onChangeLockMode: (LockType) -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "सुरक्षा सत्यापन आवश्यक (Unlock Vault)",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Enter the vault PIN or pattern to continue. Biometric unlock is unavailable.",
                fontSize = 12.sp,
                color = Color(0xFFB0B9D1),
                textAlign = TextAlign.Center
            )

            // Switch Lock Mode Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                listOf(LockType.PIN, LockType.PATTERN).forEach { type ->
                    val isSel = type == vaultState.lockType
                    Surface(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .clickable { onChangeLockMode(type) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) ZentroPurple.copy(alpha = 0.6f) else Color(0xFF1C1630),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSel) ZentroCyan else Color(0xFF33274D))
                    ) {
                        Text(
                            text = type.label.replace(" Lock", "").replace(" Code", ""),
                            fontSize = 10.5.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSel) ZentroCyan else Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Active Lock Mechanism
        when (vaultState.lockType) {
            LockType.PIN -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(4) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (enteredPin.length > idx) ZentroCyan else Color(0xFF282042))
                                    .border(1.dp, Color(0xFF45366D), CircleShape)
                            )
                        }
                    }
                    if (pinError) {
                        Text("गलत PIN. वॉल्ट लॉक है।", color = Color(0xFFFF5252), fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp))
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Keypad
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("Clear", "0", "⌫")
                    )
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 3.dp)
                        ) {
                            row.forEach { key ->
                                Button(
                                    onClick = {
                                        when (key) {
                                            "Clear" -> enteredPin = ""
                                            "⌫" -> if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                            else -> {
                                                if (enteredPin.length < 4) {
                                                    enteredPin += key
                                                    if (enteredPin.length == 4) {
                                                        val ok = onUnlockPin(enteredPin)
                                                        if (!ok) {
                                                            pinError = true
                                                            enteredPin = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.size(width = 68.dp, height = 44.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF201736))
                                ) {
                                    Text(text = key, fontSize = if (key.length > 2) 11.sp else 16.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            LockType.PATTERN -> {
                InteractivePatternView(onPatternComplete = onUnlockPattern)
            }

            LockType.FACE -> {
                BiometricUnavailableView("Face")
            }

            LockType.FINGERPRINT -> {
                BiometricUnavailableView("Fingerprint")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun InteractivePatternView(
    onPatternComplete: (List<Int>) -> Unit,
    actionLabel: String = "Unlock with pattern"
) {
    var connectedPoints by remember { mutableStateOf<List<Int>>(emptyList()) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("पैटर्न बनाएं (Connect at least 4 dots)", fontSize = 12.sp, color = ZentroCyan)
        Spacer(modifier = Modifier.height(12.dp))

        // 3x3 Grid
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            for (r in 0..2) {
                Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    for (c in 0..2) {
                        val index = r * 3 + c
                        val isConnected = connectedPoints.contains(index)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isConnected) ZentroCyan else Color(0xFF231B3D))
                                .border(1.5.dp, if (isConnected) Color.White else Color(0xFF45366D), CircleShape)
                                .clickable {
                                    if (!connectedPoints.contains(index)) {
                                        connectedPoints = connectedPoints + index
                                        if (connectedPoints.size >= 4) {
                                            onPatternComplete(connectedPoints)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (isConnected) Color.Black else ZentroCyan)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = { connectedPoints = emptyList() }) {
                Text("Reset Pattern", color = Color(0xFFFF5252), fontSize = 12.sp)
            }
            Button(
                onClick = { onPatternComplete(connectedPoints) },
                enabled = connectedPoints.size >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = ZentroPurple),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(actionLabel, fontSize = 12.sp, color = Color.White)
            }
        }
    }
}

@Composable
fun BiometricUnavailableView(method: String) {
    Text(
        text = "$method authentication is not configured. Use PIN or pattern.",
        color = Color.White,
        fontSize = 12.sp
    )
}

@Composable
private fun VaultContentView(
    items: List<PrivateVaultItem>,
    onSelectItem: (PrivateVaultItem) -> Unit,
    onLock: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "In-memory media (${items.size} files)",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = ZentroCyan
            )
            Text(
                text = "Not persisted",
                fontSize = 11.sp,
                color = Color(0xFF00E676)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No media is stored here yet. Vault items currently exist only in memory and are not saved across app restarts.",
                    fontSize = 13.sp,
                    color = ZentroTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clickable { onSelectItem(item) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1633)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3B2E5E))
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (item.mediaUrl.startsWith("content://") || item.mediaUrl.startsWith("file://") || item.mediaUrl.startsWith("http")) {
                                AsyncImage(
                                    model = item.mediaUrl,
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                val drawableRes = when (item.mediaUrl) {
                                    "zentro_chat_bg" -> com.example.R.drawable.zentro_chat_bg
                                    "ic_zentro_logo" -> com.example.R.drawable.ic_zentro_logo
                                    else -> com.example.R.drawable.zentro_vip_hero
                                }
                                Image(
                                    painter = painterResource(id = drawableRes),
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            // Media pill
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp),
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (item.isVideo) Icons.Default.PlayCircle else Icons.Default.Image,
                                        contentDescription = null,
                                        tint = if (item.isVideo) Color(0xFFFF2A85) else ZentroCyan,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = if (item.isVideo) "VIDEO" else "PHOTO",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            // Footer Overlay
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.95f))
                                        )
                                    )
                                    .padding(8.dp)
                            ) {
                                Column {
                                    Text(
                                        text = item.title,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${item.senderName} • ${item.sizeText}",
                                        fontSize = 9.5.sp,
                                        color = Color(0xFFBAC5DF)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VaultSecurityConfigDialog(
    vaultState: PrivateVaultState,
    onDismiss: () -> Unit,
    onUpdateLockType: (LockType) -> Unit,
    onUpdatePin: (String) -> Unit,
    onUpdatePattern: (List<Int>) -> Unit
) {
    var newPinInput by remember { mutableStateOf(vaultState.pinCode) }
    var newPattern by remember { mutableStateOf(vaultState.patternCode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("प्राइवेट फाइल सुरक्षा सेटिंग्स", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("सुरक्षा विधि चुनें (Choose Lock Method):", fontSize = 12.sp, color = ZentroTextSecondary)
                listOf(LockType.PIN, LockType.PATTERN).forEach { type ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateLockType(type) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = vaultState.lockType == type,
                            onClick = { onUpdateLockType(type) },
                            colors = RadioButtonDefaults.colors(selectedColor = ZentroCyan)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(type.label, color = Color.White, fontSize = 13.sp)
                    }
                }

                if (vaultState.lockType == LockType.PIN) {
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { if (it.length <= 4) newPinInput = it },
                        label = { Text("नया 4-अंकीय पिन दर्ज करें") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                } else if (vaultState.lockType == LockType.PATTERN) {
                    InteractivePatternView(
                        onPatternComplete = { newPattern = it },
                        actionLabel = "Use this pattern"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (vaultState.lockType) {
                        LockType.PIN -> onUpdatePin(newPinInput)
                        LockType.PATTERN -> onUpdatePattern(newPattern)
                        LockType.FACE, LockType.FINGERPRINT -> Unit
                    }
                    onDismiss()
                },
                enabled = when (vaultState.lockType) {
                    LockType.PIN -> newPinInput.length == 4
                    LockType.PATTERN -> newPattern.size >= 4
                    LockType.FACE, LockType.FINGERPRINT -> false
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZentroPurple)
            ) {
                Text("Save", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.Gray)
            }
        },
        containerColor = Color(0xFF1B142D)
    )
}
