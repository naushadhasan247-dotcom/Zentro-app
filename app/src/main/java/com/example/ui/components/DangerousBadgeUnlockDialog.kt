package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
fun DangerousBadgeUnlockDialog(
    frequencyCount: Long,
    isPermanentUnlocked: Boolean,
    isTemporaryActive: Boolean,
    expiryTimestamp: Long,
    adsWatched: Int,
    onWatchAd: (daysToAdd: Int, batchCount: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val currentTime = System.currentTimeMillis()
    val remainingMillis = (expiryTimestamp - currentTime).coerceAtLeast(0L)
    val remainingDays = remainingMillis / (24 * 60 * 60 * 1000L)
    val remainingHours = (remainingMillis % (24 * 60 * 60 * 1000L)) / (60 * 60 * 1000L)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .border(
                    1.5.dp,
                    Brush.linearGradient(
                        listOf(Color(0xFFFF1744), Color(0xFFFF2A85), Color(0xFF00E5FF))
                    ),
                    RoundedCornerShape(24.dp)
                ),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF140208)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 3D Dangerous Badge in Center
                Dangerous3DBadge(size = 28.dp, showLabel = true)

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "3D Dangerous Badge Hub",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )

                Text(
                    text = "Exclusive Neon Cybernetic Status",
                    fontSize = 11.sp,
                    color = Color(0xFFFF80AB)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Current Unlock Status Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isPermanentUnlocked -> Color(0xFF00382B)
                        isTemporaryActive -> Color(0xFF280B1E)
                        else -> Color(0xFF261016)
                    },
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        when {
                            isPermanentUnlocked -> Color(0xFF00E676)
                            isTemporaryActive -> Color(0xFFFF2A85)
                            else -> Color(0xFFFF1744)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                isPermanentUnlocked -> Icons.Default.Verified
                                isTemporaryActive -> Icons.Default.HourglassTop
                                else -> Icons.Default.Lock
                            },
                            contentDescription = null,
                            tint = when {
                                isPermanentUnlocked -> Color(0xFF00E676)
                                isTemporaryActive -> Color(0xFFFF2A85)
                                else -> Color(0xFFFF1744)
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isPermanentUnlocked -> "UNLOCKED PERMANENTLY (50+ Frequency)"
                                isTemporaryActive -> "ACTIVE PASS: ${remainingDays}d ${remainingHours}h remaining"
                                else -> "LOCKED • Watch Ad or Hit 50 Frequency"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Frequency Milestone Progress
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF220510)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Milestone: 50 Frequency",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "$frequencyCount / 50",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF00E5FF)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (frequencyCount.toFloat() / 50f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Color(0xFF00E5FF),
                            trackColor = Color(0xFF400A1F)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isPermanentUnlocked) "✓ Permanent Milestone Unlocked!" else "Hit 50 Frequency to unlock permanently!",
                            fontSize = 9.5.sp,
                            color = if (isPermanentUnlocked) Color(0xFF00E676) else Color(0xFFC7CDDE)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // AdMob Video Rewards Pass Options
                Text(
                    text = "Watch AdMob Rewarded Videos:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFFF80AB),
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Option 1: 1 Ad = 3 Days Unlock
                RewardPassButton(
                    title = "1 Ad = 3 Days Unlock",
                    subtitle = "Instant temporary pass (+3 days)",
                    onClick = { onWatchAd(3, 1) }
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Option 2: 2 Ads = 6 Days Unlock
                RewardPassButton(
                    title = "2 Ads = 6 Days Unlock",
                    subtitle = "Extended temporary pass (+6 days)",
                    onClick = { onWatchAd(6, 2) }
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Option 3: 10 Ads = 1 Month Premium Access
                RewardPassButton(
                    title = "10 Ads = 1 Month (30 Days) Access",
                    subtitle = "Premium monthly pass (+30 days)",
                    isFeatured = true,
                    onClick = { onWatchAd(30, 10) }
                )

                Spacer(modifier = Modifier.height(14.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_dangerous_dialog_button")
                ) {
                    Text("Close", color = Color(0xFF00E5FF), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun RewardPassButton(
    title: String,
    subtitle: String,
    isFeatured: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                1.dp,
                if (isFeatured) Color(0xFFFF2A85) else Color(0xFFFF1744).copy(alpha = 0.5f),
                RoundedCornerShape(12.dp)
            ),
        color = if (isFeatured) Color(0xFF380718) else Color(0xFF1E040D),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PlayCircle,
                    contentDescription = null,
                    tint = if (isFeatured) Color(0xFFFF2A85) else Color(0xFFFF1744),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = subtitle,
                        fontSize = 9.5.sp,
                        color = Color(0xFFC7CDDE)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isFeatured) Color(0xFFFF2A85) else Color(0xFFFF1744).copy(alpha = 0.3f)
            ) {
                Text(
                    text = "WATCH 🎬",
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}
