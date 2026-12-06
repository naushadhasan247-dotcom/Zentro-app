package com.example.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ZentroCyan
import com.example.ui.viewmodel.ZentroViewModel

private enum class AuthMode { LOGIN, SIGN_UP, RESET, RECOVERY }

@Composable
fun AuthScreen(viewModel: ZentroViewModel) {
    val isLoading by viewModel.isAuthLoading.collectAsState()
    val authError by viewModel.authError.collectAsState()
    val passwordRecovery by viewModel.passwordRecovery.collectAsState()
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    LaunchedEffect(passwordRecovery) { if (passwordRecovery) mode = AuthMode.RECOVERY }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Color(0xFF07080D)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.AccountCircle, null, tint = ZentroCyan, modifier = Modifier.size(58.dp))
        Spacer(Modifier.height(14.dp))
        Text("Nestroflox", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(when(mode) { AuthMode.LOGIN -> "Sign in to continue"; AuthMode.SIGN_UP -> "Create your account"; AuthMode.RESET -> "Reset your password"; AuthMode.RECOVERY -> "Choose a new password" }, color = Color.LightGray)
        Spacer(Modifier.height(24.dp))
        if (mode == AuthMode.SIGN_UP) OutlinedTextField(fullName, { fullName = it }, Modifier.fillMaxWidth(), label = { Text("Full name") }, singleLine = true)
        if (mode != AuthMode.RECOVERY) OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email address") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true)
        if (mode != AuthMode.RESET) OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text(if (mode == AuthMode.RECOVERY) "New password" else "Password") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), singleLine = true)
        Spacer(Modifier.height(14.dp))
        if (!authError.isNullOrBlank()) Text(authError.orEmpty(), color = Color(0xFFFF8295), textAlign = TextAlign.Center)
        Button(onClick = {
            when(mode) {
                AuthMode.LOGIN -> viewModel.loginWithEmail(email, password) {}
                AuthMode.SIGN_UP -> viewModel.signUpWithEmail(fullName, email, password)
                AuthMode.RESET -> viewModel.sendPasswordReset(email)
                AuthMode.RECOVERY -> viewModel.completePasswordReset(password)
            }
        }, enabled = !isLoading && (mode == AuthMode.RECOVERY || email.isNotBlank()) && (mode == AuthMode.RESET || password.length >= 6) && (mode != AuthMode.SIGN_UP || fullName.isNotBlank()), modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White) else Text(when(mode) { AuthMode.LOGIN -> "Sign in with Email"; AuthMode.SIGN_UP -> "Create account"; AuthMode.RESET -> "Send reset email"; AuthMode.RECOVERY -> "Update password" })
        }
        if (mode == AuthMode.LOGIN) {
            TextButton(onClick = { mode = AuthMode.RESET }) { Text("Forgot password?") }
            TextButton(onClick = { mode = AuthMode.SIGN_UP }) { Text("Create a new account") }
            Spacer(Modifier.height(4.dp))
            Text("OR", color = Color.Gray)
            Spacer(Modifier.height(4.dp))
            OutlinedButton(onClick = viewModel::startGoogleSignIn, enabled = !isLoading, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Continue with Google", color = Color.White) }
        } else if (mode != AuthMode.RECOVERY) TextButton(onClick = { mode = AuthMode.LOGIN }) { Text("Back to sign in") }
    }
}
