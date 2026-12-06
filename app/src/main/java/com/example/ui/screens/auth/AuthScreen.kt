package com.example.ui.screens.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.SupabaseClient
import com.example.ui.viewmodel.ZentroViewModel
import kotlinx.coroutines.launch

private val Midnight = Color(0xFF080B17)
private val GlassWhite = Color(0xFFEEF3FF)
private val Cyan = Color(0xFF7BE8F4)
private val Violet = Color(0xFFB79CFF)
private val Rose = Color(0xFFFF9BC4)
private const val AUTH_REDIRECT = "com.example://auth/callback"

private enum class AuthMode { SIGN_IN, SIGN_UP, RECOVERY }

@Composable
fun AuthScreen(
    viewModel: ZentroViewModel,
    onAuthSuccess: () -> Unit,
    authCallbackUri: String? = null,
    onAuthCallbackConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModelError by viewModel.authError.collectAsState()
    val viewModelLoading by viewModel.isAuthLoading.collectAsState()
    var mode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var verified by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val isBusy = loading || viewModelLoading
    val bubbleMotion = rememberInfiniteTransition(label = "glass bubbles")
    val bubblePhase by bubbleMotion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble phase"
    )

    fun validGmail(): Boolean {
        val valid = email.trim().lowercase().let {
            it.endsWith("@gmail.com") && it.substringBefore('@').isNotBlank() && it.count { c -> c == '@' } == 1
        }
        if (!valid) error = "Use a valid @gmail.com address."
        return valid
    }

    fun enterApp(userEmail: String, displayName: String? = null) {
        viewModel.loginWithGoogle(userEmail, displayName) { onAuthSuccess() }
    }

    LaunchedEffect(authCallbackUri) {
        val callback = authCallbackUri ?: return@LaunchedEffect
        loading = true
        error = null
        message = null
        SupabaseClient.verifyAuthCallback(android.net.Uri.parse(callback))
            .onSuccess { result ->
                email = result.email ?: email
                mode = if (result.type == "recovery") AuthMode.RECOVERY else AuthMode.SIGN_UP
                verified = true
                otpSent = true
                message = "Email verified. You can now set a new password."
            }
            .onFailure { error = it.message ?: "This authentication link could not be verified." }
        loading = false
        onAuthCallbackConsumed()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF101A35), Midnight, Color(0xFF170F2C))
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF5C9FFF).copy(alpha = 0.18f), Color.Transparent)),
                radius = w * 0.78f,
                center = Offset(w * 0.12f, h * 0.1f)
            )
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFC77DFF).copy(alpha = 0.15f), Color.Transparent)),
                radius = w * 0.72f,
                center = Offset(w * 0.92f, h * 0.9f)
            )
            repeat(8) { index ->
                val progress = (bubblePhase + index * 0.1375f) % 1f
                val x = w * ((index * 0.173f + 0.08f) % 1f)
                val y = h * (1f - progress)
                val radius = (14 + (index % 4) * 9).dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.17f), Cyan.copy(alpha = 0.025f), Color.Transparent)
                    ),
                    radius = radius,
                    center = Offset(x, y)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f),
                    radius = radius,
                    center = Offset(x, y),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Cyan.copy(alpha = 0.34f), Violet.copy(alpha = 0.22f))))
                    .border(1.dp, Color.White.copy(alpha = 0.58f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("Z", color = Color.White, fontWeight = FontWeight.Black, fontSize = 34.sp)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "A little more you.",
                color = Color.White,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                "Sign in to your Zentro space",
                color = GlassWhite.copy(alpha = 0.68f),
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 7.dp, bottom = 24.dp)
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = Color.White.copy(alpha = 0.075f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.46f), Violet.copy(alpha = 0.18f), Cyan.copy(alpha = 0.24f)))
                ),
                shadowElevation = 18.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (mode != AuthMode.SIGN_IN) {
                        TextButton(
                            onClick = {
                                mode = AuthMode.SIGN_IN
                                otpSent = false
                                verified = false
                                error = null
                                message = null
                            },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Back to sign in")
                        }
                    }

                    Text(
                        when {
                            verified -> "Email verified"
                            mode == AuthMode.SIGN_UP -> "Create your account"
                            mode == AuthMode.RECOVERY -> "Reset your password"
                            else -> "Welcome back"
                        },
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )

                    if (!verified) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it.trim().take(254); error = null },
                            modifier = Modifier.fillMaxWidth().testTag("auth_email_field"),
                            label = { Text("Gmail address") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = Cyan) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            enabled = !otpSent,
                            colors = authFieldColors()
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.06f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Cyan, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(9.dp))
                                Text(email, color = GlassWhite.copy(alpha = 0.9f), fontSize = 13.sp)
                            }
                        }
                    }

                    if (mode == AuthMode.SIGN_IN) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; error = null },
                            modifier = Modifier.fillMaxWidth().testTag("auth_password_field"),
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Violet) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = authFieldColors()
                        )
                        Button(
                            onClick = {
                                error = null
                                if (!validGmail() || password.isBlank()) {
                                    if (password.isBlank()) error = "Enter your password."
                                } else scope.launch {
                                    loading = true
                                    SupabaseClient.signInWithPassword(email.trim(), password)
                                        .onSuccess { enterApp(email.trim()) }
                                        .onFailure { error = it.message ?: "Could not sign in." }
                                    loading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("auth_signin_button"),
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB8F3F4), contentColor = Midnight)
                        ) {
                            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Midnight, strokeWidth = 2.dp)
                            else {
                                Text("Sign in", fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                mode = AuthMode.SIGN_UP
                                otpSent = false
                                verified = false
                                error = null
                                message = null
                            }) { Text("Create account", color = Cyan) }
                            TextButton(onClick = {
                                mode = AuthMode.RECOVERY
                                otpSent = false
                                verified = false
                                error = null
                                message = null
                            }) { Text("Forgot password?", color = GlassWhite.copy(alpha = 0.75f)) }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HorizontalDivider(Modifier.weight(1f), color = Color.White.copy(alpha = 0.16f))
                            Text("  or  ", color = GlassWhite.copy(alpha = 0.48f), fontSize = 12.sp)
                            HorizontalDivider(Modifier.weight(1f), color = Color.White.copy(alpha = 0.16f))
                        }

                        Button(
                            onClick = {
                                error = null
                                scope.launch {
                                    loading = true
                                    runCatching { GoogleCredentialSignIn.getGoogleIdToken(context) }
                                        .onSuccess { google ->
                                            SupabaseClient.signInWithGoogleIdToken(google.idToken)
                                                .onSuccess {
                                                    val verifiedEmail = it.optJSONObject("user")?.optString("email")
                                                        ?.takeIf(String::isNotBlank) ?: google.email
                                                    if (verifiedEmail.isNullOrBlank()) {
                                                        error = "Google did not provide an email address."
                                                    } else {
                                                        enterApp(verifiedEmail, google.displayName)
                                                    }
                                                }
                                                .onFailure { error = it.message ?: "Google sign-in failed." }
                                        }
                                        .onFailure { error = it.message ?: "Google sign-in was cancelled." }
                                    loading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("google_signin_button"),
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.10f),
                                contentColor = Color.White
                            )
                        ) {
                            Text("G", color = Color(0xFF82AEFF), fontSize = 20.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.width(10.dp))
                            Text("Continue with Google", fontWeight = FontWeight.SemiBold)
                        }
                    } else if (!verified && !otpSent) {
                        Text(
                            if (mode == AuthMode.SIGN_UP)
                                "We’ll send a one-time code and secure verification link to your Gmail. Set your password after verifying."
                            else
                                "We’ll email a one-time recovery code and secure reset link. A new password is available only after verification.",
                            color = GlassWhite.copy(alpha = 0.67f),
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        Button(
                            onClick = {
                                error = null
                                if (validGmail()) scope.launch {
                                    loading = true
                                    val result = if (mode == AuthMode.SIGN_UP) {
                                        SupabaseClient.sendEmailOtp(email.trim(), shouldCreateUser = true, redirectTo = AUTH_REDIRECT)
                                    } else {
                                        SupabaseClient.sendPasswordRecovery(email.trim(), AUTH_REDIRECT)
                                    }
                                    result.onSuccess {
                                        otpSent = true
                                        message = "Check your Gmail for the verification code or link."
                                    }.onFailure { error = it.message ?: "Could not send the email." }
                                    loading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("auth_send_otp_button"),
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (mode == AuthMode.SIGN_UP) Violet else Rose, contentColor = Midnight)
                        ) {
                            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Midnight, strokeWidth = 2.dp)
                            else Text(if (mode == AuthMode.SIGN_UP) "Send verification email" else "Send recovery email", fontWeight = FontWeight.Bold)
                        }
                    } else if (!verified) {
                        OutlinedTextField(
                            value = otp,
                            onValueChange = { otp = it.filter(Char::isDigit).take(8); error = null },
                            modifier = Modifier.fillMaxWidth().testTag("auth_otp_field"),
                            label = { Text("Email verification code") },
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = Cyan) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = authFieldColors()
                        )
                        Button(
                            onClick = {
                                error = null
                                if (otp.length < 6) error = "Enter the code from your email."
                                else scope.launch {
                                    loading = true
                                    val type = if (mode == AuthMode.RECOVERY) "recovery" else "signup"
                                    SupabaseClient.verifyEmailOtp(email.trim(), otp, type)
                                        .onSuccess {
                                            verified = true
                                            message = "Email verified. You can now set a password."
                                        }
                                        .onFailure { error = it.message ?: "That code could not be verified." }
                                    loading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("auth_verify_otp_button"),
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB8F3F4), contentColor = Midnight)
                        ) {
                            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Midnight, strokeWidth = 2.dp)
                            else Text("Verify email", fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = {
                            otpSent = false
                            otp = ""
                            message = null
                        }) { Text("Use a different email", color = GlassWhite.copy(alpha = 0.68f)) }
                    } else {
                        Text(
                            "Choose a strong password. It will be saved only after the verified Supabase session is confirmed.",
                            color = GlassWhite.copy(alpha = 0.67f),
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; error = null },
                            modifier = Modifier.fillMaxWidth().testTag("auth_new_password_field"),
                            label = { Text("New password (8+ characters)") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Violet) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = authFieldColors()
                        )
                        OutlinedTextField(
                            value = confirmation,
                            onValueChange = { confirmation = it; error = null },
                            modifier = Modifier.fillMaxWidth().testTag("auth_confirm_password_field"),
                            label = { Text("Confirm password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Violet) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = authFieldColors()
                        )
                        Button(
                            onClick = {
                                error = when {
                                    !verified -> "Verify your email before setting a password."
                                    password.length < 8 -> "Use at least 8 characters."
                                    password != confirmation -> "Passwords do not match."
                                    else -> null
                                }
                                if (error == null) scope.launch {
                                    loading = true
                                    SupabaseClient.updatePassword(password)
                                        .onSuccess {
                                            if (mode == AuthMode.SIGN_UP) {
                                                enterApp(email.trim())
                                            } else {
                                                SupabaseClient.clearSession()
                                                mode = AuthMode.SIGN_IN
                                                password = ""
                                                confirmation = ""
                                                otp = ""
                                                otpSent = false
                                                verified = false
                                                message = "Password updated. Sign in with your new password."
                                            }
                                        }
                                        .onFailure { error = it.message ?: "Could not update your password." }
                                    loading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("auth_set_password_button"),
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB8F3F4), contentColor = Midnight)
                        ) {
                            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Midnight, strokeWidth = 2.dp)
                            else Text(if (mode == AuthMode.SIGN_UP) "Set password & continue" else "Update password", fontWeight = FontWeight.Bold)
                        }
                    }

                    message?.let {
                        Text(it, color = Cyan, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    (error ?: viewModelError)?.let {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x44FF6577),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x88FF91A0))
                        ) {
                            Text(
                                it,
                                color = Color(0xFFFFCFD4),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Secure authentication powered by Supabase",
                color = GlassWhite.copy(alpha = 0.45f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Cyan,
    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
    focusedLabelColor = Cyan,
    unfocusedLabelColor = GlassWhite.copy(alpha = 0.57f),
    cursorColor = Cyan,
    focusedLeadingIconColor = Cyan,
    unfocusedLeadingIconColor = Violet,
    focusedContainerColor = Color.White.copy(alpha = 0.035f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.025f),
    disabledTextColor = GlassWhite.copy(alpha = 0.65f),
    disabledBorderColor = Color.White.copy(alpha = 0.1f),
    disabledLabelColor = GlassWhite.copy(alpha = 0.4f)
)
