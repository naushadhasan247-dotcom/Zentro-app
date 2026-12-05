package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * Official Zentro Logo rendered with Ultra-Premium Neon Styling:
 * Multi-layer electric neon ring, high-voltage gradient sweep, outer glow halo,
 * inner cyber prism core, and glowing orbital jewel.
 */
@Composable
fun ZentroOfficialLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    showText: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.06f)) {
                val strokeWidth = this.size.width * 0.18f
                val radius = (this.size.width - strokeWidth) / 2f
                val centerOffset = Offset(this.size.width / 2f, this.size.height / 2f)

                // 1. Soft Outer Neon Glow Halo
                val glowGradient = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFFFF007F).copy(alpha = 0.45f), // Neon Magenta
                        Color(0xFF9D00FF).copy(alpha = 0.5f),  // Laser Purple
                        Color(0xFF00F0FF).copy(alpha = 0.55f), // Electric Cyan
                        Color(0xFF00FF9D).copy(alpha = 0.45f), // Cyber Mint
                        Color(0xFFFFD700).copy(alpha = 0.5f),  // Neon Gold
                        Color(0xFFFF007F).copy(alpha = 0.45f)
                    ),
                    center = centerOffset
                )
                drawCircle(
                    brush = glowGradient,
                    radius = radius + (strokeWidth * 0.4f),
                    center = centerOffset,
                    style = Stroke(width = strokeWidth * 1.6f)
                )

                // 2. High-Voltage Crisp Neon Ring
                val neonGradient = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFFFF007F), // Neon Magenta
                        Color(0xFF9D00FF), // Violet Neon
                        Color(0xFF00E5FF), // Pure Electric Cyan
                        Color(0xFF00FFA3), // Cyber Emerald
                        Color(0xFFFFEA00), // Pure Electric Gold
                        Color(0xFFFF007F)
                    ),
                    center = centerOffset
                )
                drawCircle(
                    brush = neonGradient,
                    radius = radius,
                    center = centerOffset,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // 3. Inner Concentric Delicate Neon Accent
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = radius - (strokeWidth * 0.7f),
                    center = centerOffset,
                    style = Stroke(width = strokeWidth * 0.25f)
                )

                // 4. Glowing Satellite Orbit Jewel at Top-Right
                val dotRadius = strokeWidth * 0.55f
                val dotCenter = Offset(
                    this.size.width * 0.86f,
                    this.size.height * 0.14f
                )
                // Jewel Glow
                drawCircle(
                    color = Color(0xFF00F0FF).copy(alpha = 0.6f),
                    radius = dotRadius * 1.6f,
                    center = dotCenter
                )
                // Jewel Core
                drawCircle(
                    color = Color.White,
                    radius = dotRadius * 0.7f,
                    center = dotCenter
                )
            }
        }

        if (showText) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Nestroflox",
                fontSize = (size.value * 0.35f).sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
fun VipVerifiedBadge(modifier: Modifier = Modifier, isLarge: Boolean = false) {
    val size = if (isLarge) 20.dp else 16.dp
    val iconSize = if (isLarge) 14.dp else 11.dp

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(ZentroCyan, ZentroGold)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "VIP Verified Badge",
            tint = Color.Black,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun AdMobBannerView(
    modifier: Modifier = Modifier,
    unitId: String = "ca-app-pub-3940256099942544/6300978111",
    onAdClicked: () -> Unit = {}
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable { onAdClicked() }
            .testTag("admob_banner_view"),
        shape = RoundedCornerShape(10.dp),
        color = ZentroSurfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, ZentroCardBorder.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = ZentroGold.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ZentroGold)
                ) {
                    Text(
                        text = "Ad",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = ZentroGold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Zentro Studio Pro 4K • Hardware Accelerated",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ZentroTextPrimary
                    )
                    Text(
                        text = "Sponsored 4K Link • 120Hz Fast Render",
                        fontSize = 10.sp,
                        color = ZentroTextSecondary
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = "Sponsored Link",
                tint = ZentroCyan,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun ZentroTopBar(
    title: String = "ZENTRO 4K",
    onFaceSwapClick: () -> Unit,
    onChatsClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // 3D Rotating Rounding Follower Counter Widget
        val infiniteTransition = rememberInfiniteTransition(label = "top_bar_spin")
        val autoSpin by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "top_bar_spin_anim"
        )

        Surface(
            modifier = Modifier
                .graphicsLayer {
                    rotationY = autoSpin
                    cameraDistance = 14f * density
                }
                .clip(RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF140D26),
            border = androidx.compose.foundation.BorderStroke(
                1.5.dp,
                Brush.sweepGradient(
                    listOf(ZentroCyan, ZentroNeonPink, ZentroGold, ZentroCyan)
                )
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(ZentroCyan, ZentroNeonPink))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "100M",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = ZentroCyan.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(0.8.dp, ZentroCyan)
                        ) {
                            Text(
                                text = "4K",
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                color = ZentroCyan,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 0.5.dp)
                            )
                        }
                    }
                    Text(
                        text = "FOLLOWERS",
                        fontSize = 7.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ZentroCyan,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            // AI Face-Swap Quick Button
            IconButton(
                onClick = onFaceSwapClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ZentroPurple.copy(alpha = 0.25f))
                    .border(1.dp, ZentroPurple.copy(alpha = 0.5f), CircleShape)
                    .testTag("faceswap_top_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Face,
                    contentDescription = "AI Video Face-Swap Studio",
                    tint = ZentroCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Chat button
            IconButton(
                onClick = onChatsClick,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("chat_top_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = "Encrypted Chats",
                    tint = ZentroTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Settings button
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("settings_top_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Account Settings",
                    tint = ZentroTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
