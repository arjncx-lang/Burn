package com.example.bulk.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    background        = Color(0xFFF2F4F8),
    surface           = Color(0xFFFFFFFF),
    surfaceVariant    = Color(0xFFF1F5F9),
    onBackground      = Color(0xFF1E293B),
    onSurface         = Color(0xFF1E293B),
    onSurfaceVariant  = Color(0xFF64748B),
    outline           = Color(0xFFCBD5E1),
    outlineVariant    = Color(0xFFE2E8F0),
    primary           = Color(0xFF6366F1),
    onPrimary         = Color.White,
    secondary         = Color(0xFF22C55E),
    onSecondary       = Color.White,
    tertiary          = Color(0xFFF59E0B),
    error             = Color(0xFFEF4444),
    onError           = Color.White
)

private val DarkColors = darkColorScheme(
    background        = PitchBlack,
    surface           = PitchSurface,
    surfaceVariant    = PitchVariant,
    onBackground      = Color(0xFFF5F5F5),
    onSurface         = Color(0xFFF5F5F5),
    onSurfaceVariant  = PitchMuted,
    outline           = PitchOutline,
    outlineVariant    = Color(0xFF242424),
    primary           = Color(0xFF818CF8),
    onPrimary         = Color.White,
    secondary         = Color(0xFF4ADE80),
    onSecondary       = PitchBlack,
    tertiary          = Color(0xFFFBBF24),
    error             = Color(0xFFF87171),
    onError           = PitchBlack
)

@Composable
fun BulkTheme(darkTheme: Boolean = AppThemeState.isDarkMode, content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography  = Typography,
        content     = content
    )
}
