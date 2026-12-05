package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val ZentroDarkColorScheme = darkColorScheme(
    primary = ZentroCyan,
    onPrimary = ZentroBackground,
    primaryContainer = ZentroSurfaceVariant,
    onPrimaryContainer = ZentroCyan,
    secondary = ZentroPurple,
    onSecondary = ZentroTextPrimary,
    tertiary = ZentroGold,
    onTertiary = ZentroBackground,
    background = ZentroBackground,
    onBackground = ZentroTextPrimary,
    surface = ZentroSurface,
    onSurface = ZentroTextPrimary,
    surfaceVariant = ZentroSurfaceVariant,
    onSurfaceVariant = ZentroTextSecondary,
    outline = ZentroCardBorder
)

@Composable
fun ZentroTheme(
    darkTheme: Boolean = true, // Default to ultra-slick Dark Studio theme
    content: @Composable () -> Unit
) {
    val colorScheme = ZentroDarkColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            window?.let {
                it.statusBarColor = ZentroBackground.toArgb()
                it.navigationBarColor = ZentroBackground.toArgb()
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
