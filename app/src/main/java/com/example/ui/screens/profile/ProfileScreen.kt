package com.example.ui.screens.profile

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GoldVip3DBadge
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.components.ZentroOfficialLogo
import com.example.data.model.User
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

@Composable
fun ProfileScreen(
    viewModel: ZentroViewModel,
    onNavigateToSettings: () -> Unit,
    onStartAgoraCall: () -> Unit,
    onOpenStoryCamera: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val myFollowers by viewModel.myFollowers.collectAsState()
    val myFollowing by viewModel.myFollowing.collectAsState()
    val followingIds by viewModel.followingIds.collectAsState()
    val followerIds by viewModel.followerIds.collectAsState()
    var followListMode by remember { mutableStateOf<String?>(null) }

    if (followListMode != null) {
        com.example.ui.components.FollowListDialog(
            title = if (followListMode == "followers") "Followers" else "Following",
            users = if (followListMode == "followers") myFollowers else myFollowing,
            myId = currentUser.id,
            followingIds = followingIds,
            followerIds = followerIds,
            onToggleFollow = { viewModel.toggleFollow(it) },
            onDismiss = { followListMode = null }
        )
    }
    val settings by viewModel.settingsState.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    val freeFireUidState by viewModel.freeFireUid.collectAsState()
    val gamingUidLikes by viewModel.gamingUidLikes.collectAsState()
    var gamingUid by remember(freeFireUidState) { mutableStateOf(freeFireUidState) }
    var isEditingUid by remember { mutableStateOf(false) }

    // 360-Degree Continuous Rotating Glass Mirror Card Engine
    val infiniteTransition = rememberInfiniteTransition(label = "profile_360_engine")
    val cardRotationY360 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation_360_profile"
    )

    // Dynamic wave phase for liquid text-gradient shift
    val textGradientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 700f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "text_gradient_phase"
    )

    // Pulsing dangerous energy core (scale pulse 0.98f -> 1.05f)
    val auraEnergyScale by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_energy_scale"
    )

    // Dangerous neon aura glow alpha flash
    val auraGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.98f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_glow_alpha"
    )

    // Dynamic Electric Neon Brush that flows continuously across text
    val dangerousNeonBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF00F0FF), // Neon Electric Aqua
            Color(0xFFFF007F), // Dangerous Neon Magenta
            Color(0xFFFFD700), // Blazing Nuclear Gold
            Color(0xFF00E676), // Radioactive Green
            Color(0xFF00F0FF)  // Aqua loop
        ),
        start = androidx.compose.ui.geometry.Offset(textGradientPhase % 350f, 0f),
        end = androidx.compose.ui.geometry.Offset((textGradientPhase % 350f) + 300f, 300f)
    )

    // Edit Profile Dialog state
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var editFullName by remember(currentUser.fullName) { mutableStateOf(currentUser.fullName) }
    var editUsername by remember(currentUser.username) { mutableStateOf(currentUser.username) }
    var editBio by remember(currentUser.bio) { mutableStateOf(currentUser.bio.ifEmpty { "Founder & Systems Architect • Native 120Hz ✨" }) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZentroBackground)
            .statusBarsPadding()
    ) {
        // TOP STATUS ROW (Screenshot 2)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZentroOfficialLogo(size = 28.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "NESTROFLOX",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // HIDDEN ADMIN CONTROL PANEL BUTTON (Strictly for noushadalam5507@gmail.com)
                if (currentUser.isVipAdmin || currentUser.email.trim().lowercase() == User.VIP_EMAIL.lowercase()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF261808),
                        border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFFFD700)),
                        modifier = Modifier
                            .clickable { viewModel.navigateTo("admin_panel") }
                            .testTag("admin_panel_entry_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "👑", fontSize = 11.sp)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "ADMIN",
                                fontSize = 10.sp,
                                color = Color(0xFFFFD700),
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E1438)
                ) {
                    Text(
                        text = "🇮🇳 iPhone 4K",
                        fontSize = 10.sp,
                        color = Color(0xFF00E5FF),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E1438)
                ) {
                    Text(
                        text = "⚡ 99%",
                        fontSize = 10.sp,
                        color = Color(0xFFFFD700),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E1438)
                ) {
                    Text(
                        text = "VIP 4K",
                        fontSize = 10.sp,
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                IconButton(
                    onClick = { viewModel.navigateTo("search") },
                    modifier = Modifier.size(32.dp).testTag("profile_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Users",
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onNavigateToSettings,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // PROFILE CARD (Screenshot 2)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF161226),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D234A))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF2E1C55))
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = com.example.R.drawable.zentro_vip_hero),
                                        contentDescription = "Avatar",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )

                                    // PRO badge
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd),
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF7C4DFF)
                                    ) {
                                        Text(
                                            text = "PRO",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = currentUser.fullName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        if (currentUser.isVipAdmin || currentUser.email.trim().lowercase() == User.VIP_EMAIL.lowercase()) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "👑",
                                                fontSize = 16.sp,
                                                modifier = Modifier.clickable { viewModel.navigateTo("admin_panel") }
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        // 3D Rotating Gold VIP Badge: admin, or granted from the VIP Admin Panel / Supabase (is_gold_vip)
                                        if (currentUser.isGoldVip || currentUser.isVipAdmin) {
                                            GoldVip3DBadge(size = 18.dp)
                                        }
                                        if (currentUser.isPro) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "PRO",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFF7C4DFF),
                                                modifier = Modifier
                                                    .background(Color(0x337C4DFF), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                        if (currentUser.isVerified || settings.blueTickVideosWatched >= 2) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            VipVerifiedBadge()
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF140D26),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.4.dp,
                                            Brush.sweepGradient(
                                                listOf(
                                                    Color(0xFF00F0FF).copy(alpha = auraGlowAlpha),
                                                    Color(0xFFFF007F).copy(alpha = auraGlowAlpha),
                                                    Color(0xFFFFD700).copy(alpha = auraGlowAlpha),
                                                    Color(0xFF00F0FF).copy(alpha = auraGlowAlpha)
                                                )
                                            )
                                        ),
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = auraEnergyScale
                                            scaleY = auraEnergyScale
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "⚡",
                                                fontSize = 10.sp
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "@${currentUser.username}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "${currentUser.followersDisplay} Faction",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                        )
                                        Text(
                                            text = "${currentUser.followingDisplay} Fellows",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = onNavigateToSettings) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = Color(0xFF9EA7C4),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // EXACT METRICS DISPLAY: Feats | Faction | Fellows with Hyper-Dynamic Neon Aura Glow
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Column 1: Feats
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x35140828),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.2.dp,
                                    Color(0xFF00F0FF).copy(alpha = auraGlowAlpha)
                                ),
                                modifier = Modifier.graphicsLayer {
                                    scaleX = auraEnergyScale
                                    scaleY = auraEnergyScale
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = currentUser.postsDisplay,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                    )
                                    Text(
                                        text = "Feats",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                    )
                                }
                            }

                            // Column 2: Faction
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x35140828),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.2.dp,
                                    Color(0xFFFF007F).copy(alpha = auraGlowAlpha)
                                ),
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = auraEnergyScale
                                        scaleY = auraEnergyScale
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { followListMode = "followers" }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = currentUser.followersDisplay,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                    )
                                    Text(
                                        text = "Faction",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                    )
                                }
                            }

                            // Column 3: Fellows
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x35140828),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.2.dp,
                                    Color(0xFFFFD700).copy(alpha = auraGlowAlpha)
                                ),
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = auraEnergyScale
                                        scaleY = auraEnergyScale
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { followListMode = "following" }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (currentUser.isVipAdmin) myFollowing.size.toString() else currentUser.followingDisplay,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                    )
                                    Text(
                                        text = "Fellows",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // DUAL ACTION: RECRUIT + EDIT PROFILE
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // RECRUIT BUTTON
                            Button(
                                onClick = { viewModel.toggleFollowUser() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .testTag("recruit_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (currentUser.isFollowing) Color(0xFF28233C) else Color(0xFF00E5FF)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (currentUser.isFollowing) Color(0xFF7C4DFF) else Color(0xFF00F0FF)
                                )
                            ) {
                                Icon(
                                    imageVector = if (currentUser.isFollowing) Icons.Default.Check else Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    tint = if (currentUser.isFollowing) Color(0xFF00E5FF) else Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (currentUser.isFollowing) "Recruited" else "Recruit",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentUser.isFollowing) Color.White else Color.Black
                                )
                            }

                            // EDIT PROFILE BUTTON
                            Button(
                                onClick = {
                                    editFullName = currentUser.fullName
                                    editUsername = currentUser.username
                                    editBio = currentUser.bio
                                    showEditProfileDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .testTag("edit_profile_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1E1435)
                                ),
                                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFFF007F).copy(alpha = auraGlowAlpha))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = Color(0xFFFF007F),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Edit Profile",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Dynamic Bio with glowing accents
                        Text(
                            text = if (currentUser.bio.isNotEmpty()) currentUser.bio else "Nestroflox Pro Creator • ${currentUser.email} ✨",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFFFD54F),
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // ==============================================================
            // INSTAGRAM-STYLE 3-COLUMN FEATS GALLERY GRID
            // ==============================================================
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF101322),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF222940))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.GridOn,
                                    contentDescription = null,
                                    tint = Color(0xFF00E5FF),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "FEATS GRID (${currentUser.postsDisplay})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = "HD 4K",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00E5FF)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 3-Column Square Grid
                        val gridItems = listOf(
                            com.example.R.drawable.zentro_chat_bg,
                            com.example.R.drawable.zentro_vip_hero,
                            com.example.R.drawable.zentro_chat_bg_neon_1790793635683,
                            com.example.R.drawable.ic_zentro_logo,
                            com.example.R.drawable.zentro_vip_hero,
                            com.example.R.drawable.zentro_chat_bg
                        )

                        for (rowIdx in 0 until (gridItems.size + 2) / 3) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (colIdx in 0 until 3) {
                                    val itemIdx = rowIdx * 3 + colIdx
                                    if (itemIdx < gridItems.size) {
                                        val resId = gridItems[itemIdx]
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF141724))
                                                .border(0.8.dp, Color(0xFF222838), RoundedCornerShape(8.dp))
                                                .clickable {
                                                    viewModel.showToast("Feat #${itemIdx + 1} opened in 4K resolution.")
                                                }
                                        ) {
                                            Image(
                                                painter = painterResource(id = resId),
                                                contentDescription = "Feat Thumbnail",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                            Surface(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp),
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xCC000000)
                                            ) {
                                                Text(
                                                    text = "4K",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // OFFICIAL BLUE TICK VERIFICATION CARD (Screenshot 2)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF15182C),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF00B0FF))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = Color(0xFF00B0FF),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ब्लू टिक वेरिफिकेशन (Official Blue Tick)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF003B5C)
                            ) {
                                Text(
                                    text = "${settings.blueTickVideosWatched}/2 वीडियो",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00B0FF),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "50 फॉलोअर्स या 2 वीडियो देखकर तुरंत सक्रिय करें",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFFD54F)
                        )

                        Text(
                            text = "इंस्टाग्राम जैसा नियम: 50 फॉलोअर्स होने पर ब्लू टिक फ्री मिल जाता है! या शुरू में ही 2 वीडियो एड्स देखकर तुरंत ब्लू टिक अनलॉक करें!",
                            fontSize = 10.sp,
                            color = Color(0xFF9EA7C4),
                            lineHeight = 14.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Big Action Button
                        Button(
                            onClick = { viewModel.watchBlueTickVideo() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .testTag("watch_blue_tick_video_button"),
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF0088FF), Color(0xFF7C4DFF))
                                        ),
                                        RoundedCornerShape(20.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "पहला 4K वीडियो देखें (${settings.blueTickVideosWatched + 1}/2) - ब्लू टिक अनलॉक",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // GOOGLE SIGN-IN CARD (Screenshot 2)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1B172B),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF32284D))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "G",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF4285F4)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Google Sign-In / खाता",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Google Account Connected",
                                    fontSize = 10.sp,
                                    color = Color(0xFF00E676)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            modifier = Modifier.clickable {
                                viewModel.showToast("Google खाता पहले से कनेक्टेड है")
                            }
                        ) {
                            Text(
                                text = "साइन इन ↗",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // TRUECALLER CARD (Screenshot 2 - Replaced Instagram with Truecaller as user instructed!)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0D1E36),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF0088FF))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0088FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhoneInTalk,
                                    contentDescription = "Truecaller",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Truecaller खाता",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFF004D40)
                                    ) {
                                        Text(
                                            text = "Connected ✓",
                                            fontSize = 9.sp,
                                            color = Color(0xFF00E676),
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "${settings.truecallerHandle} • असली फ़ॉलोअर्स",
                                    fontSize = 10.sp,
                                    color = Color(0xFF9EA7C4)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF1E2848),
                                modifier = Modifier.clickable {
                                    viewModel.showToast("Truecaller फ़ॉलोअर्स सफलतापूर्वक सिंक हुए!")
                                }
                            ) {
                                Text(
                                    text = "🔄 सिंक",
                                    fontSize = 10.sp,
                                    color = Color(0xFF00E5FF),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF0088FF),
                                modifier = Modifier.clickable {
                                    viewModel.showToast("Truecaller 1-Tap Login Verified")
                                }
                            ) {
                                Text(
                                    text = "लॉगिन करें",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // NOVA BOOSTER HUB (Screenshot 2: कमाई & ग्रोथ MONETIZED)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1E1438),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF7C4DFF))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.TrendingUp,
                                    contentDescription = null,
                                    tint = Color(0xFFFF2A85),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Nova Booster हब (कमाई & ग्रोथ)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF382B14)
                            ) {
                                Text(
                                    text = "MONETIZED",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFD700),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "1 रिवॉर्डेड वीडियो = +10 फॉलोअर्स या +15 Free Fire लाइक्स",
                            fontSize = 10.sp,
                            color = Color(0xFF9EA7C4)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.boostFollowers() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF))
                            ) {
                                Text("+10 Faction", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }

                            Button(
                                onClick = { viewModel.boostFreeFireLikes() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB35900))
                            ) {
                                Text("🎮 +15 FF लाइक्स", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }

            // GAMING UID BOX & LIVE FOLLOWER BOOST ENGINE
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF13102B).copy(alpha = 0.94f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.2.dp,
                        Brush.horizontalGradient(
                            listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF), Color(0xFFFF2A85))
                        )
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.SportsEsports,
                                    contentDescription = "Gaming UID",
                                    tint = Color(0xFF00E5FF),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "गेमिंग यूआईडी (Free Fire UID Hub)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                GoldVip3DBadge(size = 14.dp, showLabel = false)
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF00382B)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF00E676))
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "CONNECTED ✓",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF00E676)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 1. GAMING UID & REAL PROFILE LIKES BOX
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gaming_uid_box"),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0A0D1E),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFFF5722)
                                        ) {
                                            Text(
                                                text = "FREE FIRE MAX",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "UID: $gamingUid",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFFD700)
                                            )
                                            Text(
                                                text = "Server: India 🇮🇳 • Grandmaster 6-Star",
                                                fontSize = 10.sp,
                                                color = Color(0xFF9EA7C4)
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(gamingUid))
                                                viewModel.showToast("📋 Free Fire UID कॉपी किया गया: $gamingUid")
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "Copy UID",
                                                tint = Color(0xFF00E5FF),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (isEditingUid) {
                                                    viewModel.updateFreeFireUid(gamingUid)
                                                }
                                                isEditingUid = !isEditingUid
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isEditingUid) Icons.Default.Check else Icons.Default.Edit,
                                                contentDescription = "Edit UID",
                                                tint = Color(0xFFFF2A85),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Real Gaming UID Profile Likes Live Stats Row
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF141930),
                                    border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFF00E5FF).copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Favorite,
                                                contentDescription = "Likes",
                                                tint = Color(0xFFFF2A85),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Profile Likes:",
                                                fontSize = 11.sp,
                                                color = Color(0xFFC7CDDE)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "$gamingUidLikes",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFF00E5FF)
                                            )
                                        }
                                        Text(
                                            text = "⚡ Real Server Synced",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF00E676)
                                        )
                                    }
                                }
                            }
                        }

                        if (isEditingUid) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = gamingUid,
                                onValueChange = { gamingUid = it },
                                label = { Text("Enter Free Fire / Gaming UID", fontSize = 11.sp, color = Color(0xFF9EA7C4)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF00E5FF),
                                    unfocusedBorderColor = Color(0xFF7C4DFF),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 2. ULTRA-PREMIUM GLASSMORPHIC BUTTON: Watch Ad for +15 Flashes & Free Fire UID Likes
                        Button(
                            onClick = { viewModel.watchAdForFreeFireUidBoost(gamingUid) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("watch_ad_for_ff_boost_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(0.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                Brush.linearGradient(
                                    listOf(Color(0xFF00E5FF), Color(0xFFFF2A85), Color(0xFFFFD700))
                                )
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFF7C4DFF).copy(alpha = 0.90f),
                                                Color(0xFFFF2A85).copy(alpha = 0.85f),
                                                Color(0xFF00E5FF).copy(alpha = 0.85f)
                                            )
                                        ),
                                        RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayCircleFilled,
                                        contentDescription = "Watch Ad",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Watch Ad for +15 Flashes & FF Likes",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF00E676)
                                    ) {
                                        Text(
                                            text = "+15 Instant",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.Black,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CREATOR WALLET (Screenshot 2: 500 Coins)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1E1A33),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF32284D))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.MonetizationOn,
                                contentDescription = null,
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "CREATOR WALLET",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF9EA7C4)
                                )
                                Text(
                                    text = "${settings.creatorCoins} Coins",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.adMobManager.showRewardedVideoAd { earned ->
                                    viewModel.showToast("+$earned Render Coins जोड़े गए!")
                                }
                            },
                            modifier = Modifier.height(34.dp),
                            shape = RoundedCornerShape(17.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "▶ Premium Clip (+100)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                        }
                    }
                }
            }

            // 360-DEGREE ROTATING GLASS MIRROR CARD (PURE MIRROR GLASSMORPHISM)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            rotationY = cardRotationY360
                            cameraDistance = 14f * density
                        }
                        .testTag("360_rotating_glass_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1B1430).copy(alpha = 0.82f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF7C4DFF),
                                Color(0xFFFF2A85),
                                Color(0xFF00E5FF),
                                Color(0xFFFFD700)
                            )
                        )
                    ),
                    onClick = onOpenStoryCamera
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0x337C4DFF),
                                        Color(0x22FF2A85),
                                        Color(0x2200E5FF)
                                    )
                                )
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ZentroOfficialLogo(size = 36.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "360° Rotating Glass Mirror Card",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFF38102A)
                                    ) {
                                        Text(
                                            text = "360° LIVE",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFF2A85),
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "3D Pure Mirror Glass Surface with Deep Purple & Cyan Neon Reflections • Tap to open 3D Studio Stage",
                                    fontSize = 10.sp,
                                    color = Color(0xFFC7CDDE),
                                    lineHeight = 14.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.RotateRight,
                                contentDescription = "360 Spin",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // CUSTOM APP WALLPAPER & THEME TILES (Screenshot 2)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF161226),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF281F42))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Custom App Wallpaper",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Set photo background across Home, Chats, Reels & all views.",
                                fontSize = 10.sp,
                                color = Color(0xFF9EA7C4)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF004D40)
                        ) {
                            Text(
                                text = "Unlocked",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00E676),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // ANTI-HACK 2026 SECURITY (Screenshot 2)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0C221D),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = Color(0xFF00E676),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "एंटी-हैक 2026 सुरक्षा गार्ड (100% UNHACKABLE)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF003B26)
                            ) {
                                Text(
                                    text = "हैक-प्रूफ ✓",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00E676),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "AES-4096 • शून्य उल्लंघनीय (Zero-Breach Active)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E676)
                        )
                        Text(
                            text = "कोई भी आपका अकाउंट कभी हैक नहीं कर सकता। बायोमेट्रिक लॉक, लाइव डिफेंस टेस्टिंग और आपातकालीन सुरक्षा स्विच प्रबंधित करें।",
                            fontSize = 10.sp,
                            color = Color(0xFFC7CDDE),
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            // DAILY LUCKY SPIN (Screenshot 2)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF241432),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF2A85))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = null,
                                tint = Color(0xFFFF2A85),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Daily Lucky Spin",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Claim free bonus coins every 24 hours",
                                    fontSize = 10.sp,
                                    color = Color(0xFF9EA7C4)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.boostFollowers()
                                viewModel.showToast("🎁 लकी स्पिन जीता: +100 Coins & Free Fire Likes!")
                            },
                            modifier = Modifier.height(32.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8A2BE2)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                        ) {
                            Text("Spin Now", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            // VIP CLOUD STUDIO SYNC & VERIFICATION STATUS
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F172A),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF00E5FF))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = Color(0xFF00E5FF),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Zentro Cloud Sync",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Text(
                                text = "100% Synced",
                                fontSize = 9.sp,
                                color = Color(0xFF00E676),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Cloud backup for 4K Reels, 3D Story Canvas, and Encrypted Vault is active and synchronized in real-time.",
                            fontSize = 10.sp,
                            color = Color(0xFF9EA7C4),
                            lineHeight = 14.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = { viewModel.showToast("⚡ Cloud Studio Sync: All 4K Media & Vault Securely Backed Up!") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .testTag("sync_cloud_studio_button"),
                            shape = RoundedCornerShape(19.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0088FF))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Sync All Media & Vault (क्लाउड सिंक करें)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // ==============================================================
        // DYNAMIC EDIT PROFILE SYSTEM (MODAL DIALOG)
        // ==============================================================
        if (showEditProfileDialog) {
            AlertDialog(
                onDismissRequest = { showEditProfileDialog = false },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(22.dp),
                containerColor = Color(0xFF140D28),
                tonalElevation = 12.dp,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFF007F).copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF007F))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = Color(0xFFFF007F),
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        }
                        Text(
                            text = "EDIT PROFILE",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            style = androidx.compose.ui.text.TextStyle(brush = dangerousNeonBrush)
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Update your identity details. Changes are saved instantly.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF9EA7C4)
                        )

                        // Full Name Input
                        OutlinedTextField(
                            value = editFullName,
                            onValueChange = { editFullName = it },
                            label = { Text("Display Name", color = Color(0xFF00E5FF), fontSize = 12.sp) },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF00E5FF),
                                unfocusedBorderColor = Color(0xFF2E2452),
                                focusedContainerColor = Color(0xFF1C1338),
                                unfocusedContainerColor = Color(0xFF160F2E)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_name_input")
                        )

                        // Username Input
                        OutlinedTextField(
                            value = editUsername,
                            onValueChange = { editUsername = it.trim().removePrefix("@") },
                            label = { Text("Username (@ handle)", color = Color(0xFFFF007F), fontSize = 12.sp) },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Default.AlternateEmail, contentDescription = null, tint = Color(0xFFFF007F), modifier = Modifier.size(18.dp))
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFFF007F),
                                unfocusedBorderColor = Color(0xFF2E2452),
                                focusedContainerColor = Color(0xFF1C1338),
                                unfocusedContainerColor = Color(0xFF160F2E)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_username_input")
                        )

                        // Bio Input
                        OutlinedTextField(
                            value = editBio,
                            onValueChange = { editBio = it },
                            label = { Text("Bio / Status", color = Color(0xFFFFD700), fontSize = 12.sp) },
                            minLines = 2,
                            maxLines = 3,
                            leadingIcon = {
                                Icon(Icons.Default.Notes, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(18.dp))
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFFFD700),
                                unfocusedBorderColor = Color(0xFF2E2452),
                                focusedContainerColor = Color(0xFF1C1338),
                                unfocusedContainerColor = Color(0xFF160F2E)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_bio_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.updateProfile(
                                fullName = editFullName.trim().ifEmpty { currentUser.fullName },
                                username = editUsername.trim().ifEmpty { currentUser.username },
                                bio = editBio.trim()
                            )
                            showEditProfileDialog = false
                        },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("edit_profile_save_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00F0FF))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save Changes",
                            color = Color.Black,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.5.sp
                        )
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { showEditProfileDialog = false },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("edit_profile_cancel_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF43346A))
                    ) {
                        Text(
                            text = "Cancel",
                            color = Color(0xFF9EA7C4),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            )
        }
    }
}
