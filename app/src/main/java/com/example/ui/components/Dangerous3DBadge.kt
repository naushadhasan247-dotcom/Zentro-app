package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 3D Dangerous Badge:
 * Hardware-accelerated continuous 3D rotation with dangerous cybernetic crimson & magenta glow.
 * Unlocks automatically if Frequency >= 50 or temporarily via AdMob rewarded video ads.
 */
@Composable
fun Dangerous3DBadge(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    showLabel: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "dangerous_3d_spin")
    val rotationYAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dangerous_angle"
    )

    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dangerous_glow"
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                rotationY = rotationYAngle
                cameraDistance = 12f * density
                scaleX = glowPulse
                scaleY = glowPulse
            }
            .shadow(8.dp, RoundedCornerShape(10.dp), spotColor = Color(0xFFFF1744))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1E0208),
        border = androidx.compose.foundation.BorderStroke(
            1.6.dp,
            Brush.sweepGradient(
                listOf(
                    Color(0xFFFF1744),
                    Color(0xFFFF2A85),
                    Color(0xFFFF9100),
                    Color(0xFFFF1744)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Dangerous,
                contentDescription = "3D Dangerous Badge",
                tint = Color(0xFFFF1744),
                modifier = Modifier.size(size)
            )
            if (showLabel) {
                Text(
                    text = "DANGEROUS",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFFF1744),
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}
