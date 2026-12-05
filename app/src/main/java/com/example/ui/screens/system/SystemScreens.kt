package com.example.ui.screens.system

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppGate
import com.example.ui.viewmodel.CloudController
import kotlinx.coroutines.launch

/** Full-screen, non-dismissible screens shown instead of the app. Back button is swallowed. */
@Composable
fun SystemGateHost(gate: AppGate, cloud: CloudController) {
    BackHandler(enabled = true) { /* non-dismissible */ }
    val cfg by cloud.config.collectAsState()
    val ctx = LocalContext.current
    when (gate) {
        AppGate.FORCE_UPDATE -> GateLayout(
            icon = Icons.Default.SystemUpdate, tint = ZentroCyan, title = "अपडेट ज़रूरी है",
            message = cfg?.updateMessage.orEmpty().ifBlank { "ऐप का नया वर्ज़न आ गया है। जारी रखने के लिए अपडेट करें।" },
            footer = "आपका वर्ज़न: ${cloud.myVersionCode}  •  नया वर्ज़न: ${cfg?.latestVersionCode ?: "-"}"
        ) {
            Button(
                onClick = {
                    val url = cfg?.apkDownloadUrl.orEmpty()
                    if (url.isNotBlank()) {
                        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ZentroCyan, contentColor = Color.Black)
            ) { Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text("अभी अपडेट करें", fontWeight = FontWeight.Bold) }
        }

        AppGate.BANNED -> GateLayout(
            icon = Icons.Default.Block, tint = ZentroNeonPink, title = "अकाउंट ब्लॉक है",
            message = "आपका अकाउंट/डिवाइस इस ऐप से ब्लॉक कर दिया गया है." +
                    (cloud.banReason.takeIf { it.isNotBlank() && it != "Banned" }?.let { "\nकारण: $it" } ?: ""),
            footer = ""
        ) {}

        AppGate.MAINTENANCE -> MaintenanceScreen(cfg?.maintenanceMessage.orEmpty(), cloud)
        AppGate.OPEN -> Unit
    }
}

@Composable
private fun MaintenanceScreen(message: String, cloud: CloudController) {
    var taps by remember { mutableIntStateOf(0) }
    var showToken by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    GateLayout(
        icon = Icons.Default.Build, tint = ZentroGold, title = "Maintenance",
        message = message.ifBlank { "ऐप पर मेंटेनेंस चल रहा है। कृपया कुछ देर बाद आएँ।" },
        footer = "",
        iconModifier = Modifier.clickable { taps++; if (taps >= 5) { taps = 0; showToken = true } }
    ) {
        OutlinedButton(onClick = { cloud.refreshNow() }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
            Text("दोबारा जाँचें", color = Color.White)
        }
    }
    if (showToken) {
        var token by remember { mutableStateOf("") }
        var err by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showToken = false },
            title = { Text("Admin Token") },
            text = {
                Column {
                    OutlinedTextField(token, { token = it }, singleLine = true, label = { Text("Token") })
                    if (err.isNotBlank()) Text(err, color = ZentroNeonPink, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        if (cloud.verifyAndSaveAdminToken(token)) showToken = false else err = "गलत token"
                    }
                }) { Text("Verify") }
            },
            dismissButton = { TextButton(onClick = { showToken = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GateLayout(
    icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, message: String, footer: String,
    iconModifier: Modifier = Modifier, actions: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(ZentroBackground).statusBarsPadding().navigationBarsPadding().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = tint, modifier = iconModifier.size(72.dp))
        Spacer(Modifier.height(20.dp))
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(message, color = ZentroTextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        actions()
        if (footer.isNotBlank()) { Spacer(Modifier.height(14.dp)); Text(footer, color = ZentroTextSecondary, fontSize = 11.sp) }
    }
}

/** Shows each new admin broadcast once. */
@Composable
fun BroadcastDialogHost(cloud: CloudController) {
    val b by cloud.pendingBroadcast.collectAsState()
    b?.let {
        AlertDialog(
            onDismissRequest = { cloud.markBroadcastSeen() },
            icon = { Icon(Icons.Default.Campaign, null, tint = ZentroGold) },
            title = { Text(it.title) },
            text = { Text(it.message) },
            confirmButton = { TextButton(onClick = { cloud.markBroadcastSeen() }) { Text("ठीक है") } }
        )
    }
}
