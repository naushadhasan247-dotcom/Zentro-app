package com.example.ui.screens.explore

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.example.R
import com.example.data.model.ChatSession
import com.example.data.model.User
import com.example.ui.components.GoldVip3DBadge
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreSearchScreen(
    viewModel: ZentroViewModel,
    onBack: () -> Unit,
    onOpenUserProfile: (User) -> Unit = {},
    onStartChatWithUser: (User) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    val allUsers by viewModel.allUsers.collectAsState()
    val chatSessions by viewModel.chatSessions.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val followingIds by viewModel.followingIds.collectAsState()
    val followerIds by viewModel.followerIds.collectAsState()

    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "Verified Creators", "Friends", "VIP Admin", "Aesthetic 4K")

    // Filter users according to search query and category
    val filteredUsers = remember(allUsers, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        val baseList = if (allUsers.isEmpty()) {
            listOf(
                User.createProfile(User.VIP_EMAIL),
                User("u1", "kashish@nestroflox.com", "Kashish Khan", "kashish_khan_official", "Content Creator • 4K Aesthetic Vibes ✨", "zentro_vip_hero", true, "2.4M", "142", "128"),
                User("u2", "zoya@nestroflox.com", "Zoya Mirza", "zoyamirza", "Minimalist dark luxury themes & Silicon Studio 🖤", "zentro_vip_hero", true, "850K", "95", "84"),
                User("u3", "karan@nestroflox.com", "Karan Sharma", "karan_apex", "Late night engineering & 4K realtime matrices ⚡", "zentro_vip_hero", false, "420K", "210", "45"),
                User("u4", "mohammad@nestroflox.com", "❤️ मोहम्मद शेख 🫀", "mohammad_sheikh_4k", "4K Mobile Cinematic Creator 📱", "zentro_vip_hero", true, "1.2M", "88", "210"),
                User("u5", "shehzadi@nestroflox.com", "Shehzadi Reshma", "shehzadireshma8696634", "Live streaming & creative reels daily 🌸", "zentro_chat_bg", false, "310K", "340", "56"),
                User("u6", "ncc@nestroflox.com", "ツღncc girl", "ncc_girl_official", "NCC Cadet • Patriotic & Fitness Motivation 🇮🇳", "zentro_chat_bg", false, "180K", "120", "34"),
                User("u7", "mr_qaish_002@nestroflox.com", "Mr. Qaish", "mr_qaish_002", "Follow back required to unlock chat & calls 🔐", "ic_zentro_logo", false, "95K", "150", "19")
            )
        } else allUsers

        baseList.filter { u ->
            val matchQuery = if (q.isEmpty()) true else {
                u.username.lowercase().contains(q) ||
                u.fullName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.bio.lowercase().contains(q)
            }
            val matchCategory = when (selectedCategory) {
                "Verified Creators" -> u.isVerified
                "VIP Admin" -> u.isVipAdmin
                "Friends" -> !u.isVipAdmin
                "Aesthetic 4K" -> u.bio.contains("4K", ignoreCase = true) || u.bio.contains("Aesthetic", ignoreCase = true)
                else -> true
            }
            matchQuery && matchCategory
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Search & Explore",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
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
                    IconButton(
                        onClick = {
                            viewModel.showToast("Explore 4K Creators & Worldwide Trends")
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Explore",
                            tint = Color(0xFF00E5FF)
                        )
                    }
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
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // ==============================================================
            // 1. FULL USER SEARCH INPUT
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
                        placeholder = {
                            Text(
                                text = "Search users, creators, @username or email...",
                                fontSize = 13.5.sp,
                                color = Color(0xFF6B7280)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(20.dp)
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
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("user_search_input_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF00E5FF),
                            unfocusedBorderColor = Color(0xFF1F2432),
                            focusedContainerColor = Color(0xFF0D0F17),
                            unfocusedContainerColor = Color(0xFF0D0F17)
                        )
                    )
                }
            }

            // ==============================================================
            // 2. CATEGORY FILTER CHIPS
            // ==============================================================
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { cat ->
                        val isSelected = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) Color(0xFF00E5FF).copy(alpha = 0.2f) else Color(0xFF111420),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) Color(0xFF00E5FF) else Color(0xFF1E2332)
                            ),
                            modifier = Modifier.clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color(0xFF00E5FF) else Color(0xFF909BB0),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // ==============================================================
            // 3. SEARCH RESULTS HEADER
            // ==============================================================
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isEmpty()) "Suggested Creators (${filteredUsers.size})"
                        else "Users matching \"$searchQuery\" (${filteredUsers.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF8A94A6)
                    )

                    if (searchQuery.isNotEmpty()) {
                        Text(
                            text = "Reset",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFF2A85),
                            modifier = Modifier.clickable { searchQuery = "" }
                        )
                    }
                }
            }

            // ==============================================================
            // 4. USERS LIST
            // ==============================================================
            if (filteredUsers.isEmpty()) {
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
                            tint = Color(0xFF5A667E),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No users found for \"$searchQuery\"",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try searching by full name, @username handle, or registered email",
                            fontSize = 12.sp,
                            color = Color(0xFF7A869E)
                        )
                    }
                }
            } else {
                items(filteredUsers, key = { it.id }) { user ->
                    UserSearchCard(
                        user = user,
                        isCurrentUser = user.id == currentUser.id || user.email == currentUser.email,
                        isFollowing = user.id in followingIds,
                        followsMe = user.id in followerIds,
                        onFollowClick = { viewModel.toggleFollow(user) },
                        onMessageClick = {
                            // Find existing session or create session
                            val existing = chatSessions.find { it.participantHandle.contains(user.username) || it.participantName == user.fullName }
                            if (existing != null) {
                                viewModel.selectChatSession(existing)
                                viewModel.navigateTo("chat_detail")
                            } else {
                                val newSession = ChatSession(
                                    id = "chat_${user.username}_${System.currentTimeMillis() % 10000}",
                                    participantName = user.fullName,
                                    participantHandle = "@${user.username}",
                                    participantAvatar = if (user.avatarUrl.isNotEmpty()) user.avatarUrl else "zentro_vip_hero",
                                    lastMessage = "Direct chat initialized",
                                    timestamp = System.currentTimeMillis(),
                                    isVerified = user.isVerified,
                                    isAntiIntruderLocked = false,
                                    customPin = "1234",
                                    wallpaperKey = "neon_studio",
                                    statusTime = "Active now",
                                    isFollowing = false,
                                    isFollowedBack = false
                                )
                                viewModel.addChatSession(newSession)
                                viewModel.selectChatSession(newSession)
                                viewModel.navigateTo("chat_detail")
                            }
                        },
                        onProfileClick = {
                            viewModel.showToast("Viewing @${user.username} profile (${user.followersDisplay} Followers)")
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun UserSearchCard(
    user: User,
    isCurrentUser: Boolean,
    isFollowing: Boolean,
    followsMe: Boolean,
    onFollowClick: () -> Unit,
    onMessageClick: () -> Unit,
    onProfileClick: () -> Unit
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onProfileClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        Box(
            modifier = Modifier.size(54.dp),
            contentAlignment = Alignment.Center
        ) {
            val avatarDrawable = when (user.avatarUrl) {
                "zentro_chat_bg" -> R.drawable.zentro_chat_bg
                "ic_zentro_logo" -> R.drawable.ic_zentro_logo
                else -> R.drawable.zentro_vip_hero
            }
            Image(
                painter = painterResource(id = avatarDrawable),
                contentDescription = user.fullName,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (user.isVipAdmin) 1.5.dp else 0.8.dp,
                        brush = if (user.isVipAdmin) Brush.linearGradient(listOf(Color(0xFFFFD700), Color(0xFFFF2A85)))
                        else Brush.linearGradient(listOf(Color(0xFF262A38), Color(0xFF1E222A))),
                        shape = CircleShape
                    ),
                contentScale = ContentScale.Crop
            )

            if (user.isVipAdmin) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFD700)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👑", fontSize = 10.sp)
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Name, username and bio
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user.fullName,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (user.isVerified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    VipVerifiedBadge()
                }
                if (user.isVipAdmin) {
                    Spacer(modifier = Modifier.width(4.dp))
                    GoldVip3DBadge()
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "@${user.username} • ${user.followersDisplay} followers",
                fontSize = 12.sp,
                color = Color(0xFF8A94A6)
            )

            if (user.bio.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = user.bio,
                    fontSize = 11.sp,
                    color = Color(0xFF6B7280),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Action Buttons: Follow / Message
        if (!isCurrentUser) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Follow Button
                Button(
                    onClick = onFollowClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFollowing) Color(0xFF1E2332) else Color(0xFF00E5FF),
                        contentColor = if (isFollowing) Color.White else Color.Black
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        text = if (isFollowing) "Following" else if (followsMe) "Follow Back" else "Follow",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Direct Message Icon Button
                IconButton(
                    onClick = onMessageClick,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF141724))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Message",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF161928),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Text(
                    text = "You",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00E5FF),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
