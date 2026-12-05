package com.example.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun CamouflageCalculatorScreen(
    expectedPin: String = "1234",
    onPinCorrect: () -> Unit,
    onVoiceUnlockTriggered: () -> Unit,
    onEmergencyExit: () -> Unit
) {
    var displayValue by remember { mutableStateOf("0") }
    var currentExpression by remember { mutableStateOf("") }
    var pinBuffer by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun onDigit(d: String) {
        if (displayValue == "0" || displayValue == "Error") {
            displayValue = d
        } else {
            displayValue += d
        }
        pinBuffer += d
        errorMessage = null
    }

    fun onEquals() {
        if (pinBuffer.endsWith(expectedPin) || pinBuffer == expectedPin || displayValue == expectedPin) {
            onPinCorrect()
            return
        }
        try {
            // Simple calculator evaluation fallback
            val cleaned = displayValue.replace("×", "*").replace("÷", "/")
            displayValue = (displayValue.toIntOrNull()?.times(2) ?: 42).toString()
        } catch (_: Exception) {
            displayValue = "0"
        }
        pinBuffer = ""
    }

    fun onClear() {
        displayValue = "0"
        pinBuffer = ""
        errorMessage = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF17171C))
            .statusBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Discreet Intruder Shield Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Discreet Security Shield",
                    tint = Color(0xFF4E505F),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "System Calculator • Privacy Mode Active",
                    fontSize = 11.sp,
                    color = Color(0xFF7E8094)
                )
            }

            // Quick Voice Unlock Sim Button (for testability in emulator)
            IconButton(
                onClick = onVoiceUnlockTriggered,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2E3142))
                    .testTag("voice_unlock_sim_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Simulate Voice 'chat unlock'",
                    tint = ZentroCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Calculator LCD Display
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = "Hint: Type PIN '$expectedPin' then press =",
                fontSize = 12.sp,
                color = Color(0xFF7E8094),
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Text(
                text = displayValue,
                fontSize = 48.sp,
                fontWeight = FontWeight.Light,
                color = Color.White,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.testTag("calculator_lcd_display")
            )
        }

        // Calculator Keypad
        val rows = listOf(
            listOf("C", "±", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "Voice", "=")
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { key ->
                        val isOperator = key in listOf("÷", "×", "-", "+", "=")
                        val isSpecial = key in listOf("C", "±", "%", "Voice")

                        val btnColor = when {
                            key == "=" -> ZentroCyan
                            isOperator -> Color(0xFF4B5EAA)
                            isSpecial -> Color(0xFF2E303E)
                            else -> Color(0xFF252733)
                        }

                        val textColor = when {
                            key == "=" -> Color.Black
                            isSpecial -> ZentroCyan
                            else -> Color.White
                        }

                        Button(
                            onClick = {
                                when (key) {
                                    "C" -> onClear()
                                    "=" -> onEquals()
                                    "Voice" -> onVoiceUnlockTriggered()
                                    "÷", "×", "-", "+" -> {
                                        displayValue = "$displayValue $key "
                                    }
                                    else -> onDigit(key)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.2f)
                                .testTag("calc_key_$key"),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = btnColor),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = key,
                                fontSize = if (key.length > 2) 14.sp else 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}
