package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 3D Rotating Gold VIP Badge with continuous hardware-accelerated 3D Y-axis rotation,
 * specular metallic sheen, and neon gold glow aura.
 */
@Composable
fun GoldVip3DBadge(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    showLabel: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "gold_vip_spin")
    val rotationYAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vip_angle"
    )

    val shimmerPulse by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vip_shimmer"
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                rotationY = rotationYAngle
                cameraDistance = 12f * density
                scaleX = shimmerPulse
                scaleY = shimmerPulse
            }
            .shadow(6.dp, RoundedCornerShape(10.dp), spotColor = Color(0xFFFFD700)),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1F1403),
        border = androidx.compose.foundation.BorderStroke(
            1.5.dp,
            Brush.sweepGradient(
                listOf(
                    Color(0xFFFFD700),
                    Color(0xFFFFF8E1),
                    Color(0xFFFF8F00),
                    Color(0xFFFFD700)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WorkspacePremium,
                contentDescription = "VIP Gold 3D",
                tint = Color(0xFFFFD700),
                modifier = Modifier.size(size)
            )
            if (showLabel) {
                Text(
                    text = "VIP GOLD",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFFFD700),
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}
