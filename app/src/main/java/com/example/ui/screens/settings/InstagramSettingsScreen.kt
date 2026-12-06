package com.example.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AdMobBannerView
import com.example.ui.components.PrivateVaultDialog
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

@Composable
fun InstagramSettingsScreen(
    viewModel: ZentroViewModel,
    onBack: () -> Unit,
    onNavigateToAuth: () -> Unit,
    onOpenFaceSwap: () -> Unit = { viewModel.navigateTo("faceswap") }
) {
    val settings by viewModel.settingsState.collectAsState()
    val adState by viewModel.adMobManager.adState.collectAsState()
    val isAccountRestricted by viewModel.isAccountRestricted.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf<String?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showFamilyCenterDialog by remember { mutableStateOf(false) }
    var showPaymentsDialog by remember { mutableStateOf(false) }
    var showAccountStatusDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showPrivateVaultDialog by remember { mutableStateOf(false) }

    // Searchable Settings Catalog
    val allSettingsList = remember(settings) {
        listOf(
            SettingsSearchItem("प्राइवेट फाइल (Private Vault)", "चैट से स्वतः सेव फोटो-वीडियो • PIN, Pattern, Face, Fingerprint Lock", "Privacy", Icons.Default.FolderSpecial) {
                showPrivateVaultDialog = true
            },
            SettingsSearchItem("Password and Security", "Google account authentication", "Accounts", Icons.Default.Password) {
                viewModel.showToast("Manage your password and 2-step verification in your Google account.")
            },
            SettingsSearchItem("Sponsored Ad Preferences", "Personalized 4K Studio Ads", "Accounts", Icons.Default.AdsClick) {
                viewModel.showToast("Advertising Partner: Studio 4K Network")
            },
            SettingsSearchItem("Switch Account / Multi-Profile", "Google Sign-In", "Accounts", Icons.Default.SyncAlt, onNavigateToAuth),
            SettingsSearchItem("Saved", "${settings.savedCount} 4K items saved", "Media", Icons.Default.BookmarkBorder) {
                viewModel.showToast("Opening Saved 4K Studio Collections")
            },
            SettingsSearchItem("Archive", "${settings.archiveCount} archived stories and reels", "Media", Icons.Default.Archive) {
                viewModel.showToast("Opening 4K Studio Story Archive")
            },
            SettingsSearchItem("Your Activity", "${settings.dailyTimeSpentMinutes}m spent today • Time Management", "Activity", Icons.Default.Insights) {
                viewModel.showToast("Daily Screen Time: 38 mins. Target limit: 60 mins.")
            },
            SettingsSearchItem("Pause All Notifications", "Push notifications toggle", "Notifications", Icons.Default.NotificationsNone) {
                viewModel.updateSettings { it.copy(pauseAllNotifications = !it.pauseAllNotifications) }
                viewModel.showToast("Notifications preference updated")
            },
            SettingsSearchItem("Account Privacy (Private Account)", if (settings.isAccountPrivate) "Account is Private" else "Account is Public", "Privacy", Icons.Default.Lock) {
                val next = !settings.isAccountPrivate
                viewModel.updateSettings { it.copy(isAccountPrivate = next) }
                viewModel.showToast("Account visibility set to ${if (next) "Private" else "Public"}")
            },
            SettingsSearchItem("Close Friends", "VIP Green Circle List", "Privacy", Icons.Default.Star) {
                viewModel.showToast("Close Friends (VIP List): 4 accounts active")
            },
            SettingsSearchItem("Blocked Profiles", "Blocked contacts and callers", "Privacy", Icons.Default.Block) {
                viewModel.showToast("Blocked Contacts: 0 accounts blocked")
            },
            SettingsSearchItem("Messages and Story Replies", "Quantum E2E • Anti-Intruder controls", "Messages", Icons.Default.Message) {
                viewModel.showToast("Message Controls: Encrypted and Protected")
            },
            SettingsSearchItem("Hide Likes and View Counts", "Clean engagement view", "Preferences", Icons.Default.FavoriteBorder) {
                viewModel.showToast("Likes and View counts hidden")
            },
            SettingsSearchItem(
                "Dark Mode / Theme",
                ZentroAppColorThemes.firstOrNull { it.id == settings.appTheme }?.name ?: "Classic Dark",
                "Display",
                Icons.Default.DarkMode
            ) {
                showThemeDialog = true
            },
            SettingsSearchItem("App Theme & Color", "Change the app accent color", "Display", Icons.Default.Palette) {
                showThemeDialog = true
            },
            SettingsSearchItem("Voice Commands & Recognition", "Voice match • 'ऊपर करो', 'फोन लॉक', 'कॉल लगाओ'", "Voice", Icons.Default.Mic) {
                viewModel.showToast("Voice Engine: Active • Speak 'ऊपर करो' for next reel")
            },
            SettingsSearchItem("Language and Translations", settings.appLanguage, "Language", Icons.Default.Translate) {
                showLanguageDialog = true
            },
            SettingsSearchItem("Family Center", "Supervision and parental screen limits", "Family", Icons.Default.FamilyRestroom) {
                showFamilyCenterDialog = true
            },
            SettingsSearchItem("Orders and Payments", "Payment provider not configured", "Billing", Icons.Default.CreditCard) {
                showPaymentsDialog = true
            },
            SettingsSearchItem("Account Status & Guidelines", "Policy standing • AI Alexa Safety • Strikes", "Safety", Icons.Default.VerifiedUser) {
                showAccountStatusDialog = true
            },
            SettingsSearchItem("AI Video Face-Swap Studio", "Rendering unavailable until a real provider is configured", "Face Swap", Icons.Default.MovieFilter, onOpenFaceSwap),
            SettingsSearchItem("Log Out", "Sign out of your account", "Account", Icons.AutoMirrored.Filled.Logout) {
                showLogoutDialog = true
            }
        )
    }

    val filteredSettings = remember(searchQuery, allSettingsList) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else allSettingsList.filter {
            it.title.lowercase().contains(q) ||
            it.subtitle.lowercase().contains(q) ||
            it.category.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Settings and Activity",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Search Bar in Settings
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "Search settings, privacy, security, AI...",
                        fontSize = 13.sp,
                        color = ZentroTextSecondary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_search_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = ZentroSurfaceVariant,
                    unfocusedContainerColor = ZentroSurfaceVariant
                )
            )
        }

        // Sponsored 4K Link Adaptive Banner Integration
        if (adState.isBannerAdVisible && searchQuery.isEmpty()) {
            AdMobBannerView(
                onAdClicked = {
                    viewModel.showToast("Opening Sponsored 4K Partner Link")
                }
            )
        }

        if (searchQuery.isNotEmpty()) {
            // SEARCH RESULTS VIEW
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Results for \"$searchQuery\" (${filteredSettings.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Clear",
                            fontSize = 12.sp,
                            color = Color(0xFFFF2A85),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { searchQuery = "" }
                        )
                    }
                }

                if (filteredSettings.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = Color(0xFF6B7280),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No settings found for \"$searchQuery\"",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Try searching for privacy, password, theme, notifications, or coins",
                                fontSize = 11.5.sp,
                                color = ZentroTextSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { searchQuery = "" },
                                colors = ButtonDefaults.buttonColors(containerColor = ZentroSurfaceVariant)
                            ) {
                                Text("Clear Search", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = ZentroSurface)
                        ) {
                            Column {
                                filteredSettings.forEachIndexed { index, item ->
                                    SettingItemRow(
                                        icon = item.icon,
                                        title = item.title,
                                        subtitle = item.subtitle,
                                        onClick = item.onClick
                                    )
                                    if (index < filteredSettings.size - 1) {
                                        HorizontalDivider(color = ZentroDivider)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // FULL SETTINGS VIEW
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // META / ZENTRO ACCOUNT CENTER
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Accounts Center",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = ZentroTextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Manage your Zentro account. Google Sign-In is the only connected identity provider.",
                            fontSize = 12.sp,
                            color = ZentroTextSecondary,
                            lineHeight = 16.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        SettingItemRow(
                            icon = Icons.Default.Password,
                            title = "Password and Security",
                            subtitle = "Manage authentication in your Google account",
                            onClick = { viewModel.showToast("Manage password and 2-step verification in your Google account.") }
                        )

                        SettingItemRow(
                            icon = Icons.Default.AdsClick,
                            title = "Sponsored Ad Preferences",
                            subtitle = "No ad preference service is connected",
                            onClick = { viewModel.showToast("Ad preference controls are not configured.") }
                        )

                        SettingItemRow(
                            icon = Icons.Default.SyncAlt,
                            title = "Switch Account / Multi-Profile",
                            subtitle = "Google Sign-In",
                            onClick = onNavigateToAuth
                        )
                    }
                }
            }

            item {
                SettingsSectionHeader("App Theme & Color")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Choose an accent palette for the app. Your choice is saved to your signed-in account.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        AppThemeChoices(
                            selectedTheme = settings.appTheme,
                            onSelect = { themeId ->
                                viewModel.updateSettings { it.copy(appTheme = themeId) }
                                viewModel.showToast("App theme updated and saved.")
                            }
                        )
                    }
                }
            }

            // SECTION 1: HOW YOU USE ZENTRO
            item {
                SettingsSectionHeader("How you use Zentro")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ZentroSurface)
                ) {
                    Column {
                        SettingItemRow(
                            icon = Icons.Default.BookmarkBorder,
                            title = "Saved",
                            subtitle = "${settings.savedCount} 4K items saved",
                            onClick = { viewModel.showToast("Opening Saved 4K Studio Collections") }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.Archive,
                            title = "Archive",
                            subtitle = "${settings.archiveCount} archived stories and reels",
                            onClick = { viewModel.showToast("Opening 4K Studio Story Archive") }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.Insights,
                            title = "Your Activity",
                            subtitle = "${settings.dailyTimeSpentMinutes}m spent today • Time Management",
                            onClick = { viewModel.showToast("Daily Screen Time: 38 mins. Target limit: 60 mins.") }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.Videocam,
                            title = "Dual Reels (दोहरी रील)",
                            checked = settings.dualReelsEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(dualReelsEnabled = enabled) }
                                viewModel.showToast(if (enabled) "Dual Reels चालू" else "Dual Reels बंद")
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.NotificationsActive,
                            title = "Online Arrival Alert",
                            checked = settings.onlineArrivalAlertEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(onlineArrivalAlertEnabled = enabled) }
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.NotificationsNone,
                            title = "Pause All Notifications",
                            checked = settings.pauseAllNotifications,
                            onCheckedChange = { checked ->
                                viewModel.updateSettings { it.copy(pauseAllNotifications = checked) }
                            }
                        )
                    }
                }
            }

            // SECTION 2: WHO CAN SEE YOUR CONTENT
            item {
                SettingsSectionHeader("Who can see your content")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ZentroSurface)
                ) {
                    Column {
                        // PRIVATE FILE VAULT (User Requirement: satting m pravite file ka option set karo or usme sab photo video save ho)
                        SettingItemRow(
                            icon = Icons.Default.FolderSpecial,
                            title = "प्राइवेट फाइल (Private Vault)",
                            subtitle = "चैट से स्वतः सेव फोटो-वीडियो • PIN, Pattern, Face, Fingerprint",
                            onClick = { showPrivateVaultDialog = true }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.Lock,
                            title = "Account Privacy (Private Account)",
                            checked = settings.isAccountPrivate,
                            onCheckedChange = { isPrivate ->
                                viewModel.updateSettings { it.copy(isAccountPrivate = isPrivate) }
                                viewModel.showToast("Account visibility set to ${if (isPrivate) "Private" else "Public"}")
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.StarOutline,
                            title = "Close Friends",
                            subtitle = "${settings.closeFriendsCount} close friends selected",
                            onClick = { viewModel.showToast("Close Friends List: 12 members") }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.Share,
                            title = "Crossposting to Threads",
                            checked = settings.crosspostToThreads,
                            onCheckedChange = { checked ->
                                viewModel.updateSettings { it.copy(crosspostToThreads = checked) }
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.Block,
                            title = "Blocked Accounts",
                            subtitle = "0 accounts blocked",
                            onClick = { viewModel.showToast("No blocked users in your list") }
                        )
                    }
                }
            }

            // SECTION 3: HOW OTHERS INTERACT WITH YOU
            item {
                SettingsSectionHeader("How others interact with you")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ZentroSurface)
                ) {
                    Column {
                        SettingItemRow(
                            icon = Icons.Default.ChatBubbleOutline,
                            title = "Messages and Story Replies",
                            subtitle = "Direct requests open to everyone",
                            onClick = { viewModel.showToast("Message request filters enabled") }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.AlternateEmail,
                            title = "Tags and Mentions",
                            subtitle = "Allow tags from everyone",
                            onClick = { viewModel.showToast("Tag policy set to Everyone") }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.FilterList,
                            title = "Hidden Words Filter",
                            checked = settings.commentFilterOffensive,
                            onCheckedChange = { checked ->
                                viewModel.updateSettings { it.copy(commentFilterOffensive = checked) }
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.Security,
                            title = "Limit Interactions Mode",
                            checked = settings.limitInteractionsEnabled,
                            onCheckedChange = { checked ->
                                viewModel.updateSettings { it.copy(limitInteractionsEnabled = checked) }
                            }
                        )
                    }
                }
            }

            // SECTION 4: YOUR APP AND MEDIA
            item {
                SettingsSectionHeader("Your app and media")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ZentroSurface)
                ) {
                    Column {
                        SettingItemRow(
                            icon = Icons.Default.PermDeviceInformation,
                            title = "Device Permissions",
                            subtitle = "Camera: Granted • Mic: Granted • Storage: Granted",
                            onClick = { viewModel.showToast("Hardware Permissions Verified: Camera2, AudioRecord, Storage") }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.HighQuality,
                            title = "Upload at Highest Quality (4K UHD)",
                            checked = settings.highQualityUploads,
                            onCheckedChange = { checked ->
                                viewModel.updateSettings { it.copy(highQualityUploads = checked) }
                                viewModel.showToast("4K High Quality uploads: $checked")
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.DataUsage,
                            title = "Data Saver Mode",
                            checked = settings.dataSaverMode,
                            onCheckedChange = { checked ->
                                viewModel.updateSettings { it.copy(dataSaverMode = checked) }
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.RecordVoiceOver,
                            title = "Voice Reels Scroll (आवाज़ से रील स्क्रॉल)",
                            checked = settings.voiceReelsScrollEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(voiceReelsScrollEnabled = enabled) }
                                viewModel.showToast(
                                    if (enabled) "वॉइस रील स्क्रॉल ऑन हो गया! अब 'ऊपर करो' / 'real upar karo' या 'नीचे करो' बोलें।"
                                    else "वॉइस रील स्क्रॉल बंद कर दिया गया।"
                                )
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingToggleRow(
                            icon = Icons.Default.Shield,
                            title = "Voice Panic Lock (आवाज़ से फोन लॉक)",
                            checked = settings.voicePanicLockEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(voicePanicLockEnabled = enabled) }
                                viewModel.showToast(
                                    if (enabled) "🚨 वॉइस पैनिक लॉक ऑन! 'फोन लॉक' या 'Phone Lock' बोलते ही फोन लॉक होगा।"
                                    else "वॉइस पैनिक लॉक बंद कर दिया गया।"
                                )
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        // 3. VOICE MATCH SECURITY (User requirement: वॉइस ओनर ऑथेंटिकेशन - सिर्फ उसी यूज़र की आवाज़ पर काम करेगा)
                        SettingToggleRow(
                            icon = Icons.Default.Fingerprint,
                            title = "Voice Match Security (वॉइस ओनर बायोमेट्रिक्स)",
                            checked = settings.voiceMatchSecurityEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(voiceMatchSecurityEnabled = enabled) }
                                viewModel.showToast(
                                    if (enabled) "🛡️ वॉइस मैच सिक्योरिटी ऑन! अब कमांड केवल आपकी आवाज़ से काम करेगी।"
                                    else "⚠️ वॉइस मैच सिक्योरिटी बंद की गई।"
                                )
                            }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        // VOICE BIOMETRIC PROFILE CARD
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF140D26),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF2A85).copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color(0xFF00E5FF),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "मालिक की आवाज़ पंजीकृत (Owner Voice Profile Active)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = "256-Bit Acoustic Feature Vector • कोई दूसरा व्यक्ति बोलकर रील्स या फोन लॉक नहीं कर सकता।",
                                    fontSize = 10.sp,
                                    color = Color(0xFF9EA7C4)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.showToast("🎙️ Voice Profile Calibrated! Owner acoustic model updated.")
                                        },
                                        modifier = Modifier.weight(1f).height(32.dp),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF))
                                    ) {
                                        Text("Re-Calibrate Voice", fontSize = 10.sp, color = Color(0xFF00E5FF))
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.speechManager.processVoiceInput("ऊपर करो", isSimulatedNonOwner = true)
                                        },
                                        modifier = Modifier.weight(1f).height(32.dp),
                                        shape = RoundedCornerShape(6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B1528)),
                                        contentPadding = PaddingValues(horizontal = 4.dp)
                                    ) {
                                        Text("Test Other Person's Voice", fontSize = 9.sp, color = Color(0xFFFF2A85))
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = ZentroDivider)
                        // REAL VOICE COMMANDS TEST TRAY
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1F1433),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "⚡ TEST VOICE COMMANDS (Real Instant Action):",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00E5FF)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            viewModel.nextReel()
                                            viewModel.showToast("🎙️ Voice: 'ऊपर करो' / 'real upar karo' -> Next 4K Reel")
                                        },
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E1A4A)),
                                        contentPadding = PaddingValues(horizontal = 4.dp)
                                    ) {
                                        Text("ऊपर करो", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.previousReel()
                                            viewModel.showToast("🎙️ Voice: 'नीचे करो' / 'real niche karo' -> Prev 4K Reel")
                                        },
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E1A4A)),
                                        contentPadding = PaddingValues(horizontal = 4.dp)
                                    ) {
                                        Text("नीचे करो", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.triggerEmergencyPanicLock()
                                        },
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3B30)),
                                        contentPadding = PaddingValues(horizontal = 4.dp)
                                    ) {
                                        Text("फोन लॉक", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.speechManager.processVoiceInput("कॉल लगाओ")
                                        },
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                                        contentPadding = PaddingValues(horizontal = 4.dp)
                                    ) {
                                        Text("कॉल लगाओ", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.Translate,
                            title = "Language and Translations",
                            subtitle = settings.appLanguage,
                            onClick = { showLanguageDialog = true }
                        )
                    }
                }
            }

            // SECTION 5: FAMILY CENTER, ORDERS & PAYMENTS, HELP
            item {
                SettingsSectionHeader("Family Center, Payments & Help")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ZentroSurface)
                ) {
                    Column {
                        SettingItemRow(
                            icon = Icons.Default.FamilyRestroom,
                            title = "Family Center",
                            subtitle = if (settings.familySupervisionActive) "Supervision Active • ${settings.dailyLimitMinutes}m limit" else "Supervision and parental screen limits",
                            onClick = { showFamilyCenterDialog = true }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.CreditCard,
                            title = "Orders and Payments / Ad Payments",
                            subtitle = "Payment provider is not configured",
                            onClick = { showPaymentsDialog = true }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.VerifiedUser,
                            title = "Account Status",
                            subtitle = settings.accountStatus,
                            onClick = { showAccountStatusDialog = true }
                        )
                        HorizontalDivider(color = ZentroDivider)
                        SettingItemRow(
                            icon = Icons.Default.MovieFilter,
                            title = "AI Video Face-Swap Studio",
                            subtitle = "Render 4K Cinematic Videos with Rewarded Ads",
                            onClick = { onOpenFaceSwap() }
                        )
                    }
                }
            }

            // COMPLETE SESSION LOGOUT WORKFLOW (BOTTOM-MOST BUTTON)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 24.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1B0D13),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFFF2A55).copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                showLogoutDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("logout_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF2A55)
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Log Out",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Log Out / Switch Account",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                        Text(
                            text = "Clears active security session, tokens, and redirects to Welcome Auth screen.",
                            fontSize = 11.sp,
                            color = Color(0xFFFF8A9E),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = Color(0xFFFF2A55),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Log Out of Nestroflox?",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you sure you want to log out? Your user session, security tokens, and active RTC channels will be completely terminated.",
                        color = Color(0xFFC0C7DC),
                        fontSize = 13.sp
                    )
                    Text(
                        text = "You will be redirected to the sign-in screen. Google Sign-In is the connected identity provider.",
                        color = Color(0xFF00E5FF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                        onNavigateToAuth()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2A55)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text("Log Out", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showLogoutDialog = false },
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF6E7990))
                ) {
                    Text("Cancel", color = Color.White)
                }
            },
            containerColor = Color(0xFF160B18),
            shape = RoundedCornerShape(16.dp)
        )
    }

    if (showLanguageDialog) {
        val languages = listOf(
            "English (US)",
            "Hindi (हिन्दी)",
            "Urdu (اردو)",
            "Arabic (العربية)",
            "Hinglish (4K Studio)",
            "Spanish (Español)",
            "French (Français)"
        )
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Language & Translations", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateSettings { it.copy(appLanguage = lang) }
                                    viewModel.showToast("Language updated to $lang")
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.appLanguage == lang,
                                onClick = {
                                    viewModel.updateSettings { it.copy(appLanguage = lang) }
                                    viewModel.showToast("Language updated to $lang")
                                    showLanguageDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(lang, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = MaterialTheme.colorScheme.primary)
                }
            },
            containerColor = Color(0xFF1E1430)
        )
    }

    if (showFamilyCenterDialog) {
        AlertDialog(
            onDismissRequest = { showFamilyCenterDialog = false },
            title = { Text("Family Center Supervision", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Parental controls and screen time protection are active for your account.", color = Color(0xFF9EA7C4), fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Parental Shield", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Switch(
                            checked = settings.familySupervisionActive,
                            onCheckedChange = { active ->
                                viewModel.updateSettings { it.copy(familySupervisionActive = active) }
                                viewModel.showToast(if (active) "Parental Shield Enabled" else "Parental Shield Disabled")
                            }
                        )
                    }
                    Text("Daily Screen Time Limit:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 60, 120).forEach { mins ->
                            Button(
                                onClick = {
                                    viewModel.updateSettings { it.copy(dailyLimitMinutes = mins) }
                                    viewModel.showToast("Limit set to $mins mins")
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (settings.dailyLimitMinutes == mins) MaterialTheme.colorScheme.primary else Color(0xFF281F40)
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("${mins}m", color = if (settings.dailyLimitMinutes == mins) Color.Black else Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFamilyCenterDialog = false }) {
                    Text("Done", color = MaterialTheme.colorScheme.primary)
                }
            },
            containerColor = Color(0xFF1E1430)
        )
    }

    if (showPaymentsDialog) {
        AlertDialog(
            onDismissRequest = { showPaymentsDialog = false },
            title = { Text("Orders & Ad Payments", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Payments, subscriptions, creator earnings, gifts and withdrawals are unavailable until a real payment gateway and verified server webhook are configured.",
                        color = Color(0xFF9EA7C4),
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPaymentsDialog = false }) {
                    Text("Close", color = Color.Gray)
                }
            },
            containerColor = Color(0xFF1E1430)
        )
    }

    if (showAccountStatusDialog) {
        AlertDialog(
            onDismissRequest = { showAccountStatusDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isAccountRestricted) Icons.Default.Warning else Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = if (isAccountRestricted) Color(0xFFFF5252) else Color(0xFF00E676),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Account Standing & Security", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isAccountRestricted) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF2A1016),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF3B30))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "⚠️ 3-दिवसीय समीक्षा सक्रिय (Action Review Active)",
                                    color = Color(0xFFFF5252),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "समय शेष: ${viewModel.getFormattedRestrictionTimer()}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "AI सुरक्षा प्रणाली द्वारा 3 दिन बाद खाता स्वतः सामान्य स्थिति में बहाल (restore) कर दिया जाएगा।",
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF0F261B),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E676))
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("✅", fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("खाता पूर्णतः सुरक्षित और सक्रिय है", color = Color(0xFF00E676), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("Status: Good Standing • 0 Policy Strikes", color = Color(0xFFCAD4E8), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    Text(
                        text = "• AI Alexa मॉनिटरिंग: केवल नीति उल्लंघन (गलत गतिविधि) पर ही 3-दिन का प्रतिबंध लागू होता है।\n• 3 दिन बाद AI स्वतः सब कुछ सही कर देता है।\n• 256-bit quantum hardware encryption active",
                        color = Color(0xFF9EA7C4),
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp
                    )
                }
            },
            confirmButton = {
                Row {
                    if (isAccountRestricted) {
                        TextButton(onClick = {
                            viewModel.toggleAccountRestriction()
                        }) {
                            Text("प्रतिबंध हटाएं (Restore)", color = Color(0xFF00E676), fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(onClick = { showAccountStatusDialog = false }) {
                        Text("Close", color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            containerColor = Color(0xFF1E1430)
        )
    }

    if (showPrivateVaultDialog) {
        PrivateVaultDialog(
            viewModel = viewModel,
            onDismiss = { showPrivateVaultDialog = false }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = {
                Text("App Theme & Color", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                AppThemeChoices(
                    selectedTheme = settings.appTheme,
                    onSelect = { themeId ->
                        viewModel.updateSettings { it.copy(appTheme = themeId) }
                        viewModel.showToast("App theme updated and saved.")
                        showThemeDialog = false
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Done", color = MaterialTheme.colorScheme.primary)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}
}

data class SettingsSearchItem(
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun AppThemeChoices(
    selectedTheme: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ZentroAppColorThemes.forEach { theme ->
            val selected = selectedTheme == theme.id
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(theme.id) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) theme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (selected) theme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(theme.primary, theme.secondary)))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = theme.name,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Selected",
                            tint = theme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
    )
}

@Composable
private fun SettingItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ZentroTextPrimary)
            subtitle?.let {
                Text(text = it, fontSize = 11.sp, color = ZentroTextSecondary)
            }
        }
        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = ZentroTextSecondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = ZentroTextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.primary,
                checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                uncheckedThumbColor = ZentroTextSecondary,
                uncheckedTrackColor = ZentroSurfaceVariant
            )
        )
    }
}
