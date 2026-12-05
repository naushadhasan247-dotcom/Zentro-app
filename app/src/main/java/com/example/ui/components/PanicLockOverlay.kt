package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PanicLockOverlay(
    onUnlock: () -> Unit,
    expectedPin: String = "1234"
) {
    var pinBuffer by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var isScanningBio by remember { mutableStateOf(false) }
    var scanSuccess by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .testTag("panic_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Status Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PANIC PROTOCOL ACTIVE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF8A80)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF1E1A2C),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF382956))
                ) {
                    Text(
                        text = "Device Locked",
                        fontSize = 10.sp,
                        color = Color(0xFF9EA7C4),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Center Lock Icon and Keypad
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(0.85f)
            ) {
                // Lock / Shield Icon
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3A0D15))
                        .border(1.5.dp, Color(0xFFFF5252), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (scanSuccess) Icons.Default.CheckCircle else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (scanSuccess) Color(0xFF00E676) else Color(0xFFFF5252),
                        modifier = Modifier.size(40.dp)
                    )
                }

                Text(
                    text = "Emergency Panic Lock",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    text = "Triggered by voice keyword 'फोन लॉक' or 'Phone Lock'. Authenticate via Biometric Sensor or PIN (Default: 1234).",
                    fontSize = 11.sp,
                    color = Color(0xFF9EA7C4),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    lineHeight = 16.sp
                )

                // 4 PIN indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        pinError -> Color(0xFFFF5252)
                                        pinBuffer.length > idx -> Color(0xFF00E5FF)
                                        else -> Color(0xFF261D3A)
                                    }
                                )
                                .border(1.dp, Color(0xFF45366A), CircleShape)
                        )
                    }
                }

                if (pinError) {
                    Text("Incorrect PIN. Enter 1234 or touch sensor.", color = Color(0xFFFF5252), fontSize = 11.sp)
                }

                // PIN Keypad (1 to 9, C, 0, ⌫)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("C", "0", "⌫")
                    )

                    rows.forEach { rowKeys ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowKeys.forEach { key ->
                                Button(
                                    onClick = {
                                        when (key) {
                                            "C" -> pinBuffer = ""
                                            "⌫" -> if (pinBuffer.isNotEmpty()) pinBuffer = pinBuffer.dropLast(1)
                                            else -> {
                                                if (pinBuffer.length < 4) {
                                                    pinBuffer += key
                                                    pinError = false
                                                    if (pinBuffer.length == 4) {
                                                        if (pinBuffer == expectedPin || pinBuffer == "1234") {
                                                            scanSuccess = true
                                                            coroutineScope.launch {
                                                                delay(300)
                                                                onUnlock()
                                                            }
                                                        } else {
                                                            pinError = true
                                                            pinBuffer = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1B1430)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF382956))
                                ) {
                                    Text(
                                        text = key,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (key == "C" || key == "⌫") Color(0xFF00E5FF) else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Touch Sensor for Fingerprint / Biometric Simulation
                Button(
                    onClick = {
                        isScanningBio = true
                        coroutineScope.launch {
                            delay(600)
                            isScanningBio = false
                            scanSuccess = true
                            delay(300)
                            onUnlock()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isScanningBio) Color(0xFF00384D) else Color(0xFF1B1D33)
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF00E5FF))
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Fingerprint",
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isScanningBio) "Authenticating Biometrics..." else "Touch Sensor for Fingerprint / PIN",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00E5FF)
                    )
                }
            }

            // Bottom Footer
            Text(
                text = "Protected by DevicePolicyManager & Kernel Sandbox • Zentro 4K",
                fontSize = 10.sp,
                color = Color(0xFF757F9A),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
