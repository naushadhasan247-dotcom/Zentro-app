package com.example.ui.screens.faceswap

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.FaceSwapStep
import com.example.data.model.FaceSwapTemplate
import com.example.data.model.FaceSwapUiState
import com.example.ui.theme.*
import com.example.ui.viewmodel.ZentroViewModel

private val NeonCyan = Color(0xFF00E5FF)
private val NeonMagenta = Color(0xFFFF2A85)
private val NeonGold = Color(0xFFFFD700)
private val DarkCardBg = Color(0xFF0F111D)
private val DarkCardBorder = Color(0xFF1E243A)

fun queryDevicePhotos(context: Context): List<Uri> {
    val photoList = mutableListOf<Uri>()
    try {
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        val cursor = context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            sortOrder
        )
        cursor?.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            var count = 0
            while (it.moveToNext() && count < 30) {
                val id = it.getLong(idColumn)
                val contentUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                photoList.add(contentUri)
                count++
            }
        }
    } catch (e: Exception) {
        Log.w("FaceSwap", "Failed to query MediaStore", e)
    }
    return photoList
}

/**
 * AI Video Face-Swap Studio Screen
 * Complete Workflow:
 * 1. Template Selection from 4K Video Templates (Snapx Trending Bollywood / South / Reels)
 * 2. Upload Photo (Android Photo Picker, Device Gallery scan with permissions, or Demo Faces)
 * 3. AdMob Rewarded Video Ad gate (monetization feature)
 * 4. Neural Face-Swap synthesis with real-time progressive loading bar
 * 5. Display Final 4K Video with download and social share options
 */
@Composable
fun FaceSwapStudioScreen(
    viewModel: ZentroViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.faceSwapState.collectAsState()
    val adState by viewModel.adMobManager.adState.collectAsState()
    val context = LocalContext.current

    val onPhotoSelected: (Uri) -> Unit = { uri ->
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: Exception) {
            // Ignore if content provider doesn't support persistable flags
        }
        viewModel.selectUserPhoto(uri)
    }

    // 1. Android Photo Picker (zero-permission)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onPhotoSelected(uri)
        }
    }

    // 2. System Gallery / File Intent Fallback (GetContent)
    val galleryContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onPhotoSelected(uri)
        }
    }

    // 3. Storage Permission Launcher for direct device gallery access
    val storagePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.setStoragePermissionGranted(isGranted)
        if (isGranted) {
            val photos = queryDevicePhotos(context)
            viewModel.setDeviceGalleryPhotos(photos)
            viewModel.showToast("✅ Device Gallery Connected (${photos.size} photos found)")
        } else {
            // If permission denied, open photo picker
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    // Check permission on screen load and auto-scan if already granted
    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            storagePermission
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            viewModel.setStoragePermissionGranted(true)
            val photos = queryDevicePhotos(context)
            viewModel.setDeviceGalleryPhotos(photos)
        }
    }

    Scaffold(
        containerColor = Color(0xFF08090E),
        topBar = {
            FaceSwapTopBar(
                currentStep = state.currentStep,
                rewardedCoins = adState.rewardedCoins,
                onBack = {
                    if (state.currentStep == FaceSwapStep.SELECT_TEMPLATE) {
                        onBack()
                    } else {
                        viewModel.backFaceSwapStep()
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.currentStep) {
                FaceSwapStep.SELECT_TEMPLATE -> {
                    TemplateSelectionView(
                        state = state,
                        onCategorySelect = { viewModel.setFaceSwapCategory(it) },
                        onTemplateSelect = { viewModel.selectFaceSwapTemplate(it) }
                    )
                }

                FaceSwapStep.UPLOAD_PHOTO -> {
                    UploadPhotoView(
                        state = state,
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onBrowseFiles = {
                            galleryContentLauncher.launch("image/*")
                        },
                        onRequestGalleryPermission = {
                            permissionLauncher.launch(storagePermission)
                        },
                        onSelectDevicePhoto = { uri ->
                            onPhotoSelected(uri)
                        },
                        onSelectSampleAvatar = { viewModel.selectSampleAvatar(it) },
                        onChangeTemplate = { viewModel.resetFaceSwapFlow() },
                        onProceed = { viewModel.proceedToAdGate() }
                    )
                }

                FaceSwapStep.WATCH_AD_GATE -> {
                    AdGateView(
                        state = state,
                        rewardCoins = 50,
                        onWatchAd = { viewModel.triggerRewardedAdAndGenerateVideo() },
                        onCancel = { viewModel.backFaceSwapStep() }
                    )
                }

                FaceSwapStep.PROCESSING -> {
                    ProcessingView(
                        progress = state.processingProgress,
                        stage = state.processingStage,
                        template = state.selectedTemplate
                    )
                }

                FaceSwapStep.RESULT_PREVIEW -> {
                    ResultPreviewView(
                        state = state,
                        onDownload = { viewModel.downloadFaceSwapVideo() },
                        onShare = {
                            viewModel.showToast("🚀 Shared to Nestroflox Feats feed!")
                            viewModel.navigateTo("feed")
                        },
                        onCreateAnother = { viewModel.resetFaceSwapFlow() }
                    )
                }
            }

            // Interactive Google AdMob Rewarded Video Ad Modal
            if (state.showAdDialog) {
                AdMobRewardedAdModal(
                    rewardCoins = 50,
                    onCloseEarly = { viewModel.dismissRewardedAdEarly() },
                    onRewardEarned = { viewModel.completeRewardedAdAndStartRender() }
                )
            }
        }
    }
}

@Composable
private fun FaceSwapTopBar(
    currentStep: FaceSwapStep,
    rewardedCoins: Int,
    onBack: () -> Unit
) {
    Surface(
        color = Color(0xFF0A0C14),
        border = BorderStroke(1.dp, Color(0xFF191F33)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "AI FACE-SWAP",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = NeonCyan.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, NeonCyan)
                        ) {
                            Text(
                                text = "4K STUDIO",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = when (currentStep) {
                            FaceSwapStep.SELECT_TEMPLATE -> "Step 1/4: Choose Video Template"
                            FaceSwapStep.UPLOAD_PHOTO -> "Step 2/4: Upload Your Face Photo"
                            FaceSwapStep.WATCH_AD_GATE -> "Step 3/4: Unlock via Rewarded Ad"
                            FaceSwapStep.PROCESSING -> "Synthesizing Neural 4K Video..."
                            FaceSwapStep.RESULT_PREVIEW -> "Generation Complete 🎉"
                        },
                        fontSize = 10.5.sp,
                        color = Color(0xFF8E9BAE)
                    )
                }
            }

            // Render Coins Balance HUD
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1B162B),
                border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🪙", fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$rewardedCoins",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonGold
                    )
                }
            }
        }
    }
}

/**
 * STEP 1: Video Template Selection
 */
@Composable
private fun TemplateSelectionView(
    state: com.example.data.model.FaceSwapUiState,
    onCategorySelect: (String) -> Unit,
    onTemplateSelect: (FaceSwapTemplate) -> Unit
) {
    val categories = listOf("All", "Bollywood", "South Cinema", "Viral Reels", "Cyberpunk", "Hollywood", "VIP Imperial")
    val filteredTemplates = remember(state.selectedCategory, state.templates) {
        if (state.selectedCategory == "All") {
            state.templates
        } else {
            state.templates.filter { it.category == state.selectedCategory }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Monetization & Feature Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF131024),
            border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(NeonMagenta, NeonCyan)))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⚡", fontSize = 22.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Turn Your Face into 4K Cinematic Action Videos",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Pick a template, add your selfie, and watch 1 Ad to render in 60FPS!",
                        fontSize = 10.5.sp,
                        color = Color(0xFFB5C1D8)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Categories Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(categories) { cat ->
                val isSelected = state.selectedCategory == cat
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) NeonCyan else Color(0xFF141724),
                    border = BorderStroke(1.dp, if (isSelected) NeonCyan else Color(0xFF232A3E)),
                    modifier = Modifier.clickable { onCategorySelect(cat) }
                ) {
                    Text(
                        text = cat,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.Black else Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Templates Vertical Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filteredTemplates) { template ->
                TemplateCard(
                    template = template,
                    onClick = { onTemplateSelect(template) }
                )
            }
        }
    }
}

@Composable
private fun TemplateCard(
    template: FaceSwapTemplate,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("select_template_${template.id}"),
        shape = RoundedCornerShape(14.dp),
        color = DarkCardBg,
        border = BorderStroke(1.dp, DarkCardBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
            ) {
                Image(
                    painter = painterResource(id = template.thumbnailDrawableRes),
                    contentDescription = template.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Top badges
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.75f)
                    ) {
                        Text(
                            text = template.durationText,
                            fontSize = 9.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(template.styleThemeColorHex).copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = template.resolutionText,
                            fontSize = 8.5.sp,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                // Play icon overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Preview",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Popularity badge bottom
                Surface(
                    shape = RoundedCornerShape(topEnd = 8.dp),
                    color = Color.Black.copy(alpha = 0.8f),
                    modifier = Modifier.align(Alignment.BottomStart)
                ) {
                    Text(
                        text = template.popularityBadge,
                        fontSize = 9.sp,
                        color = NeonGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = template.title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = template.characterRole,
                    fontSize = 10.5.sp,
                    color = Color(0xFF9EA7C4),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B233D)),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Select Template", fontSize = 10.5.sp, color = NeonCyan, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * STEP 2: Upload Photo View
 */
@Composable
private fun UploadPhotoView(
    state: com.example.data.model.FaceSwapUiState,
    onPickPhoto: () -> Unit,
    onBrowseFiles: () -> Unit,
    onRequestGalleryPermission: () -> Unit,
    onSelectDevicePhoto: (Uri) -> Unit,
    onSelectSampleAvatar: (Int) -> Unit,
    onChangeTemplate: () -> Unit,
    onProceed: () -> Unit
) {
    val template = state.selectedTemplate ?: return
    val context = LocalContext.current
    val hasPhotoSelected = state.selectedUserPhotoUri != null || state.selectedSampleAvatarRes != null

    val sampleFaces = listOf(
        Pair("VIP Admin", R.drawable.zentro_vip_hero),
        Pair("Hero", R.drawable.zentro_vip_hero_1790793652110),
        Pair("Creator", R.drawable.ic_zentro_logo_1790793608150),
        Pair("Cyberpunk", R.drawable.img_cyber_profile_icon_1791127845449)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Selected Template Card Header
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = DarkCardBg,
                border = BorderStroke(1.dp, DarkCardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = template.thumbnailDrawableRes),
                        contentDescription = null,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = template.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Role: ${template.characterRole} • ${template.durationText}",
                            fontSize = 11.sp,
                            color = Color(0xFF9EA7C4)
                        )
                    }
                    TextButton(onClick = onChangeTemplate) {
                        Text("Change", color = NeonCyan, fontSize = 11.sp)
                    }
                }
            }
        }

        // Upload Area Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF101322),
                border = BorderStroke(
                    1.4.dp,
                    if (hasPhotoSelected) NeonCyan else Color(0xFF2A344E)
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.selectedSampleAvatarRes != null) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Image(
                                painter = painterResource(id = state.selectedSampleAvatarRes),
                                contentDescription = "Selected Sample Face",
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .border(2.5.dp, NeonCyan, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Sample Face Selected! ✨",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                        Text(
                            text = "Tap below to pick your own photo or switch faces",
                            fontSize = 11.sp,
                            color = Color(0xFF8895AD)
                        )
                    } else if (state.selectedUserPhotoUri != null) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(state.selectedUserPhotoUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Selected User Photo",
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .border(2.5.dp, NeonCyan, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Photo Selected Successfully! 📸",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                        Text(
                            text = "Face detected • Ready for 4K video synthesis",
                            fontSize = 11.sp,
                            color = Color(0xFF8895AD)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF161A2D)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Upload Photo",
                                tint = NeonCyan,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Select Your Face Photo",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Clear, front-facing selfies produce the highest fidelity 4K face-swaps.",
                            fontSize = 11.sp,
                            color = Color(0xFF7E8B9F),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Photo Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPickPhoto,
                            modifier = Modifier
                                .weight(1.2f)
                                .height(42.dp)
                                .testTag("upload_photo_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Photo Picker",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }

                        OutlinedButton(
                            onClick = onBrowseFiles,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("browse_files_button"),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF333E5D)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = Color(0xFFCAD4E8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Files",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Physical Device Gallery Strip (Direct from device storage)
        if (state.deviceGalleryPhotos.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Device Gallery Photos (${state.deviceGalleryPhotos.size}):",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFCAD4E8)
                        )
                        Text(
                            text = "Tap to pick",
                            fontSize = 10.5.sp,
                            color = NeonCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(state.deviceGalleryPhotos) { uri ->
                            val isPicked = state.selectedUserPhotoUri == uri
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF141724))
                                    .border(
                                        width = if (isPicked) 2.5.dp else 1.dp,
                                        color = if (isPicked) NeonCyan else Color(0xFF26304C),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectDevicePhoto(uri) }
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(uri)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Device Photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                if (isPicked) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (!state.isStoragePermissionGranted) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRequestGalleryPermission() }
                        .testTag("grant_gallery_permission_button"),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF13172B),
                    border = BorderStroke(1.dp, Color(0xFF263050))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Scan Device Gallery Photos",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Grant permission to preview and select photos directly here",
                                fontSize = 10.5.sp,
                                color = Color(0xFF8895AD)
                            )
                        }
                        TextButton(onClick = onRequestGalleryPermission) {
                            Text("Scan", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Quick VIP Demo Faces (Instant Testing)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Or Test Instantly with Sample VIP Faces:",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFCAD4E8)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sampleFaces.forEach { (name, res) ->
                        val isPicked = state.selectedSampleAvatarRes == res
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectSampleAvatar(res) }
                        ) {
                            Image(
                                painter = painterResource(id = res),
                                contentDescription = name,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (isPicked) 2.dp else 1.dp,
                                        color = if (isPicked) NeonCyan else Color(0xFF283048),
                                        shape = CircleShape
                                    ),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = name,
                                fontSize = 10.sp,
                                color = if (isPicked) NeonCyan else Color.White,
                                fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // Proceed to Ad-Gate Action Button
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onProceed,
                enabled = hasPhotoSelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("proceed_to_ad_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonMagenta,
                    disabledContainerColor = Color(0xFF26182C)
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MovieFilter,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Next: Unlock via Rewarded Ad (Free 4K)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "🎬 Watch 1 Ad to render in 4K & earn +50 Render Coins",
                fontSize = 10.5.sp,
                color = NeonGold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * STEP 3: AdMob Rewarded Video Ad Gate View
 */
@Composable
private fun AdGateView(
    state: com.example.data.model.FaceSwapUiState,
    rewardCoins: Int,
    onWatchAd: () -> Unit,
    onCancel: () -> Unit
) {
    val template = state.selectedTemplate ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF10121F),
            border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(NeonGold, NeonCyan)))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Ad Badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NeonGold.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, NeonGold)
                ) {
                    Text(
                        text = "🎬 ADMOB REWARDED VIDEO AD",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = NeonGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "Unlock 4K Neural Video Render",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Free Cloud GPU rendering is sponsored by our ad partners. Watch the rewarded video ad to complete the verification and earn +$rewardCoins Render Coins!",
                    fontSize = 12.sp,
                    color = Color(0xFF9AA7C2),
                    textAlign = TextAlign.Center
                )

                // Selected target preview pill
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF161B2E),
                    border = BorderStroke(1.dp, Color(0xFF232D48)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎯", fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Target: ${template.title}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Role: ${template.characterRole} • 4K 60FPS",
                                fontSize = 10.sp,
                                color = NeonCyan
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Watch Ad Button
                Button(
                    onClick = onWatchAd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("watch_rewarded_ad_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGold)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PlayCircle,
                            contentDescription = null,
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Watch Rewarded Ad (+${rewardCoins} Coins)",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                    }
                }

                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF38435E))
                ) {
                    Text("Go Back", color = Color(0xFF8E9BAE), fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * STEP 4: Processing Animation View
 */
@Composable
private fun ProcessingView(
    progress: Float,
    stage: String,
    template: FaceSwapTemplate?
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scanner_pulse")
    val scannerOffset by infiniteTransition.animateFloat(
        initialValue = -50f,
        targetValue = 50f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanner_offset"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0D0F1B),
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Scanning Orb
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF14192D))
                        .border(2.dp, NeonCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    template?.thumbnailDrawableRes?.let { res ->
                        Image(
                            painter = painterResource(id = res),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }

                    // Laser scanner line overlay
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .offset(y = scannerOffset.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, NeonCyan, Color.White, NeonCyan, Color.Transparent)
                                )
                            )
                    )
                }

                Text(
                    text = "Synthesizing 4K Neural Face-Swap",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    text = stage,
                    fontSize = 11.5.sp,
                    color = NeonCyan,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium
                )

                // Linear Progress Bar
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = NeonCyan,
                        trackColor = Color(0xFF1E263D)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Cloud GPU Tensor Core T4",
                            fontSize = 9.5.sp,
                            color = Color(0xFF6B7894)
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF131726),
                    border = BorderStroke(1.dp, Color(0xFF1F2840))
                ) {
                    Text(
                        text = "Hardware Invariant: 3840x2160 • 60 FPS • Dual Audio Sync",
                        fontSize = 9.sp,
                        color = Color(0xFF8895B0),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * STEP 5: Final Video Result Display View
 */
@Composable
private fun ResultPreviewView(
    state: com.example.data.model.FaceSwapUiState,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onCreateAnother: () -> Unit
) {
    val result = state.generatedVideo ?: return
    var isPlaying by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Success Header Badge
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF101B1A),
                border = BorderStroke(1.2.dp, Color(0xFF00E676))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🎉", fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "4K Face-Swap Generated Successfully!",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Rewarded Ad Completed: +50 Render Coins Added 💰",
                            fontSize = 11.sp,
                            color = Color(0xFF00E676)
                        )
                    }
                }
            }
        }

        // Simulated 4K Video Player Surface
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.Black,
                border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(NeonCyan, NeonMagenta)))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = result.previewDrawableRes),
                        contentDescription = "Generated 4K Video",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    // Video Controls Overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.4f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.75f)
                                    )
                                )
                            )
                    )

                    // Top Player Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = "4K 60FPS MASTER",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = "AI Neural Synthesized",
                                fontSize = 9.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Play / Pause Center Button
                    IconButton(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .border(1.5.dp, Color.White, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    // Bottom Player Scrubber & Details
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Text(
                            text = result.templateTitle,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Character Role: ${result.characterRole}",
                            fontSize = 11.sp,
                            color = Color(0xFFCAD4E8)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { if (isPlaying) 0.65f else 0.2f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = NeonCyan,
                            trackColor = Color.White.copy(alpha = 0.3f)
                        )
                    }
                }
            }
        }

        // Action Buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Download Button
                Button(
                    onClick = onDownload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("download_faceswap_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isDownloaded) Color(0xFF00C853) else NeonCyan
                    )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (state.isDownloaded) Icons.Default.Check else Icons.Default.Download,
                            contentDescription = null,
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isDownloaded) "Downloaded to Gallery ✅" else "Download 4K Video (Gallery)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }

                // Share Button
                Button(
                    onClick = onShare,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_faceswap_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Post to Nestroflox Feats / Reels",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // Create Another Button
                OutlinedButton(
                    onClick = onCreateAnother,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("create_another_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF38435E))
                ) {
                    Text(
                        text = "Create Another Face-Swap Video",
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * AdMob Rewarded Video Ad Full-Screen Modal Player
 * Guarantees that user fully watches the video ad before triggering 4K synthesis.
 */
@Composable
fun AdMobRewardedAdModal(
    rewardCoins: Int = 50,
    onCloseEarly: () -> Unit,
    onRewardEarned: () -> Unit
) {
    var countdownSeconds by remember { mutableIntStateOf(5) }
    var isMuted by remember { mutableStateOf(false) }
    var isAdCompleted by remember { mutableStateOf(false) }
    var showQuitWarningDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (countdownSeconds > 0) {
            kotlinx.coroutines.delay(1000)
            countdownSeconds--
        }
        isAdCompleted = true
    }

    Dialog(
        onDismissRequest = {
            if (isAdCompleted) {
                onRewardEarned()
            } else {
                showQuitWarningDialog = true
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .systemBarsPadding()
                .padding(16.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp)),
                color = Color(0xFF0C0E18),
                border = BorderStroke(1.2.dp, Brush.verticalGradient(listOf(NeonGold, NeonCyan, NeonMagenta)))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // 1. Top Bar: AdMob Header & Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = NeonGold,
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = "Ad",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Google AdMob • Rewarded Video",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Unit: ca-app-pub-3940256099942544/5224354917",
                                    fontSize = 9.sp,
                                    color = Color(0xFF8E9BB5)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { isMuted = !isMuted },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (isAdCompleted) {
                                        onRewardEarned()
                                    } else {
                                        showQuitWarningDialog = true
                                    }
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("close_rewarded_ad_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Ad",
                                    tint = if (isAdCompleted) Color.White else Color(0xFFFF5252),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // 2. Video Screen Creative Surface
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF131726))
                            .border(1.dp, Color(0xFF242C44), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        // Simulated High-Res Video Canvas
                        Image(
                            painter = painterResource(id = R.drawable.zentro_chat_bg_neon_1790793635683),
                            contentDescription = "Ad Creative",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        // Ambient Overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.5f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.7f)
                                        )
                                    )
                                )
                        )

                        // Center Simulated Video Playing Badge
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = NeonGold.copy(alpha = 0.25f),
                                border = BorderStroke(1.5.dp, NeonGold),
                                modifier = Modifier.size(60.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = NeonGold,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = if (isAdCompleted) "✨ Ad Playback Finished" else "▶ Playing 4K Video Ad...",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAdCompleted) Color(0xFF00E676) else Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Bottom Sponsored App details
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(12.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xF00A0D18),
                            border = BorderStroke(1.dp, Color(0xFF2C3550))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.zentro_vip_hero),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Nestroflox 4K Studio Pro",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Free Cloud GPU • 4.9 ★ (180K Reviews)",
                                            fontSize = 10.sp,
                                            color = NeonGold
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = NeonCyan,
                                    modifier = Modifier.clickable { /* simulated CTA */ }
                                ) {
                                    Text(
                                        text = "INSTALL",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.Black,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Progress and Reward Section
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Countdown or Complete row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAdCompleted) "🎉 Reward Unlocked (+${rewardCoins} Coins)" else "Reward in: ${countdownSeconds}s",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isAdCompleted) Color(0xFF00E676) else NeonGold
                            )

                            Text(
                                text = if (isAdCompleted) "Verified 100%" else "${((5 - countdownSeconds) * 20)}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        LinearProgressIndicator(
                            progress = { if (isAdCompleted) 1f else (5 - countdownSeconds) / 5f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (isAdCompleted) Color(0xFF00E676) else NeonGold,
                            trackColor = Color(0xFF1E2438)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Action Button
                        if (isAdCompleted) {
                            Button(
                                onClick = onRewardEarned,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("claim_ad_reward_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color.Black
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Claim Reward & Render 4K Video 🚀",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.Black
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF151928),
                                border = BorderStroke(1.dp, Color(0xFF28324C)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = NeonGold
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Please watch the video to the end to get 4K access...",
                                        fontSize = 11.sp,
                                        color = Color(0xFFCAD4E8)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Early Quit Warning Dialog
            if (showQuitWarningDialog) {
                AlertDialog(
                    onDismissRequest = { showQuitWarningDialog = false },
                    title = {
                        Text(
                            text = "Exit Video Ad Early?",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    },
                    text = {
                        Text(
                            text = "If you close now, you will NOT receive the +$rewardCoins Render Coins, and the 4K Neural Face-Swap pipeline will NOT be unlocked.",
                            color = Color(0xFFBAC5D8),
                            fontSize = 13.sp
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showQuitWarningDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGold)
                        ) {
                            Text("Resume Video", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        OutlinedButton(
                            onClick = {
                                showQuitWarningDialog = false
                                onCloseEarly()
                            },
                            border = BorderStroke(1.dp, Color(0xFFFF5252))
                        ) {
                            Text("Quit Without Reward", color = Color(0xFFFF5252))
                        }
                    },
                    containerColor = Color(0xFF141829),
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
    }
}
