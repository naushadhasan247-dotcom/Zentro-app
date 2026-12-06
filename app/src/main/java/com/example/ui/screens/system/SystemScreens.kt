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

/** Full-screen, non-dismissible screens shown instead of the app. Back button is swallowed. */
@Composable
fun SystemGateHost(gate: AppGate, cloud: CloudController) {
    BackHandler(enabled = true) { /* non-dismissible */ }
    val cfg by cloud.config.collectAsState()
    val ctx = LocalContext.current
    when (gate) {
        AppGate.FORCE_UPDATE -> GateLayout(
            icon = Icons.Default.SystemUpdate, tint = ZentroCyan, title = "Update required",
            message = cfg?.updateMessage.orEmpty().ifBlank { "A new version is available. Update to continue." },
            footer = "Installed: ${cloud.myVersionCode} • Minimum required: ${cfg?.minRequiredVersion ?: "-"}"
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
            ) { Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text("Update Now", fontWeight = FontWeight.Bold) }
        }

        AppGate.BANNED -> GateLayout(
            icon = Icons.Default.Block, tint = ZentroNeonPink, title = "Account restricted",
            message = "This account or device is restricted from using the app." +
                    (cloud.banReason.takeIf { it.isNotBlank() && it != "Banned" }?.let { "\nReason: $it" } ?: ""),
            footer = ""
        ) {}

        AppGate.MAINTENANCE -> MaintenanceScreen(cfg?.maintenanceMessage.orEmpty(), cloud)
        AppGate.OPEN -> Unit
    }
}

@Composable
private fun MaintenanceScreen(message: String, cloud: CloudController) {
    GateLayout(
        icon = Icons.Default.Build, tint = ZentroGold, title = "Maintenance",
        message = message.ifBlank { "The app is under maintenance. Please try again later." },
        footer = "",
        iconModifier = Modifier
    ) {
        OutlinedButton(onClick = { cloud.refreshNow() }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Check again", color = Color.White)
        }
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
            confirmButton = { TextButton(onClick = { cloud.markBroadcastSeen() }) { Text("OK") } }
        )
    }
}
