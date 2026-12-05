package com.example.ui.screens.chat

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatSession
import com.example.data.model.User
import com.example.ui.components.GoldVip3DBadge
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatListScreen(
    viewModel: ZentroViewModel,
    onBack: () -> Unit,
    onStartCall: (String, Boolean) -> Unit = { _, _ -> }
) {
    val chatSessions by viewModel.chatSessions.collectAsState()
    val isCamouflageActive by viewModel.isCamouflageActive.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isUserAdmin = viewModel.isUserAdmin()

    if (isCamouflageActive) {
        CamouflageCalculatorScreen(
            onPinCorrect = { viewModel.unlockChatWithPin("1234") },
            onVoiceUnlockTriggered = { viewModel.unlockChatWithVoice() },
            onEmergencyExit = onBack
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") } // "All", "Recruited", "Unread"
    var selectedChatForActions by remember { mutableStateOf<ChatSession?>(null) }
    // Pending "are you sure" step for clear / delete: Pair(kind, session)
    var pendingConfirm by remember { mutableStateOf<Pair<String, ChatSession>?>(null) }

    val filteredChats = remember(chatSessions, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        chatSessions.filter { session ->
            (if (selectedFilter == "Blocked") session.isBlocked else !session.isBlocked) &&
            (if (q.isNotEmpty()) {
                session.participantName.lowercase().contains(q) ||
                session.participantHandle.lowercase().contains(q) ||
                session.lastMessage.lowercase().contains(q)
            } else {
                when (selectedFilter) {
                    "Recruited" -> session.isMutualFollow
                    "Unread" -> session.unreadCount > 0
                    else -> true
                }
            })
        }.sortedByDescending { it.isPinned } // pinned chats stay on top (stable sort keeps newest-first)
    }

    // Active online contacts
    val onlineContacts = remember(chatSessions) {
        chatSessions.take(8)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        Text(
                            text = currentUser.username,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (isUserAdmin) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("👑", fontSize = 15.sp)
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xFF8A94A6),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    // Search Action Button
                    IconButton(
                        onClick = {
                            if (searchQuery.isNotEmpty()) searchQuery = ""
                            else viewModel.showToast("Type in search box below to search messages and contacts")
                        },
                        modifier = Modifier.size(36.dp).testTag("chat_search_action_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Chats",
                            tint = if (searchQuery.isNotEmpty()) Color(0xFF00E5FF) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Camouflage Security Lock Button
                    IconButton(
                        onClick = { viewModel.triggerEmergencyChatLock() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Lock",
                            tint = Color(0xFF8A94A6),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // New Chat Compose
                    IconButton(
                        onClick = { viewModel.showToast("Starting new direct message...") },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "New Message",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF000000)
                )
            )
        },
        containerColor = Color(0xFF000000)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF000000)),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // ==============================================================
            // 1. APPLE-STYLE MINIMAL SEARCH BAR
            // ==============================================================
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search users, contacts & chats...", fontSize = 13.sp, color = Color(0xFF6B7280)) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                                IconButton(onClick = { viewModel.navigateTo("search") }) {
                                    Icon(Icons.Default.PersonSearch, contentDescription = "Search Users", tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("chat_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF00E5FF),
                            unfocusedBorderColor = Color(0xFF1A1D26),
                            focusedContainerColor = Color(0xFF101218),
                            unfocusedContainerColor = Color(0xFF101218)
                        )
                    )
                }
            }

            // ==============================================================
            // 2. ACTIVE / ONLINE CONTACTS ROW
            // ==============================================================
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(onlineContacts, key = { it.id }) { contact ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    viewModel.selectChatSession(contact)
                                    viewModel.navigateTo("chat_detail")
                                }
                        ) {
                            Box(
                                modifier = Modifier.size(54.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                                    contentDescription = contact.participantName,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .border(0.8.dp, Color(0xFF222632), CircleShape),
                                    contentScale = ContentScale.Crop
                                )

                                // Green online indicator dot
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 2.dp, bottom = 2.dp)
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E676))
                                        .border(2.dp, Color.Black, CircleShape)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = contact.participantName.substringBefore(" "),
                                fontSize = 11.sp,
                                color = Color(0xFFE2E8F0),
                                maxLines = 1,
                                modifier = Modifier.widthIn(max = 56.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF12141C), thickness = 0.8.dp)
            }

            // ==============================================================
            // 3. MINIMAL FILTER TABS (All | Recruited | Unread)
            // ==============================================================
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Recruited", "Unread", "Blocked").forEach { filter ->
                        val isSelected = selectedFilter == filter
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) Color(0xFFFFFFFF) else Color(0xFF12141A),
                            modifier = Modifier.clickable { selectedFilter = filter }
                        ) {
                            Text(
                                text = filter,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color(0xFF000000) else Color(0xFF8A94A6),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // ==============================================================
            // 4. PERFECTLY ALIGNED ROWS FOR CHATS
            // ==============================================================
            if (searchQuery.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Found ${filteredChats.size} chats for \"$searchQuery\"",
                            fontSize = 12.sp,
                            color = Color(0xFF00E5FF),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Clear",
                            fontSize = 11.5.sp,
                            color = Color(0xFFFF2A85),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { searchQuery = "" }
                        )
                    }
                }
            }

            if (searchQuery.isNotEmpty() && filteredChats.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp, horizontal = 24.dp),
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
                            text = "No messages or contacts found",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try searching for a different name, handle or keyword",
                            fontSize = 11.5.sp,
                            color = Color(0xFF8A94A6),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { searchQuery = "" },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E222D)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Clear Search", color = Color(0xFF00E5FF), fontSize = 11.5.sp)
                        }
                    }
                }
            }

            items(filteredChats, key = { it.id }) { session ->
                val isMutual = session.isMutualFollow

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                if (session.isBlocked) {
                                    selectedChatForActions = session
                                } else {
                                    viewModel.selectChatSession(session)
                                    viewModel.navigateTo("chat_detail")
                                }
                            },
                            onLongClick = { selectedChatForActions = session }
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        // Avatar with status
                        Box(
                            modifier = Modifier.size(52.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                                contentDescription = session.participantName,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .border(0.8.dp, Color(0xFF222634), CircleShape),
                                contentScale = ContentScale.Crop
                            )

                            if (session.isMutualFollow) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E676))
                                        .border(2.dp, Color.Black, CircleShape)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Name and snippet
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = session.participantName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (session.isPinned) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("📌", fontSize = 11.sp)
                                }
                                if (session.isMuted) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("🔕", fontSize = 11.sp)
                                }

                                if (session.participantHandle == "noushadalam5507" || session.participantName.contains("Naushad")) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("👑", fontSize = 12.sp)
                                    Spacer(modifier = Modifier.width(2.dp))
                                    GoldVip3DBadge(size = 13.dp)
                                } else {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    VipVerifiedBadge()
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Text(
                                text = session.lastMessage,
                                fontSize = 12.sp,
                                color = if (session.unreadCount > 0) Color.White else Color(0xFF7E889B),
                                fontWeight = if (session.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // ACTION CONTROLS: Recruit state (calls live inside the chat only)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Recruit / Recruited Action Button
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isMutual) Color(0xFF14241C) else Color(0xFF221626),
                            border = androidx.compose.foundation.BorderStroke(
                                0.8.dp,
                                if (isMutual) Color(0xFF00E676) else Color(0xFFFF2A85)
                            ),
                            modifier = Modifier
                                .clickable {
                                    viewModel.toggleFollowBackSession(session.id)
                                }
                                .testTag("chat_recruit_button_${session.id}")
                        ) {
                            Text(
                                text = if (isMutual) "Friends ✓" else if (session.isFollowing) "Requested" else "Follow",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isMutual) Color(0xFF00E676) else Color(0xFFFF2A85),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = Color(0xFF0E1017),
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(start = 74.dp)
                )
            }
        }
    }

    // ==============================================================
    // LONG-PRESS ACTIONS (pin, mute, read state, lock, follow, clear, block, delete)
    // ==============================================================
    selectedChatForActions?.let { target ->
        val live = chatSessions.firstOrNull { it.id == target.id } ?: target
        val closeSheet = { selectedChatForActions = null }
        ModalBottomSheet(
            onDismissRequest = closeSheet,
            containerColor = Color(0xFF12141C)
        ) {
            Column(modifier = Modifier.padding(bottom = 28.dp)) {
                Text(
                    text = live.participantName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Text(
                    text = "@" + live.participantHandle.removePrefix("@"),
                    fontSize = 12.sp,
                    color = Color(0xFF8A94A6),
                    modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
                )
                HorizontalDivider(color = Color(0xFF1E222D))

                if (!live.isBlocked) {
                    ChatActionRow(
                        icon = Icons.Default.PushPin,
                        label = if (live.isPinned) "Unpin chat" else "Pin chat"
                    ) { viewModel.togglePinChat(live.id); closeSheet() }

                    ChatActionRow(
                        icon = if (live.isMuted) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                        label = if (live.isMuted) "Unmute notifications" else "Mute notifications"
                    ) { viewModel.toggleMuteChat(live.id); closeSheet() }

                    ChatActionRow(
                        icon = if (live.unreadCount > 0) Icons.Default.MarkChatRead else Icons.Default.MarkChatUnread,
                        label = if (live.unreadCount > 0) "Mark as read" else "Mark as unread"
                    ) { viewModel.markChatUnread(live.id); closeSheet() }

                    ChatActionRow(
                        icon = if (live.isAntiIntruderLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                        label = if (live.isAntiIntruderLocked) "Remove chat lock" else "Lock this chat"
                    ) { viewModel.toggleChatLock(live.id); closeSheet() }

                    if (viewModel.userForHandle(live.participantHandle) != null) {
                        ChatActionRow(
                            icon = if (live.isFollowing) Icons.Default.PersonRemove else Icons.Default.PersonAdd,
                            label = if (live.isFollowing) "Unfollow" else "Follow"
                        ) { viewModel.toggleFollowBackSession(live.id); closeSheet() }
                    }

                    ChatActionRow(
                        icon = Icons.Default.DeleteSweep,
                        label = "Clear chat (keep contact)"
                    ) { pendingConfirm = "clear" to live; closeSheet() }
                }

                if (live.isBlocked) {
                    ChatActionRow(
                        icon = Icons.Default.CheckCircle,
                        label = "Unblock",
                        tint = Color(0xFF00E676)
                    ) { viewModel.unblockChat(live.id, live.participantName); closeSheet() }
                } else {
                    ChatActionRow(
                        icon = Icons.Default.Block,
                        label = "Block",
                        tint = Color(0xFFFF5252)
                    ) { viewModel.blockChat(live.id, live.participantName); closeSheet() }
                }

                ChatActionRow(
                    icon = Icons.Default.Delete,
                    label = "Delete chat",
                    tint = Color(0xFFFF5252)
                ) { pendingConfirm = "delete" to live; closeSheet() }
            }
        }
    }

    pendingConfirm?.let { (kind, target) ->
        val isDelete = kind == "delete"
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            containerColor = Color(0xFF141722),
            title = {
                Text(
                    if (isDelete) "Delete chat?" else "Clear chat?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    if (isDelete) "${target.participantName} की चैट और सारे मैसेज हमेशा के लिए हट जाएँगे।"
                    else "${target.participantName} के साथ के सारे मैसेज हट जाएँगे, कॉन्टैक्ट बना रहेगा।",
                    color = Color(0xFFB4BDD0)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (isDelete) viewModel.deleteChat(target.id) else viewModel.clearChat(target.id)
                    pendingConfirm = null
                }) { Text(if (isDelete) "Delete" else "Clear", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) { Text("Cancel", color = Color.White) }
            }
        )
    }
}

@Composable
private fun ChatActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = label, fontSize = 15.sp, color = tint)
    }
}
