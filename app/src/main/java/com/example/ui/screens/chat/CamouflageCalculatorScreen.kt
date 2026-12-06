package com.example.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
    onEmergencyExit: () -> Unit
) {
    var displayValue by remember { mutableStateOf("0") }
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
        if (pinBuffer == expectedPin) {
            onPinCorrect()
            return
        }
        displayValue = "Error"
        errorMessage = "Incorrect PIN"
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
                    text = "Privacy screen active",
                    fontSize = 11.sp,
                    color = Color(0xFF7E8094)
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
                text = "Enter the configured PIN and press = to resume.",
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
            errorMessage?.let { message ->
                Text(message, color = Color(0xFFFF5252), fontSize = 11.sp)
            }
        }

        // Calculator Keypad
        val rows = listOf(
            listOf("C", "±", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "DEL", "=")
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
                        val isSpecial = key in listOf("C", "±", "%", "DEL")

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
                                    "DEL" -> {
                                        displayValue = displayValue.dropLast(1).ifEmpty { "0" }
                                        pinBuffer = pinBuffer.dropLast(1)
                                    }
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
