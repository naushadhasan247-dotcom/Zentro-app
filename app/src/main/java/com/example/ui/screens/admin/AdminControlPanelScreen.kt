package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.User
import com.example.data.remote.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CardBg = Color(0xFF0E111A)
private val CardBorder = Color(0xFF1F263B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminControlPanelScreen(viewModel: ZentroViewModel, onBack: () -> Unit) {
    val cloud = viewModel.cloud
    val verified by cloud.adminVerified.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("👑 VIP ADMIN PANEL", fontSize = 14.sp, fontWeight = FontWeight.Black, color = Color.White)
                        Text(currentUser.email, fontSize = 10.sp, color = ZentroGold)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = Color.White) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0A0A0A))
            )
        },
        containerColor = Color(0xFF050507)
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when {
                !currentUser.isVipAdmin -> Notice("ACCESS DENIED", "यह Supabase-authenticated admin account के लिए उपलब्ध है।")
                !cloud.isConfigured -> Notice(
                    "Supabase सेट नहीं है",
                    "AppConfig.kt में SUPABASE_URL और SUPABASE_ANON_KEY भरें (या GitHub Secrets में डालें), फिर ऐप दोबारा बनाएँ।"
                )
                !verified -> Notice("Admin सत्यापन जारी है", "Supabase आपकी Google sign-in session की जाँच कर रहा है।")
                else -> AdminTabs(viewModel)
            }
        }
    }
}

@Composable
private fun Notice(title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Lock, null, tint = ZentroNeonPink, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text(body, color = ZentroTextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun AdminTabs(vm: ZentroViewModel) {
    val tabs = listOf("Stats", "Users", "Reels", "Broadcast", "System", "Calls", "Reports")
    var tab by remember { mutableIntStateOf(0) }
    val token = ""
    val toast: (String) -> Unit = { vm.showToast(it) }
    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab, containerColor = Color(0xFF0A0A0A), contentColor = ZentroGold, edgePadding = 8.dp) {
            tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, fontSize = 12.sp) }) }
        }
        when (tab) {
            0 -> StatsTab(token)
            1 -> UsersTab(token, toast)
            2 -> ReelsTab(vm, token, toast)
            3 -> BroadcastTab(token, toast)
            4 -> SystemTab(vm, token, toast)
            5 -> CallsTab(vm, token, toast)
            else -> ReportsTab(token, toast)
        }
    }
}

// ----------------------------------------------------------------- STATS
@Composable
private fun StatsTab(token: String) {
    var stats by remember { mutableStateOf(AdminStats()) }
    var online by remember { mutableStateOf<List<RemoteProfile>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            CloudRepository.adminStats(token).onSuccess { stats = it; error = "" }.onFailure { error = it.message.orEmpty() }
            CloudRepository.adminUsers(token, "", true).onSuccess { online = it }
            delay(15_000)
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Spacer(Modifier.height(6.dp)) }
        if (error.isNotBlank()) item { Text("⚠ $error", color = ZentroNeonPink, fontSize = 12.sp) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(Modifier.weight(1f), "कुल यूज़र्स", stats.totalUsers.toString(), ZentroCyan)
                StatCard(Modifier.weight(1f), "आज के नए", stats.newToday.toString(), ZentroGreen)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(Modifier.weight(1f), "अभी Online", stats.onlineNow.toString(), ZentroGold)
                StatCard(Modifier.weight(1f), "Banned", stats.banned.toString(), ZentroNeonPink)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(Modifier.weight(1f), "Reels", stats.reels.toString(), ZentroPurple)
                StatCard(Modifier.weight(1f), "Open Reports", stats.openReports.toString(), ZentroNeonPink)
            }
        }
        item { Text("ONLINE USERS (${online.size})", color = Color(0xFF8A94A6), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        items(online, key = { it.id }) { u ->
            Surface(shape = RoundedCornerShape(12.dp), color = CardBg, border = BorderStroke(1.dp, CardBorder)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(ZentroGreen))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(u.fullName.ifBlank { u.username }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("@${u.username}", color = ZentroTextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatCard(modifier: Modifier, label: String, value: String, accent: Color) {
    Surface(modifier, shape = RoundedCornerShape(14.dp), color = CardBg, border = BorderStroke(1.dp, CardBorder)) {
        Column(Modifier.padding(12.dp)) {
            Text(label, color = ZentroTextSecondary, fontSize = 11.sp)
            Text(value, color = accent, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ----------------------------------------------------------------- USERS
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UsersTab(token: String, toast: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var onlineOnly by remember { mutableStateOf(false) }
    var users by remember { mutableStateOf<List<RemoteProfile>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<RemoteProfile?>(null) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(query, onlineOnly, reload) {
        delay(300)
        CloudRepository.adminUsers(token, query.trim(), onlineOnly)
            .onSuccess { users = it; error = "" }.onFailure { error = it.message.orEmpty() }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("नाम / username / email खोजें") })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = onlineOnly, onCheckedChange = { onlineOnly = it })
            Spacer(Modifier.width(8.dp)); Text("सिर्फ़ Online", color = Color.White, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { reload++ }) { Text("Refresh") }
        }
        if (error.isNotBlank()) Text("⚠ $error", color = ZentroNeonPink, fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(users, key = { it.id }) { u ->
                Surface(shape = RoundedCornerShape(14.dp), color = CardBg, border = BorderStroke(1.dp, CardBorder), onClick = { selected = u }) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(if (u.online) ZentroGreen else Color(0xFF4B5563)))
                            Spacer(Modifier.width(8.dp))
                            Text(u.fullName.ifBlank { u.username }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Text("@${u.username} • ${u.email}", color = ZentroTextSecondary, fontSize = 11.sp)
                        Text("Followers ${u.followers} • Following ${u.following} • Posts ${u.posts}", color = ZentroTextSecondary, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (u.isBanned) Tag("BANNED", ZentroNeonPink)
                            if (u.isPro) Tag("PRO", ZentroPurple)
                            if (u.isVerified) Tag("✔ BLUE", ZentroCyan)
                            if (u.isGoldVip) Tag("GOLD VIP", ZentroGold)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    selected?.let { u ->
        ManageUserDialog(u, token, toast, onClose = { selected = null }, onChanged = { reload++ })
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = color.copy(alpha = 0.15f), border = BorderStroke(1.dp, color)) {
        Text(text, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value, { onChange(it.filter { c -> c.isDigit() }) }, singleLine = true, label = { Text(label, fontSize = 11.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageUserDialog(u: RemoteProfile, token: String, toast: (String) -> Unit, onClose: () -> Unit, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var pro by remember { mutableStateOf(u.isPro) }
    var blue by remember { mutableStateOf(u.isVerified) }
    var gold by remember { mutableStateOf(u.isGoldVip) }
    var followers by remember { mutableStateOf("") }
    var likes by remember { mutableStateOf("") }
    var views by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var blockDevice by remember { mutableStateOf(true) }

    fun <T> act(okMsg: String, block: suspend () -> Result<T>) {
        scope.launch {
            block().onSuccess { toast(okMsg); onChanged() }.onFailure { toast("❌ ${it.message}") }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${u.fullName.ifBlank { u.username }} (@${u.username})", fontSize = 15.sp) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("Badges & Pro", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    SwitchRow("Pro Mode (is_pro)", pro) { pro = it }
                    SwitchRow("Verified Blue Tick", blue) { blue = it }
                    SwitchRow("Golden VIP Badge", gold) { gold = it }
                    Button(onClick = { act("✅ Badges सेव हुए") { CloudRepository.adminSetFlags(token, u.id, pro, blue, gold) } },
                        modifier = Modifier.fillMaxWidth()) { Text("Save Badges") }
                }
                item {
                    Text("Followers Booster (अभी: ${u.followers})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    NumField("Followers", followers, { followers = it }, Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { followers.toLongOrNull()?.let { v -> act("✅ +$v followers") { CloudRepository.adminBoostFollowers(token, u.id, v, false) } } },
                            modifier = Modifier.weight(1f)) { Text("Add +") }
                        OutlinedButton(onClick = { followers.toLongOrNull()?.let { v -> act("✅ Followers = $v") { CloudRepository.adminBoostFollowers(token, u.id, v, true) } } },
                            modifier = Modifier.weight(1f)) { Text("Set =") }
                    }
                }
                item {
                    Text("Likes & Views (इस यूज़र की सभी Reels पर)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField("Likes", likes, { likes = it }, Modifier.weight(1f))
                        NumField("Views", views, { views = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { act("✅ Likes/Views बढ़ाए") { CloudRepository.adminBoostReels(token, u.id, null, likes.toLongOrNull() ?: 0, views.toLongOrNull() ?: 0, false) } },
                            modifier = Modifier.weight(1f)) { Text("Add +") }
                        OutlinedButton(onClick = { act("✅ Likes/Views सेट हुए") { CloudRepository.adminBoostReels(token, u.id, null, likes.toLongOrNull() ?: 0, views.toLongOrNull() ?: 0, true) } },
                            modifier = Modifier.weight(1f)) { Text("Set =") }
                    }
                }
                item {
                    Text(if (u.isBanned) "यह यूज़र Banned है" else "Block / Ban", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ZentroNeonPink)
                    if (!u.isBanned) {
                        OutlinedTextField(reason, { reason = it }, label = { Text("कारण (optional)") }, modifier = Modifier.fillMaxWidth())
                        SwitchRow("Device भी ब्लॉक करें", blockDevice) { blockDevice = it }
                        Button(onClick = { act("🚫 Banned") { CloudRepository.adminSetBan(token, u.id, true, reason, blockDevice) } },
                            colors = ButtonDefaults.buttonColors(containerColor = ZentroNeonPink), modifier = Modifier.fillMaxWidth()) { Text("Ban User") }
                    } else {
                        Button(onClick = { act("✅ Unbanned") { CloudRepository.adminSetBan(token, u.id, false, "", false) } },
                            modifier = Modifier.fillMaxWidth()) { Text("Unban (device भी खुलेगा)") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } }
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ----------------------------------------------------------------- REELS
@Composable
private fun ReelsTab(vm: ZentroViewModel, token: String, toast: (String) -> Unit) {
    val me by vm.currentUser.collectAsState()
    val reels by vm.reels.collectAsState()
    val cloudReels = reels.filter { it.id.startsWith("cl_") }
    val scope = rememberCoroutineScope()
    var author by remember(me.id) { mutableStateOf(me.id) }
    var caption by remember { mutableStateOf("") }
    var video by remember { mutableStateOf("") }
    var thumb by remember { mutableStateOf("") }
    var audio by remember { mutableStateOf("") }
    var likes by remember { mutableStateOf("") }
    var views by remember { mutableStateOf("") }
    var boostFor by remember { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("नई Reel डालें", color = Color.White, fontWeight = FontWeight.Bold)
            OutlinedTextField(author, { author = it }, label = { Text("Author user id") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(caption, { caption = it }, label = { Text("Caption") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(video, { video = it }, label = { Text("Video URL (Cloudinary / R2)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(thumb, { thumb = it }, label = { Text("Thumbnail URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(audio, { audio = it }, label = { Text("Audio title (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Start likes", likes, { likes = it }, Modifier.weight(1f))
                NumField("Start views", views, { views = it }, Modifier.weight(1f))
            }
            Button(
                enabled = video.isNotBlank() && author.isNotBlank(),
                onClick = {
                    scope.launch {
                        CloudRepository.adminAddReel(token, author.trim(), caption, video.trim(), thumb.trim(), audio,
                            likes.toLongOrNull() ?: 0, views.toLongOrNull() ?: 0)
                            .onSuccess { toast("✅ Reel पोस्ट हो गई"); caption = ""; video = ""; thumb = ""; vm.cloud.refreshNow() }
                            .onFailure { toast("❌ ${it.message}") }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Post Reel") }
            Spacer(Modifier.height(6.dp))
            Text("CLOUD REELS (${cloudReels.size})", color = Color(0xFF8A94A6), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        items(cloudReels, key = { it.id }) { r ->
            Surface(shape = RoundedCornerShape(12.dp), color = CardBg, border = BorderStroke(1.dp, CardBorder)) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text("@${r.authorHandle}: ${r.caption.take(60)}", color = Color.White, fontSize = 12.sp)
                    Text("❤ ${r.likesCount}   👁 ${r.viewsCount}", color = ZentroTextSecondary, fontSize = 11.sp)
                    Row {
                        TextButton(onClick = { boostFor = r.id }) { Text("Boost") }
                        TextButton(onClick = {
                            scope.launch {
                                CloudRepository.adminDeleteReel(token, r.id)
                                    .onSuccess { toast("🗑 Reel हटा दी"); vm.cloud.refreshNow() }
                                    .onFailure { toast("❌ ${it.message}") }
                            }
                        }) { Text("Delete", color = ZentroNeonPink) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    boostFor?.let { id ->
        var l by remember { mutableStateOf("") }
        var v by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { boostFor = null },
            title = { Text("Reel Boost") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Likes", l, { l = it }, Modifier.weight(1f)); NumField("Views", v, { v = it }, Modifier.weight(1f))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        CloudRepository.adminBoostReels(token, null, id, l.toLongOrNull() ?: 0, v.toLongOrNull() ?: 0, false)
                            .onSuccess { toast("✅ बढ़ा दिए"); vm.cloud.refreshNow() }.onFailure { toast("❌ ${it.message}") }
                        boostFor = null
                    }
                }) { Text("Add +") }
            },
            dismissButton = { TextButton(onClick = { boostFor = null }) { Text("Cancel") } }
        )
    }
}

// ----------------------------------------------------------------- BROADCAST
@Composable
private fun BroadcastTab(token: String, toast: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("24") }
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Global Broadcast", color = Color.White, fontWeight = FontWeight.Bold)
        Text("हर यूज़र के ऐप में एक बार पॉप-अप के रूप में दिखेगा (ऐप खुला हो तो ~45 सेकंड में)।", color = ZentroTextSecondary, fontSize = 12.sp)
        OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(message, { message = it }, label = { Text("Notice / Announcement") }, modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp))
        NumField("कितने घंटे दिखे (0 = हमेशा)", hours, { hours = it }, Modifier.fillMaxWidth())
        Button(enabled = message.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
            scope.launch {
                CloudRepository.adminPostBroadcast(token, title, message, hours.toIntOrNull() ?: 24)
                    .onSuccess { toast("📢 सभी यूज़र्स को भेज दिया"); message = "" }.onFailure { toast("❌ ${it.message}") }
            }
        }) { Text("सभी को भेजें") }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            scope.launch { CloudRepository.adminClearBroadcasts(token).onSuccess { toast("✅ पुराने notices बंद") }.onFailure { toast("❌ ${it.message}") } }
        }) { Text("सारे Active Notices बंद करें") }
    }
}

// ----------------------------------------------------------------- SYSTEM (maintenance / force update / bad words)
@Composable
private fun SystemTab(vm: ZentroViewModel, token: String, toast: (String) -> Unit) {
    val cfg by vm.cloud.config.collectAsState()
    val scope = rememberCoroutineScope()
    val base = cfg ?: RemoteConfig()
    var maint by remember(cfg) { mutableStateOf(base.maintenanceMode) }
    var maintMsg by remember(cfg) { mutableStateOf(base.maintenanceMessage) }
    var force by remember(cfg) { mutableStateOf(base.forceUpdate) }
    var code by remember(cfg) { mutableStateOf(base.latestVersionCode.toString()) }
    var apk by remember(cfg) { mutableStateOf(base.apkDownloadUrl) }
    var updMsg by remember(cfg) { mutableStateOf(base.updateMessage) }
    var bad by remember(cfg) { mutableStateOf(base.badWords) }

    LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Maintenance Mode", color = Color.White, fontWeight = FontWeight.Bold)
            Text("ON होने पर आम यूज़र्स को Maintenance स्क्रीन दिखेगी; allowlisted Google accounts को Supabase JWT से verify किया जाता है।", color = ZentroTextSecondary, fontSize = 12.sp)
            SwitchRow("Maintenance ON", maint) { maint = it }
            OutlinedTextField(maintMsg, { maintMsg = it }, label = { Text("Maintenance message") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text("Force Update", color = Color.White, fontWeight = FontWeight.Bold)
            Text("इस फ़ोन का version code: ${vm.cloud.myVersionCode}. latest_version_code इससे ज़्यादा हो और Force ON हो तो सब पुराने वर्ज़न पर पूरा-स्क्रीन अपडेट आएगा।", color = ZentroTextSecondary, fontSize = 12.sp)
            SwitchRow("Force update ON", force) { force = it }
            NumField("latest_version_code", code, { code = it }, Modifier.fillMaxWidth())
            OutlinedTextField(apk, { apk = it }, label = { Text("apk_download_url (GitHub Release link)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(updMsg, { updMsg = it }, label = { Text("Update message") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text("Bad-Word Filter (extra शब्द, comma से अलग)", color = Color.White, fontWeight = FontWeight.Bold)
            OutlinedTextField(bad, { bad = it }, label = { Text("word1, word2, ...") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(modifier = Modifier.fillMaxWidth().height(50.dp), onClick = {
                scope.launch {
                    CloudRepository.adminUpdateConfig(token, RemoteConfig(code.toIntOrNull() ?: base.latestVersionCode, force, apk.trim(), updMsg, maint, maintMsg, bad))
                        .onSuccess { toast("✅ Config सेव हो गया"); vm.cloud.refreshNow() }.onFailure { toast("❌ ${it.message}") }
                }
            }) { Text("Save All") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ----------------------------------------------------------------- CALLING
@Composable
private fun CallsTab(vm: ZentroViewModel, token: String, toast: (String) -> Unit) {
    val config by vm.cloud.config.collectAsState()
    val scope = rememberCoroutineScope()
    val saved = config ?: RemoteConfig()
    var mode by remember(config) { mutableStateOf(saved.callingMode) }
    var appId by remember(config) { mutableStateOf(saved.agoraAppId) }
    val validAppId = appId.trim().matches(Regex("[A-Fa-f0-9]{32}"))

    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Call engine", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "WebRTC is the default route and avoids Agora usage charges; Supabase, network, and TURN costs or limits may still apply. Auto can incur Agora charges after fallback.",
                color = ZentroTextSecondary,
                fontSize = 12.sp
            )
        }
        item {
            listOf(
                "WEBRTC" to "WebRTC (default)",
                "AGORA" to "Agora only",
                "AUTO" to "Auto (WebRTC, then Agora)"
            ).forEach { (value, label) ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = mode == value,
                        onClick = { mode = value }
                    )
                    Text(label, color = Color.White, fontSize = 13.sp)
                }
            }
        }
        item {
            OutlinedTextField(
                value = appId,
                onValueChange = { appId = it.trim() },
                label = { Text("Agora App ID") },
                supportingText = {
                    Text(
                        "Public identifier only (32 hex characters). Keep the App Certificate in Supabase Function secrets.",
                        color = ZentroTextSecondary
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (mode != "WEBRTC" && !validAppId) {
                Text("Agora/App ID is required for this mode.", color = ZentroNeonPink, fontSize = 12.sp)
            }
            Text(
                "Deploy the agora-call-token Edge Function and set AGORA_APP_CERTIFICATE as a Supabase Function secret before enabling Agora.",
                color = ZentroTextSecondary,
                fontSize = 11.sp
            )
        }
        item {
            Button(
                enabled = mode == "WEBRTC" || validAppId,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        CloudRepository.adminUpdateCallingConfig(token, mode, appId.trim())
                            .onSuccess {
                                toast("✅ Call settings saved")
                                vm.cloud.refreshNow()
                            }
                            .onFailure { toast("❌ ${it.message}") }
                    }
                }
            ) {
                Text("Save call settings")
            }
        }
    }
}

// ----------------------------------------------------------------- REPORTS
@Composable
private fun ReportsTab(token: String, toast: (String) -> Unit) {
    var items by remember { mutableStateOf<List<ReportItem>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(reload) { CloudRepository.adminReports(token).onSuccess { items = it } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Spacer(Modifier.height(8.dp)); Text("Reported Messages", color = Color.White, fontWeight = FontWeight.Bold) }
        items(items, key = { it.id }) { r ->
            Surface(shape = RoundedCornerShape(12.dp), color = CardBg, border = BorderStroke(1.dp, CardBorder)) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text("[${r.status}] ${r.reportedUserId}", color = ZentroGold, fontSize = 11.sp)
                    Text(r.messageText, color = Color.White, fontSize = 13.sp)
                    if (r.reason.isNotBlank()) Text("कारण: ${r.reason}", color = ZentroTextSecondary, fontSize = 11.sp)
                    if (r.status == "open") Row {
                        TextButton(onClick = { scope.launch { CloudRepository.adminResolveReport(token, r.id, false).onSuccess { reload++ }.onFailure { toast("❌ ${it.message}") } } }) { Text("Dismiss") }
                        TextButton(onClick = { scope.launch { CloudRepository.adminResolveReport(token, r.id, true).onSuccess { toast("🚫 यूज़र Ban"); reload++ }.onFailure { toast("❌ ${it.message}") } } }) { Text("Ban sender", color = ZentroNeonPink) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
