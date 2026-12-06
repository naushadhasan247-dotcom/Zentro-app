package com.example.ui.screens.feed

import android.net.Uri
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.User
import com.example.data.remote.SupabaseClient
import com.example.ui.components.GoldVip3DBadge
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel
import kotlinx.coroutines.launch

data class FeatPost(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val timeAgo: String,
    val avatarRes: Int,
    val mediaRes: Int,
    val caption: String,
    var likesCount: Long,
    var isLiked: Boolean = false,
    var isSaved: Boolean = false,
    val commentsCount: Int,
    val isVip: Boolean = false,
    val mediaUrl: String? = null // Cloudinary https URL (or local Uri) of the real photo
)

data class FeedStory(
    val id: String,
    val username: String,
    val avatarRes: Int,
    val hasUnseenStory: Boolean = true
)

private data class PostComment(
    val id: String,
    val userId: String,
    val body: String,
    val createdAt: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: ZentroViewModel,
    onOpenStoryCamera: () -> Unit,
    onOpenLive: () -> Unit = {},
    onOpenChats: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFaceSwap: () -> Unit,
    onStartAgoraCall: (String) -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val isUserAdmin = viewModel.isUserAdmin()
    val context = LocalContext.current
    val commentsScope = rememberCoroutineScope()

    // Clean Feed Posts List
    val postsList = remember {
        mutableStateListOf(
            FeatPost(
                id = "p1",
                authorName = "MD Naushad Alam",
                authorHandle = "noushadalam5507",
                timeAgo = "14m",
                avatarRes = com.example.R.drawable.zentro_vip_hero,
                mediaRes = com.example.R.drawable.zentro_chat_bg,
                caption = "Official Nestroflox 2026 Native Architecture release. Pure performance, 120Hz fluid rendering, and quantum encrypted messaging. 🚀",
                likesCount = 28410L,
                commentsCount = 1420,
                isVip = true
            ),
            FeatPost(
                id = "p2",
                authorName = "Zoya Mirza",
                authorHandle = "zoyamirza",
                timeAgo = "2h",
                avatarRes = com.example.R.drawable.zentro_vip_hero,
                mediaRes = com.example.R.drawable.zentro_vip_hero,
                caption = "Minimalist aesthetic captures from the silicon studio. Clean dark luxury themes forever. ✨",
                likesCount = 14200L,
                commentsCount = 385,
                isVip = false
            ),
            FeatPost(
                id = "p3",
                authorName = "Karan Sharma",
                authorHandle = "karan_apex",
                timeAgo = "5h",
                avatarRes = com.example.R.drawable.zentro_vip_hero,
                mediaRes = com.example.R.drawable.zentro_chat_bg_neon_1790793635683,
                caption = "Late night engineering sessions. 4K real-time audio/video matrix integrated seamlessly. ⚡",
                likesCount = 9850L,
                commentsCount = 210,
                isVip = false
            )
        )
    }

    // Clean Minimal Stories
    val stories = remember {
        listOf(
            FeedStory("s1", "Your story", com.example.R.drawable.zentro_vip_hero, hasUnseenStory = false),
            FeedStory("s2", "alina_cyber", com.example.R.drawable.zentro_vip_hero),
            FeedStory("s3", "zoyamirza", com.example.R.drawable.zentro_vip_hero),
            FeedStory("s4", "karan_apex", com.example.R.drawable.zentro_vip_hero),
            FeedStory("s5", "priya_art", com.example.R.drawable.zentro_vip_hero),
            FeedStory("s6", "rohit_vfx", com.example.R.drawable.zentro_vip_hero)
        )
    }

    var showPostMenuDialog by remember { mutableStateOf<FeatPost?>(null) }
    var showCreatePostDialog by remember { mutableStateOf(false) }
    var newPostCaption by remember { mutableStateOf("") }
    var newPostImageUri by remember { mutableStateOf<Uri?>(null) }
    var isPostPublishing by remember { mutableStateOf(false) }
    val postPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? -> if (uri != null) newPostImageUri = uri }
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var commentPost by remember { mutableStateOf<FeatPost?>(null) }
    var comments by remember { mutableStateOf<List<PostComment>>(emptyList()) }
    var commentText by remember { mutableStateOf("") }
    var commentsLoading by remember { mutableStateOf(false) }
    var commentPosting by remember { mutableStateOf(false) }
    var commentsError by remember { mutableStateOf<String?>(null) }

    fun sharePost(post: FeatPost) {
        val shareText = buildString {
            append("@${post.authorHandle}: ")
            append(post.caption)
            post.mediaUrl?.takeIf(String::isNotBlank)?.let { append("\n$it") }
        }
        context.startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                },
                "Share post"
            )
        )
    }

    LaunchedEffect(commentPost?.id) {
        val post = commentPost ?: return@LaunchedEffect
        commentsLoading = true
        commentsError = null
        val response = SupabaseClient.select(
            "post_comments",
            "select=id,user_id,body,created_at&post_id=eq.${post.id}&order=created_at.asc"
        )
        response.onSuccess { rows ->
            comments = (0 until rows.length()).mapNotNull { index ->
                rows.optJSONObject(index)?.let { row ->
                    PostComment(
                        id = row.optString("id"),
                        userId = row.optString("user_id"),
                        body = row.optString("body"),
                        createdAt = row.optString("created_at")
                    )
                }
            }
        }.onFailure { error ->
            commentsError = error.message ?: "Unable to load comments."
        }
        commentsLoading = false
    }

    val allUsers by viewModel.allUsers.collectAsState()
    val filteredUsers = remember(allUsers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else allUsers.filter {
            it.username.lowercase().contains(q) ||
            it.fullName.lowercase().contains(q) ||
            it.email.lowercase().contains(q)
        }
    }

    val filteredPosts = remember(postsList, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) postsList
        else postsList.filter {
            it.authorName.lowercase().contains(q) ||
            it.authorHandle.lowercase().contains(q) ||
            it.caption.lowercase().contains(q)
        }
    }

    val filteredStories = remember(stories, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) stories
        else stories.filter {
            it.username.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            Column {
                // ULTRA-PREMIUM APPLE / INSTAGRAM MINIMALIST TOP APP BAR
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 4.dp)
                        ) {
                            Text(
                                text = "Nestroflox",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                letterSpacing = (-0.5).sp
                            )

                            if (isUserAdmin) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "👑",
                                    fontSize = 16.sp,
                                    modifier = Modifier.clickable { viewModel.navigateTo("admin_panel") }
                                )
                            }
                        }
                    },
                    actions = {
                        // ⚡ AI VIDEO FACE-SWAP 4K BUTTON
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF160E2C),
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(Color(0xFF00E5FF), Color(0xFFFF2A85)))),
                            modifier = Modifier
                                .clickable { onOpenFaceSwap() }
                                .testTag("feed_faceswap_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("⚡", fontSize = 11.sp)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "FACE-SWAP",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF00E5FF)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(3.dp))

                        // 🔍 SEARCH BUTTON (Home Feed Search)
                        IconButton(
                            onClick = { isSearchActive = !isSearchActive },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("feed_search_button")
                        ) {
                            Icon(
                                imageVector = if (isSearchActive) Icons.Default.Close else Icons.Outlined.Search,
                                contentDescription = "Search Feed",
                                tint = if (isSearchActive) Color(0xFF00E5FF) else Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(2.dp))

                        // 🔴 LIVE STUDIO STREAM BUTTON
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF280712),
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFFFF0055)),
                            modifier = Modifier
                                .clickable { onOpenLive() }
                                .testTag("feed_live_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF0055))
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "LIVE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(2.dp))

                        // Story Camera Button
                        IconButton(
                            onClick = onOpenStoryCamera,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Camera",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        // Direct Messages Button with Notification Dot
                        Box(modifier = Modifier.size(36.dp)) {
                            IconButton(
                                onClick = onOpenChats,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Send,
                                    contentDescription = "Chats",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF00E5FF))
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF000000)
                    )
                )

                // EXPANDABLE HOME FEED SEARCH BAR
                AnimatedVisibility(
                    visible = isSearchActive,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF07090F))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search creators, posts, #faceswap...",
                                    fontSize = 13.sp,
                                    color = Color(0xFF6B768C)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = Color(0xFF00E5FF),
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
                                .testTag("feed_search_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF00E5FF),
                                unfocusedBorderColor = Color(0xFF1E2536),
                                focusedContainerColor = Color(0xFF10131E),
                                unfocusedContainerColor = Color(0xFF10131E)
                            )
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Quick Filter Chips
                        val filterChips = listOf("All", "#faceswap", "#bollywood", "#pushpa", "#4k", "#cyberpunk", "#reels")
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(filterChips) { chip ->
                                val isSelected = (chip == "All" && searchQuery.isEmpty()) || searchQuery == chip
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) Color(0xFF00E5FF).copy(alpha = 0.22f) else Color(0xFF131724),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isSelected) Color(0xFF00E5FF) else Color(0xFF22283A)
                                    ),
                                    modifier = Modifier.clickable {
                                        searchQuery = if (chip == "All") "" else chip
                                    }
                                ) {
                                    Text(
                                        text = chip,
                                        fontSize = 11.sp,
                                        color = if (isSelected) Color(0xFF00E5FF) else Color(0xFF909BB0),
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreatePostDialog = true },
                containerColor = Color(0xFFFFFFFF),
                contentColor = Color(0xFF000000),
                shape = CircleShape,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("create_feat_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Create Feat",
                    modifier = Modifier.size(24.dp)
                )
            }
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
            // 1. MINIMALIST INSTAGRAM STORIES TRAY
            // ==============================================================
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(filteredStories, key = { it.id }) { story ->
                        val isSelf = story.id == "s1"
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    if (isSelf) onOpenStoryCamera()
                                    else viewModel.showToast("Viewing story by @${story.username}")
                                }
                        ) {
                            Box(
                                modifier = Modifier.size(68.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                // Subtle, clean hairline story ring
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (isSelf) 1.dp else 1.8.dp,
                                            brush = if (isSelf) Brush.linearGradient(listOf(Color(0xFF2C2F38), Color(0xFF1E222A)))
                                            else Brush.sweepGradient(
                                                listOf(
                                                    Color(0xFFFF007F),
                                                    Color(0xFFFFD700),
                                                    Color(0xFF00E5FF),
                                                    Color(0xFFFF007F)
                                                )
                                            ),
                                            shape = CircleShape
                                        )
                                        .padding(3.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = story.avatarRes),
                                        contentDescription = story.username,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                }

                                if (isSelf) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0095F6))
                                            .border(2.dp, Color.Black, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isSelf) "Your story" else story.username,
                                fontSize = 11.sp,
                                color = if (isSelf) Color(0xFF8A94A6) else Color(0xFFF0F2F5),
                                maxLines = 1,
                                modifier = Modifier.widthIn(max = 66.dp)
                            )
                        }
                    }
                }

                // Sleek, minimal hairline divider
                HorizontalDivider(color = Color(0xFF12141A), thickness = 0.8.dp)
            }

            // ==============================================================
            // 2. ULTRA-PREMIUM MINIMALIST POSTS LIST & MATCHED USERS
            // ==============================================================
            if (searchQuery.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Results for \"$searchQuery\"",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5FF)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "All Users & Explore →",
                                fontSize = 11.5.sp,
                                color = Color(0xFF00E5FF),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { viewModel.navigateTo("search") }
                                    .padding(end = 10.dp)
                            )
                            Text(
                                text = "Clear",
                                fontSize = 12.sp,
                                color = Color(0xFFFF2A85),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { searchQuery = "" }
                            )
                        }
                    }
                }

                // MATCHED USERS SECTION IN FEED SEARCH
                if (filteredUsers.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .background(Color(0xFF0A0D16), RoundedCornerShape(14.dp))
                                .border(1.dp, Color(0xFF1E2536), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "Users & Creators (${filteredUsers.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF909BB0),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            filteredUsers.take(4).forEach { matchedUser ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.navigateTo("search")
                                        }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val avatarResId = when (matchedUser.avatarUrl) {
                                        "zentro_chat_bg" -> com.example.R.drawable.zentro_chat_bg
                                        "ic_zentro_logo" -> com.example.R.drawable.ic_zentro_logo
                                        else -> com.example.R.drawable.zentro_vip_hero
                                    }
                                    Image(
                                        painter = painterResource(id = avatarResId),
                                        contentDescription = matchedUser.fullName,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .border(0.8.dp, Color(0xFF2E3548), CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = matchedUser.fullName,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            if (matchedUser.isVerified) {
                                                Spacer(modifier = Modifier.width(3.dp))
                                                VipVerifiedBadge()
                                            }
                                        }
                                        Text(
                                            text = "@${matchedUser.username} • ${matchedUser.followersDisplay} followers",
                                            fontSize = 11.sp,
                                            color = Color(0xFF7A869E)
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.navigateTo("search")
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF00E5FF),
                                            contentColor = Color.Black
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("View", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (searchQuery.isNotEmpty() && filteredPosts.isEmpty()) {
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
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No posts found for \"$searchQuery\"",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try searching for another keyword, creator handle or hashtag",
                            fontSize = 11.5.sp,
                            color = Color(0xFF8A95A8),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { searchQuery = "" },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF161B29)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Reset Search", color = Color(0xFF00E5FF), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            items(filteredPosts, key = { it.id }) { post ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 18.dp)
                ) {
                    // POST HEADER
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = post.avatarRes),
                                contentDescription = post.authorName,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .border(0.8.dp, Color(0xFF242834), CircleShape),
                                contentScale = ContentScale.Crop
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = post.authorName,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )

                                    if (post.isVip || (post.authorHandle == "noushadalam5507" && isUserAdmin)) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("👑", fontSize = 13.sp)
                                        Spacer(modifier = Modifier.width(2.dp))
                                        VipVerifiedBadge()
                                    }
                                }

                                Text(
                                    text = "@${post.authorHandle} • ${post.timeAgo}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF7E889B)
                                )
                            }
                        }

                        IconButton(
                            onClick = { showPostMenuDialog = post },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Options",
                                tint = Color(0xFF9EA7C4),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // POST MEDIA CONTAINER (4:5 Aspect Ratio, clean minimal corners)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .aspectRatio(1.15f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A0C12))
                            .border(0.8.dp, Color(0xFF161922), RoundedCornerShape(14.dp))
                    ) {
                        if (post.mediaUrl != null) {
                            AsyncImage(
                                model = post.mediaUrl,
                                contentDescription = "Post Media",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                error = painterResource(id = post.mediaRes)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = post.mediaRes),
                                contentDescription = "Post Media",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }

                    // ACTION BUTTONS ROW (Apple / Instagram elegance)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Like Button
                            IconButton(
                                onClick = {
                                    post.isLiked = !post.isLiked
                                    post.likesCount += if (post.isLiked) 1 else -1
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = if (post.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Like",
                                    tint = if (post.isLiked) Color(0xFFFF2A85) else Color.White,
                                    modifier = Modifier.size(23.dp)
                                )
                            }

                            // Comment Button
                            IconButton(
                                onClick = {
                                    commentPost = post
                                    commentText = ""
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = "Comment",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            // Share Button
                            IconButton(
                                onClick = { sharePost(post) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Send,
                                    contentDescription = "Share",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        // Bookmark / Save
                        IconButton(
                            onClick = {
                                post.isSaved = !post.isSaved
                                viewModel.showToast(if (post.isSaved) "Feat saved to your bookmarks." else "Removed from bookmarks.")
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (post.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Save",
                                tint = if (post.isSaved) Color(0xFFFFD700) else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // LIKES COUNT & CAPTION (Instagram style typography)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "%,d likes".format(post.likesCount),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${post.authorHandle} ",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = post.caption,
                                fontSize = 12.5.sp,
                                color = Color(0xFFE2E8F0),
                                lineHeight = 17.sp
                            )
                        }

                        Text(
                            text = "View all ${post.commentsCount} comments",
                            fontSize = 11.5.sp,
                            color = Color(0xFF6B7280),
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clickable {
                                    commentPost = post
                                    commentText = ""
                                }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = Color(0xFF10131A), thickness = 0.8.dp)
                }
            }
        }
    }

    commentPost?.let { post ->
        ModalBottomSheet(
            onDismissRequest = {
                commentPost = null
                commentsError = null
            },
            containerColor = Color(0xFF10131A),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Comments", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("@${post.authorHandle}", color = Color(0xFF9AA4B2), fontSize = 13.sp)

                when {
                    commentsLoading -> CircularProgressIndicator(color = Color(0xFF00E676))
                    commentsError != null -> Text(
                        commentsError.orEmpty(),
                        color = Color(0xFFFF5252),
                        fontSize = 13.sp
                    )
                    comments.isEmpty() -> Text(
                        "No comments yet.",
                        color = Color(0xFF9AA4B2),
                        fontSize = 13.sp
                    )
                }
                comments.forEach { comment ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            comment.userId.ifBlank { "User" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF00E676)
                        )
                        Text(comment.body, fontSize = 14.sp, color = Color.White)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Add a comment…", color = Color(0xFF7C8798)) },
                        singleLine = true,
                        enabled = !commentPosting,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF00E676),
                            unfocusedBorderColor = Color(0xFF394150)
                        )
                    )
                    IconButton(
                        enabled = !commentPosting && commentText.isNotBlank(),
                        onClick = {
                            val text = commentText.trim()
                            val userId = SupabaseClient.currentUserId
                            if (userId.isNullOrBlank()) {
                                commentsError = "Sign in to post a comment."
                            } else {
                                commentPosting = true
                                commentsError = null
                                val payload = org.json.JSONObject()
                                    .put("post_id", post.id)
                                    .put("user_id", userId)
                                    .put("body", text)
                                commentsScope.launch {
                                    SupabaseClient.insert("post_comments", payload)
                                        .onSuccess { row ->
                                            val id = row.optString("id").ifBlank {
                                                "comment_${System.currentTimeMillis()}"
                                            }
                                            comments = comments + PostComment(
                                                id = id,
                                                userId = currentUser.username,
                                                body = text,
                                                createdAt = row.optString("created_at")
                                            )
                                            val postIndex = postsList.indexOfFirst { it.id == post.id }
                                            if (postIndex >= 0) {
                                                postsList[postIndex] = post.copy(commentsCount = post.commentsCount + 1)
                                            }
                                            commentText = ""
                                            viewModel.showToast("Comment posted.")
                                        }
                                        .onFailure { error ->
                                            commentsError = error.message ?: "Unable to post comment."
                                        }
                                    commentPosting = false
                                }
                            }
                        }
                    ) {
                        if (commentPosting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color(0xFF00E676),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Send, contentDescription = "Post comment", tint = Color(0xFF00E676))
                        }
                    }
                }
            }
        }
    }

    // CREATE FEAT POST DIALOG
    if (showCreatePostDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePostDialog = false },
            containerColor = Color(0xFF12141C),
            shape = RoundedCornerShape(18.dp),
            title = {
                Text("Create New Feat", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Share a photograph or studio update with your Faction.", fontSize = 11.5.sp, color = Color(0xFF8A94A6))
                    OutlinedButton(
                        onClick = {
                            postPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (newPostImageUri == null) "📷 गैलरी से फोटो चुनें" else "✅ फोटो चुनी गई (बदलने के लिए टैप करें)",
                            color = Color.White
                        )
                    }
                    if (isPostPublishing) {
                        Text("☁️ अपलोड हो रहा है...", fontSize = 11.5.sp, color = Color(0xFF00E5FF))
                    }
                    OutlinedTextField(
                        value = newPostCaption,
                        onValueChange = { newPostCaption = it },
                        placeholder = { Text("Write a caption...", color = Color(0xFF6B7280)) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF00E5FF),
                            unfocusedBorderColor = Color(0xFF252B3B),
                            focusedContainerColor = Color(0xFF0A0C12),
                            unfocusedContainerColor = Color(0xFF0A0C12)
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isPostPublishing,
                    onClick = {
                        if (newPostCaption.isNotBlank() || newPostImageUri != null) {
                            val caption = newPostCaption.trim()
                            val picked = newPostImageUri
                            fun publish(mediaUrl: String?) {
                                postsList.add(
                                    0,
                                    FeatPost(
                                        id = "p_${System.currentTimeMillis()}",
                                        authorName = currentUser.fullName,
                                        authorHandle = currentUser.username,
                                        timeAgo = "Just now",
                                        avatarRes = com.example.R.drawable.zentro_vip_hero,
                                        mediaRes = com.example.R.drawable.zentro_chat_bg,
                                        caption = caption,
                                        likesCount = 0L,
                                        commentsCount = 0,
                                        isVip = isUserAdmin,
                                        mediaUrl = mediaUrl
                                    )
                                )
                                newPostCaption = ""
                                newPostImageUri = null
                                isPostPublishing = false
                                showCreatePostDialog = false
                            }
                            if (picked == null) {
                                publish(null)
                                viewModel.showToast("✨ Feat published successfully to your profile & feed!")
                            } else if (!viewModel.cloudinary.isConfigured) {
                                publish(picked.toString())
                            } else {
                                isPostPublishing = true
                                viewModel.uploadToCloudinary(picked, "zentro/posts") { result ->
                                    result.onSuccess {
                                        publish(it.secureUrl)
                                        viewModel.showToast("☁️ फोटो अपलोड होकर पोस्ट हो गई!")
                                    }.onFailure {
                                        isPostPublishing = false
                                        viewModel.showToast("❌ अपलोड नहीं हो पाया। इंटरनेट जाँचकर फिर कोशिश करें।")
                                    }
                                }
                            }
                        } else {
                            showCreatePostDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFFFFF))
                ) {
                    Text("Share", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showCreatePostDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }

    // POST OPTIONS MENU
    showPostMenuDialog?.let { post ->
        AlertDialog(
            onDismissRequest = { showPostMenuDialog = null },
            containerColor = Color(0xFF141722),
            shape = RoundedCornerShape(16.dp),
            title = {
                Text("@${post.authorHandle}'s Feat", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.showToast("Link copied to clipboard.")
                            showPostMenuDialog = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copy Link", color = Color.White, modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(
                        onClick = {
                            sharePost(post)
                            showPostMenuDialog = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Share via...", color = Color.White, modifier = Modifier.fillMaxWidth())
                    }
                    if (isUserAdmin || post.authorHandle == currentUser.username) {
                        TextButton(
                            onClick = {
                                postsList.remove(post)
                                viewModel.showToast("Feat removed.")
                                showPostMenuDialog = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Delete Feat", color = Color(0xFFFF2A85), modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPostMenuDialog = null }) {
                    Text("Cancel", color = Color(0xFF8A94A6))
                }
            }
        )
    }
}
