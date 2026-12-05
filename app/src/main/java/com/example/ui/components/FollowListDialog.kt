package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.User

/**
 * Tap "Followers" or "Following" on a profile to see the real list.
 *  - already following  -> "Following" (tap to unfollow)
 *  - they follow me, I don't follow them -> "Follow Back"
 *  - otherwise -> "Follow"
 */
@Composable
fun FollowListDialog(
    title: String,
    users: List<User>,
    myId: String,
    followingIds: Set<String>,
    followerIds: Set<String>,
    onToggleFollow: (User) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF12101F),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .border(1.dp, Color(0xFF3B2D5C), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$title (${users.size})",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                if (users.isEmpty()) {
                    Text(
                        text = "No one here yet.",
                        color = Color(0xFF8A94A6),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(users, key = { it.id }) { user ->
                            val iFollow = user.id in followingIds
                            val followsMe = user.id in followerIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val avatar = when (user.avatarUrl) {
                                    "zentro_chat_bg" -> R.drawable.zentro_chat_bg
                                    "ic_zentro_logo" -> R.drawable.ic_zentro_logo
                                    else -> R.drawable.zentro_vip_hero
                                }
                                Image(
                                    painter = painterResource(id = avatar),
                                    contentDescription = user.fullName,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1E1735)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.fullName,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${user.username}" + if (iFollow && followsMe) " • Friends" else "",
                                        color = Color(0xFF8A94A6),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (user.id != myId) {
                                    val label = when {
                                        iFollow -> "Following"
                                        followsMe -> "Follow Back"
                                        else -> "Follow"
                                    }
                                    Button(
                                        onClick = { onToggleFollow(user) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (iFollow) Color(0xFF1E2332) else Color(0xFF00E5FF),
                                            contentColor = if (iFollow) Color.White else Color.Black
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
