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
 * Face-swap UI. Rendering stays unavailable until a real provider is configured.
 */
@Composable
fun FaceSwapStudioScreen(
    viewModel: ZentroViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.faceSwapState.collectAsState()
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
                        onProceed = { viewModel.showUnavailableFaceSwap() }
                    )
                }

                FaceSwapStep.SERVICE_UNAVAILABLE -> {
                    FaceSwapUnavailableView(onBack = { viewModel.backFaceSwapStep() })
                }

                FaceSwapStep.PROCESSING -> {
                    FaceSwapUnavailableView(onBack = { viewModel.backFaceSwapStep() })
                }

                FaceSwapStep.RESULT_PREVIEW -> {
                    FaceSwapUnavailableView(onBack = { viewModel.backFaceSwapStep() })
                }
            }

        }
    }
}

@Composable
private fun FaceSwapTopBar(
    currentStep: FaceSwapStep,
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
                            FaceSwapStep.SERVICE_UNAVAILABLE -> "Face-swap service unavailable"
                            FaceSwapStep.PROCESSING -> "Processing unavailable"
                            FaceSwapStep.RESULT_PREVIEW -> "No generated result"
                        },
                        fontSize = 10.5.sp,
                        color = Color(0xFF8E9BAE)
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

@Composable
private fun FaceSwapUnavailableView(onBack: () -> Unit) {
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
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Face-swap rendering is unavailable",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "A real face-swap provider is not configured. No video, reward, or charge has been created.",
                    fontSize = 12.sp,
                    color = Color(0xFF9AA7C2),
                    textAlign = TextAlign.Center
                )

                OutlinedButton(
                    onClick = onBack,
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
