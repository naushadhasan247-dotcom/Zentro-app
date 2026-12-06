package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class AppColorTheme(
    val id: String,
    val name: String,
    val primary: androidx.compose.ui.graphics.Color,
    val secondary: androidx.compose.ui.graphics.Color
)

val ZentroAppColorThemes = listOf(
    AppColorTheme("royal_gold", "Royal Gold", androidx.compose.ui.graphics.Color(0xFFFFC857), androidx.compose.ui.graphics.Color(0xFFFF8A00)),
    AppColorTheme("neon_purple", "Neon Purple", androidx.compose.ui.graphics.Color(0xFFC77DFF), androidx.compose.ui.graphics.Color(0xFF7B2CBF)),
    AppColorTheme("cyber_blue", "Cyber Blue", androidx.compose.ui.graphics.Color(0xFF3BCEFF), androidx.compose.ui.graphics.Color(0xFF2563EB)),
    AppColorTheme("emerald_green", "Emerald Green", androidx.compose.ui.graphics.Color(0xFF4ADE80), androidx.compose.ui.graphics.Color(0xFF10B981)),
    AppColorTheme("sunset_pink", "Sunset Pink", androidx.compose.ui.graphics.Color(0xFFFF5FA2), androidx.compose.ui.graphics.Color(0xFFFF7B54)),
    AppColorTheme("classic_dark", "Classic Dark", ZentroCyan, ZentroPurple)
)

@Composable
fun ZentroTheme(
    themeName: String = "classic_dark",
    content: @Composable () -> Unit
) {
    val selectedTheme = ZentroAppColorThemes.firstOrNull { it.id == themeName }
        ?: ZentroAppColorThemes.last()
    val colorScheme = darkColorScheme(
        primary = selectedTheme.primary,
        onPrimary = ZentroBackground,
        primaryContainer = ZentroSurfaceVariant,
        onPrimaryContainer = selectedTheme.primary,
        secondary = selectedTheme.secondary,
        onSecondary = ZentroTextPrimary,
        tertiary = selectedTheme.secondary,
        onTertiary = ZentroBackground,
        background = ZentroBackground,
        onBackground = ZentroTextPrimary,
        surface = ZentroSurface,
        onSurface = ZentroTextPrimary,
        surfaceVariant = ZentroSurfaceVariant,
        onSurfaceVariant = ZentroTextSecondary,
        outline = selectedTheme.primary.copy(alpha = 0.38f)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            window?.let {
                it.statusBarColor = colorScheme.background.toArgb()
                it.navigationBarColor = colorScheme.background.toArgb()
                WindowCompat.getInsetsController(it, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
