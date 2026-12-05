package com.example.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.User
import com.example.ui.components.ZentroOfficialLogo
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

// Premium Luxury Color Accents
private val LuxuryDarkBg = Color(0xFF07080D)
private val LuxuryCardBg = Color(0xFF0F111A)
private val LuxuryCardBorder = Color(0xFF1E2336)
private val NeonCyan = Color(0xFF00E5FF)
private val NeonMagenta = Color(0xFFFF2A85)
private val NeonGold = Color(0xFFFFD700)
private val GoogleBlue = Color(0xFF4285F4)
private val GoogleRed = Color(0xFFEA4335)
private val GoogleYellow = Color(0xFFFBBC05)
private val GoogleGreen = Color(0xFF34A853)

/**
 * Clean, Premium Luxury Welcome & Authentication Screen
 * Featuring:
 * 1. Clean, dark, luxury static background layout (no animated wave canvas loops, no black screen).
 * 2. Two prominent primary login options: "Google Sign-In" and "Instagram Sign-In".
 * 3. Complete VIP Admin credentials & 100M Faction access for noushadalam5507@gmail.com.
 * 4. Expandable secondary authentication methods (Facebook Meta API, Mobile, Username, Password Reset).
 */
@Composable
fun AuthScreen(
    viewModel: ZentroViewModel,
    onAuthSuccess: () -> Unit
) {
    val deviceId = viewModel.deviceHardwareId

    LaunchedEffect(deviceId) {
        viewModel.refreshDeviceAccountCount(deviceId)
    }

    val deviceAccountCount by viewModel.deviceAccountCount.collectAsState()
    val isAuthLoading by viewModel.isAuthLoading.collectAsState()
    val authError by viewModel.authError.collectAsState()

    var showMoreOptions by remember { mutableStateOf(false) }
    var selectedSecondaryTab by remember { mutableStateOf("mobile") }

    // Google Sign-In state
    var showCustomGoogleInput by remember { mutableStateOf(false) }
    var customGoogleEmail by remember { mutableStateOf(User.VIP_EMAIL) }

    // Instagram Sign-In state
    var showCustomInstaInput by remember { mutableStateOf(false) }
    var customInstaHandle by remember { mutableStateOf("noushadalam5507") }

    // Secondary sign-in states
    var isSignUpMode by remember { mutableStateOf(false) }
    var isForgotPasswordMode by remember { mutableStateOf(false) }
    var mobileInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var displayNameInput by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    var facebookIdInput by remember { mutableStateOf("") }
    var facebookNameInput by remember { mutableStateOf("") }

    val securityQuestions = listOf(
        "आपका पसंदीदा गेम क्या है? (Favorite Game?)",
        "बचपन का उपनाम क्या है? (Childhood Nickname?)",
        "पहला स्कूल कौन सा था? (First School?)",
        "पसंदीदा मूवी कौन सी है? (Favorite Movie?)"
    )
    var selectedQuestion by remember { mutableStateOf(securityQuestions[0]) }
    var isQuestionDropdownExpanded by remember { mutableStateOf(false) }
    var securityAnswerInput by remember { mutableStateOf("") }
    var newPasswordRecoveryInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        LuxuryDarkBg,
                        Color(0xFF0C0E16),
                        LuxuryDarkBg
                    )
                )
            )
    ) {
        // Soft Static Luxury Ambient Vignette (No animation loops, 100% stable)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Top soft ambient indigo aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1E2648).copy(alpha = 0.22f),
                        Color(0xFF101426).copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(width * 0.5f, height * 0.20f),
                    radius = width * 0.75f
                ),
                radius = width * 0.75f,
                center = Offset(width * 0.5f, height * 0.20f)
            )

            // Bottom soft ambient magenta aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF281024).copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(width * 0.5f, height * 0.82f),
                    radius = width * 0.65f
                ),
                radius = width * 0.65f,
                center = Offset(width * 0.5f, height * 0.82f)
            )
        }

        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // ==============================================================
            // BRANDING HEADER
            // ==============================================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                ZentroOfficialLogo(size = 46.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "NESTROFLOX",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NeonGold.copy(alpha = 0.18f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonGold)
                        ) {
                            Text(
                                text = "👑 VIP ADMIN",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = NeonGold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "4K Studio • Silicon Systems Architecture",
                        fontSize = 11.sp,
                        color = Color(0xFF9AA7C2)
                    )
                }
            }

            // Hardware Guard & Security Status Capsule
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF111422),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1E2840))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Hardware Guard: ${deviceId.take(8)}***",
                            fontSize = 11.sp,
                            color = Color(0xFFCAD4E8)
                        )
                    }
                    Text(
                        text = "Device Slots: $deviceAccountCount/2",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (deviceAccountCount >= 2) Color(0xFFFF5252) else NeonCyan
                    )
                }
            }

            // Error Banner if any
            authError?.let { err ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x30FF1744),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF1744))
                ) {
                    Text(
                        text = "⚠️ $err",
                        fontSize = 12.sp,
                        color = Color(0xFFFF8A80),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Text(
                text = "Welcome to Nestroflox",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Text(
                text = "Sign in to access 4K Studio, Feats, Faction network, and Admin control.",
                fontSize = 12.5.sp,
                color = Color(0xFF8E9BAE),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            // ==============================================================
            // OPTION 1: PROMINENT GOOGLE SIGN-IN
            // ==============================================================
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        viewModel.loginWithGoogle(customGoogleEmail) {
                            onAuthSuccess()
                        }
                    }
                    .testTag("google_signin_button")
                    .testTag("direct_google_signin_button"),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFE0E5EE)),
                shadowElevation = 4.dp
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // 4-Color Google "G" Emblem
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF1F3F4)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "G",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                color = GoogleBlue
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = "Sign In with Google",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F1F1F)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "👑 Instant VIP Admin: $customGoogleEmail",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF5F6368)
                        )
                    }
                }
            }

            // Optional toggle to change Google email
            Row(
                modifier = Modifier
                    .clickable { showCustomGoogleInput = !showCustomGoogleInput }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showCustomGoogleInput) "Hide custom Google account" else "Switch Google Account / Change Email",
                    fontSize = 11.sp,
                    color = NeonCyan,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = if (showCustomGoogleInput) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = showCustomGoogleInput) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customGoogleEmail,
                        onValueChange = { customGoogleEmail = it },
                        label = { Text("Google Account Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color(0xFF333E56),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }
            }

            // ==============================================================
            // OPTION 2: PROMINENT INSTAGRAM SIGN-IN
            // ==============================================================
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        viewModel.loginWithInstagram(customInstaHandle) {
                            onAuthSuccess()
                        }
                    }
                    .testTag("instagram_signin_button")
                    .testTag("instagram_graph_login_button"),
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFFF3B80).copy(alpha = 0.7f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF833AB4),
                                    Color(0xFFFD1D1D),
                                    Color(0xFFFCAF45)
                                )
                            )
                        )
                        .padding(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = "Sign In with Instagram",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Connect via Instagram Graph API • 4K Creator Sync",
                            fontSize = 10.5.sp,
                            color = Color.White.copy(alpha = 0.90f)
                        )
                    }
                }
            }

            // Optional toggle to change Instagram handle
            Row(
                modifier = Modifier
                    .clickable { showCustomInstaInput = !showCustomInstaInput }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showCustomInstaInput) "Hide Instagram Handle input" else "Change Instagram Handle (@$customInstaHandle)",
                    fontSize = 11.sp,
                    color = NeonMagenta,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = if (showCustomInstaInput) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = NeonMagenta,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = showCustomInstaInput) {
                OutlinedTextField(
                    value = customInstaHandle,
                    onValueChange = { customInstaHandle = it },
                    label = { Text("Instagram Handle") },
                    placeholder = { Text("उदा: @noushad_creator") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonMagenta,
                        unfocusedBorderColor = Color(0xFF333E56),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            }

            // VIP ADMIN 1-TAP QUICK ACCESS
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        viewModel.loginUser(User.VIP_EMAIL)
                        onAuthSuccess()
                    }
                    .testTag("vip_quick_login_button"),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF141322),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, NeonGold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "👑",
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "VIP Admin 1-Tap Access (100M Faction & Crown)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonGold
                    )
                }
            }

            // ==============================================================
            // EXPANDABLE SECTION: MORE SIGN-IN & SECURITY OPTIONS
            // ==============================================================
            HorizontalDivider(color = Color(0xFF1A2136), modifier = Modifier.padding(vertical = 4.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showMoreOptions = !showMoreOptions },
                shape = RoundedCornerShape(14.dp),
                color = LuxuryCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, LuxuryCardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = Color(0xFF8897B5),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "More Sign-In & Recovery Options (Mobile, FB, Password)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFCAD4E8)
                        )
                    }
                    Icon(
                        imageVector = if (showMoreOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = Color(0xFF8897B5),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showMoreOptions) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LuxuryCardBg, RoundedCornerShape(14.dp))
                        .border(1.dp, LuxuryCardBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Method Switch Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF121522))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = { selectedSecondaryTab = "mobile" },
                            modifier = Modifier.weight(1f).height(34.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedSecondaryTab == "mobile") NeonCyan else Color.Transparent
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                "Mobile",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedSecondaryTab == "mobile") Color.Black else Color.White
                            )
                        }

                        Button(
                            onClick = { selectedSecondaryTab = "facebook" },
                            modifier = Modifier.weight(1f).height(34.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedSecondaryTab == "facebook") Color(0xFF1877F2) else Color.Transparent
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                "Facebook",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Button(
                            onClick = { selectedSecondaryTab = "username" },
                            modifier = Modifier.weight(1f).height(34.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedSecondaryTab == "username") NeonMagenta else Color.Transparent
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                "Username",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    // TAB A: MOBILE NUMBER & PASSWORD
                    if (selectedSecondaryTab == "mobile") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF16192A), RoundedCornerShape(8.dp))
                                    .padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = { isSignUpMode = false; isForgotPasswordMode = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        "Sign In",
                                        fontWeight = if (!isSignUpMode && !isForgotPasswordMode) FontWeight.Bold else FontWeight.Normal,
                                        color = if (!isSignUpMode && !isForgotPasswordMode) NeonCyan else Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                                TextButton(
                                    onClick = { isSignUpMode = true; isForgotPasswordMode = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        "Sign Up",
                                        fontWeight = if (isSignUpMode) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSignUpMode) NeonMagenta else Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            if (!isSignUpMode && !isForgotPasswordMode) {
                                OutlinedTextField(
                                    value = mobileInput,
                                    onValueChange = { mobileInput = it.filter { ch -> ch.isDigit() || ch == '+' } },
                                    label = { Text("Mobile Number") },
                                    leadingIcon = { Icon(Icons.Default.PhoneInTalk, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it },
                                    label = { Text("Password") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp)) },
                                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        if (mobileInput.isBlank() || passwordInput.isBlank()) {
                                            viewModel.showToast("कृपया मोबाइल नंबर और पासवर्ड दर्ज करें")
                                            return@Button
                                        }
                                        viewModel.loginWithMobile(mobileInput, passwordInput) {
                                            onAuthSuccess()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                                ) {
                                    Text("Sign In with Mobile", color = Color.Black, fontWeight = FontWeight.Bold)
                                }

                                TextButton(
                                    onClick = { isForgotPasswordMode = true },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text("Forgot Password? Reset via Security Question", fontSize = 11.sp, color = NeonCyan)
                                }
                            }

                            if (isSignUpMode) {
                                OutlinedTextField(
                                    value = displayNameInput,
                                    onValueChange = { displayNameInput = it },
                                    label = { Text("Full Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = mobileInput,
                                    onValueChange = { mobileInput = it.filter { ch -> ch.isDigit() || ch == '+' } },
                                    label = { Text("Mobile Number") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it },
                                    label = { Text("Password") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = securityAnswerInput,
                                    onValueChange = { securityAnswerInput = it },
                                    label = { Text("Security Question: ${selectedQuestion.take(24)}...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        if (mobileInput.isBlank() || passwordInput.length < 6) {
                                            viewModel.showToast("कृपया वैध मोबाइल नंबर और कम से कम 6 अक्षर का पासवर्ड दर्ज करें")
                                            return@Button
                                        }
                                        viewModel.registerWithMobile(
                                            mobileNumber = mobileInput,
                                            password = passwordInput,
                                            displayName = displayNameInput,
                                            securityQuestion = selectedQuestion,
                                            securityAnswer = securityAnswerInput
                                        ) {
                                            onAuthSuccess()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta)
                                ) {
                                    Text("Complete Mobile Registration", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (isForgotPasswordMode) {
                                OutlinedTextField(
                                    value = mobileInput,
                                    onValueChange = { mobileInput = it },
                                    label = { Text("Registered Mobile Number") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = securityAnswerInput,
                                    onValueChange = { securityAnswerInput = it },
                                    label = { Text("Security Answer") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = newPasswordRecoveryInput,
                                    onValueChange = { newPasswordRecoveryInput = it },
                                    label = { Text("New Password (min 6 chars)") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { isForgotPasswordMode = false },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Cancel", color = Color.White)
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.resetPasswordWithMobile(
                                                mobileNumber = mobileInput,
                                                answer = securityAnswerInput,
                                                newPassword = newPasswordRecoveryInput
                                            ) {
                                                isForgotPasswordMode = false
                                                onAuthSuccess()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                                    ) {
                                        Text("Reset", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // TAB B: FACEBOOK LOGIN (META GRAPH API)
                    if (selectedSecondaryTab == "facebook") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val fbAppId = viewModel.facebookAuthManager.getAppId()
                            val isConfigured = fbAppId.isNotBlank() && !fbAppId.startsWith("$")

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Facebook Meta Graph API",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1877F2)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF1877F2).copy(alpha = 0.2f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1877F2))
                                ) {
                                    Text(
                                        text = if (isConfigured) "App ID: $fbAppId" else "Meta Secure Mode",
                                        fontSize = 9.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = facebookIdInput,
                                onValueChange = { facebookIdInput = it },
                                label = { Text("Facebook User ID / Profile / Email") },
                                placeholder = { Text("उदा: fb_creator या account@facebook.com") },
                                leadingIcon = { Icon(Icons.Default.ThumbUp, contentDescription = null, tint = Color(0xFF1877F2), modifier = Modifier.size(16.dp)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = facebookNameInput,
                                onValueChange = { facebookNameInput = it },
                                label = { Text("Display Name (Optional)") },
                                placeholder = { Text("उदा: MD Naushad Alam") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    val fbId = facebookIdInput.ifEmpty { "facebook_creator" }
                                    viewModel.loginWithFacebook(fbId, facebookNameInput) {
                                        onAuthSuccess()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("facebook_login_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1877F2))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ThumbUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Continue with Facebook (Meta API)", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }

                    // TAB C: USERNAME & PASSWORD
                    if (selectedSecondaryTab == "username") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            var usernameInput by remember { mutableStateOf("") }

                            OutlinedTextField(
                                value = usernameInput,
                                onValueChange = { usernameInput = it },
                                label = { Text("Username") },
                                leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null, tint = NeonMagenta, modifier = Modifier.size(16.dp)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    if (usernameInput.isBlank() || passwordInput.isBlank()) {
                                        viewModel.showToast("कृपया उपयोगकर्ता नाम और पासवर्ड दर्ज करें")
                                        return@Button
                                    }
                                    viewModel.loginWithUsername(usernameInput, passwordInput) {
                                        onAuthSuccess()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(42.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta)
                            ) {
                                Text("Sign In with Username", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Loading overlay
        if (isAuthLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = NeonCyan)
            }
        }
    }
}
