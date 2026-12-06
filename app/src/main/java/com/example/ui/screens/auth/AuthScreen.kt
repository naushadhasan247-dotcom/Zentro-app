package com.example.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ZentroCyan
import com.example.ui.theme.ZentroTextSecondary
import com.example.ui.viewmodel.ZentroViewModel

@Composable
fun AuthScreen(
    viewModel: ZentroViewModel
) {
    val isLoading by viewModel.isAuthLoading.collectAsState()
    val authError by viewModel.authError.collectAsState()
    val isConfigured = viewModel.cloud.isConfigured

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07080D))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.AccountCircle,
            contentDescription = null,
            tint = ZentroCyan,
            modifier = Modifier.height(72.dp)
        )
        Spacer(Modifier.height(18.dp))
        Text("Zentro", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text(
            "अपने Google खाते से सुरक्षित रूप से साइन इन करें। Admin अधिकार केवल Supabase द्वारा सत्यापित खातों को मिलेंगे।",
            color = ZentroTextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        if (authError != null) {
            Text(authError.orEmpty(), color = Color(0xFFFF6B81), textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
        }
        Button(
            enabled = isConfigured && !isLoading,
            onClick = { viewModel.startGoogleSignIn() },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White)
        ) {
            if (isLoading) CircularProgressIndicator(color = ZentroCyan)
            else Text("Google से जारी रखें", color = Color(0xFF202124), fontWeight = FontWeight.Bold)
        }
        if (!isConfigured) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Google Sign-In उपलब्ध कराने के लिए Supabase URL और anon key configure करें।",
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
