package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = StudioNavy,
    onPrimary = Color.White,
    primaryContainer = StudioNavyContainer,
    onPrimaryContainer = StudioNavy,
    secondary = StudioCobalt,
    onSecondary = Color.White,
    secondaryContainer = StudioCobaltContainer,
    onSecondaryContainer = Color(0xFF001D36),
    tertiary = StudioEmerald,
    onTertiary = Color.White,
    tertiaryContainer = StudioEmeraldContainer,
    onTertiaryContainer = Color(0xFF002116),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StudioError,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = DarkCyanPrimary,
    onPrimary = Color(0xFF002F54),
    primaryContainer = DarkCyanContainer,
    onPrimaryContainer = Color(0xFFD6E4F8),
    secondary = DarkSkySecondary,
    onSecondary = Color(0xFF072B47),
    secondaryContainer = Color(0xFF173A58),
    onSecondaryContainer = Color(0xFFD9ECFF),
    tertiary = DarkMintTertiary,
    onTertiary = Color(0xFF00382B),
    tertiaryContainer = DarkMintContainer,
    onTertiaryContainer = Color(0xFFC8F7E5),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = StudioErrorDark,
    onError = Color(0xFF410002)
)

@Composable
fun SmartIdPrintTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = SmartIdTypography,
        content = content
    )
}
