package com.example.ui.screens.feed

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.ui.components.GoldVip3DBadge
import com.example.ui.components.VipVerifiedBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

data class FeatPost(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val timeAgo: String,
    val avatarUrl: String,
    val mediaRes: Int,
    val caption: String,
    val likesCount: Long,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val isVip: Boolean = false,
    val mediaUrl: String
)

data class FeedStory(
    val id: String,
    val username: String,
    val avatarUrl: String,
    val mediaUrl: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: ZentroViewModel,
    onCreateVideo: () -> Unit,
    onAddStory: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val isUserAdmin = viewModel.isUserAdmin()
    val remoteStories by viewModel.remoteStories.collectAsState()
    val remotePosts by viewModel.remotePosts.collectAsState()
    val allUsers by viewModel.allUsers.collectAsState()
    var activeStoryUrl by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(currentUser.id) { while (true) { viewModel.refreshRemoteStories(); viewModel.refreshRemotePosts(); kotlinx.coroutines.delay(60_000) } }

    val postsList = remember { mutableStateListOf<FeatPost>() }
    LaunchedEffect(remotePosts, allUsers) {
        postsList.clear()
        remotePosts.forEach { remote ->
            val author = allUsers.firstOrNull { it.id == remote.userId }
            postsList.add(FeatPost(
                id = remote.id, authorName = author?.fullName?.ifBlank { "Nestroflox user" } ?: "Nestroflox user",
                authorHandle = author?.username.orEmpty(), timeAgo = "Recently", avatarUrl = author?.avatarUrl.orEmpty(),
                mediaRes = com.example.R.drawable.ic_zentro_logo, caption = remote.caption, likesCount = 0L,
                isVip = author?.isGoldVip == true, mediaUrl = remote.mediaUrl
            ))
        }
    }

    // The story tray uses the signed-in Google profile, not a sample avatar.
    val stories = remember(currentUser.id, currentUser.username, currentUser.avatarUrl, remoteStories, allUsers) {
        listOf(FeedStory("self", currentUser.username, currentUser.avatarUrl)) +
            remoteStories.filter { it.userId != currentUser.id }.distinctBy { it.userId }.map { remote ->
                val author = allUsers.firstOrNull { it.id == remote.userId }
                FeedStory(remote.userId, author?.let { it.username.ifBlank { it.fullName } } ?: "Nestroflox user", author?.avatarUrl.orEmpty(), remote.mediaUrl)
            }
    }
    activeStoryUrl?.let { url ->
        val context = LocalContext.current
        val isVideoStory = url.substringBefore('?').substringAfterLast('.', "").lowercase() in listOf("mp4", "mov", "webm")
        val player = remember(url) { if (isVideoStory) ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(url)); prepare(); playWhenReady = true } else null }
        DisposableEffect(player) { onDispose { player?.release() } }
        AlertDialog(
            onDismissRequest = { activeStoryUrl = null },
            confirmButton = { TextButton(onClick = { activeStoryUrl = null }) { Text("Close") } },
            text = {
                if (isVideoStory && player != null) {
                    AndroidView(factory = { PlayerView(it).apply { this.player = player; useController = true } }, modifier = Modifier.fillMaxWidth().height(420.dp))
                } else AsyncImage(model = url, contentDescription = "Story", modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 520.dp), contentScale = ContentScale.Fit)
            }
        )
    }

    var showPostMenuDialog by remember { mutableStateOf<FeatPost?>(null) }
    var showCreatePostDialog by remember { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }
    var newPostCaption by remember { mutableStateOf("") }
    var newPostImageUri by remember { mutableStateOf<Uri?>(null) }
    var isPostPublishing by remember { mutableStateOf(false) }
    val postPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? -> if (uri != null) newPostImageUri = uri }
    Scaffold(
        topBar = {
            Column {
                // Compact brand header with the single create action.
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 4.dp)
                        ) {
                            Text(
                                text = "Nestroflox",
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(
                                    brush = Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    ),
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.7).sp
                                ),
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
                        Box {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    Brush.linearGradient(
                                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                                    )
                                )
                            ) {
                                IconButton(
                                    onClick = { showCreateMenu = true },
                                    modifier = Modifier.size(42.dp).testTag("feed_create_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Create",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showCreateMenu,
                                onDismissRequest = { showCreateMenu = false },
                                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Create Reel / Video") },
                                    leadingIcon = { Icon(Icons.Default.Movie, contentDescription = null) },
                                    onClick = {
                                        showCreateMenu = false
                                        onCreateVideo()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Upload Photo / Post") },
                                    leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, contentDescription = null) },
                                    onClick = {
                                        showCreateMenu = false
                                        showCreatePostDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Add Story") },
                                    leadingIcon = { Icon(Icons.Default.AddCircleOutline, contentDescription = null) },
                                    onClick = {
                                        showCreateMenu = false
                                        onAddStory()
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )

            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // ==============================================================
            // 1. Story creation entry point
            // ==============================================================
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(stories, key = { it.id }) { story ->
                        val isSelf = story.id == "self"
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    if (isSelf) onAddStory()
                                    else activeStoryUrl = story.mediaUrl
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
                                            width = 2.5.dp,
                                            brush = Brush.sweepGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    MaterialTheme.colorScheme.secondary,
                                                    MaterialTheme.colorScheme.tertiary,
                                                    MaterialTheme.colorScheme.primary
                                                )
                                            ),
                                            shape = CircleShape
                                        )
                                        .padding(3.dp)
                                ) {
                                    if (story.avatarUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = story.avatarUrl,
                                            contentDescription = story.username,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }

                                if (isSelf) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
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
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), thickness = 0.8.dp)
            }

            if (postsList.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 22.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                                ),
                                RoundedCornerShape(24.dp)
                            )
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DynamicFeed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Your feed starts here",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "There are no posts yet. Share a photo to start your feed.",
                            color = ZentroTextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showCreatePostDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create a post")
                        }
                    }
                }
            }

            // ==============================================================
            // 2. User-created post previews
            // ==============================================================
            items(postsList, key = { it.id }) { post ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                                )
                            ),
                            RoundedCornerShape(22.dp)
                        )
                        .padding(bottom = 14.dp)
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
                            Box(
                                modifier = Modifier.size(38.dp).clip(CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    .padding(2.dp)
                            ) {
                                if (post.avatarUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = post.avatarUrl,
                                        contentDescription = post.authorName,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = post.authorName,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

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
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        AsyncImage(
                            model = post.mediaUrl,
                            contentDescription = "Post Media",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            error = painterResource(id = post.mediaRes)
                        )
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
                                    val index = postsList.indexOfFirst { it.id == post.id }
                                    if (index >= 0) {
                                        val current = postsList[index]
                                        val liked = !current.isLiked
                                        postsList[index] = current.copy(
                                            isLiked = liked,
                                            likesCount = (current.likesCount + if (liked) 1 else -1).coerceAtLeast(0)
                                        )
                                    }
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
                                    viewModel.showToast("Comments are unavailable until feed publishing is connected.")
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
                                onClick = {
                                    viewModel.showToast("Sharing is unavailable until feed publishing is connected.")
                                },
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
                                val index = postsList.indexOfFirst { it.id == post.id }
                                if (index >= 0) {
                                    val saved = !postsList[index].isSaved
                                    postsList[index] = postsList[index].copy(isSaved = saved)
                                    viewModel.showToast(
                                        if (saved) "Saved for this session only." else "Removed from this session's saved items."
                                    )
                                }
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
                            text = "Comments are unavailable until feed publishing is connected",
                            fontSize = 11.5.sp,
                            color = Color(0xFF6B7280),
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clickable {
                                    viewModel.showToast("Comments are unavailable until feed publishing is connected.")
                                }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = Color(0xFF10131A), thickness = 0.8.dp)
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
                Text("Create Post Preview", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choose a photo and add an optional caption. It will remain a preview on this device until feed publishing is connected.",
                        fontSize = 11.5.sp,
                        color = Color(0xFF8A94A6)
                    )
                    OutlinedButton(
                        onClick = {
                            postPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (newPostImageUri == null) "Choose a photo from gallery" else "Photo selected (tap to change)",
                            color = Color.White
                        )
                    }
                    if (isPostPublishing) {
                        Text("Uploading...", fontSize = 11.5.sp, color = Color(0xFF00E5FF))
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
                            if (picked == null) {
                                viewModel.showToast("Choose a photo before creating a post.")
                            } else {
                                isPostPublishing = true
                                viewModel.publishPost(picked, caption) { success ->
                                    isPostPublishing = false
                                    if (success) {
                                        newPostCaption = ""
                                        newPostImageUri = null
                                        showCreatePostDialog = false
                                    } else viewModel.showToast("Unable to publish. Check your sign-in and upload settings.")
                                }
                            }
                        } else {
                            showCreatePostDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Publish post", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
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
                            viewModel.showToast("Post sharing is not available yet.")
                            showPostMenuDialog = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copy Link", color = Color.White, modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(
                        onClick = {
                            viewModel.showToast("Sharing is unavailable until feed publishing is connected.")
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
