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
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = StudioEmerald,
    onTertiary = Color.White,
    tertiaryContainer = StudioEmeraldContainer,
    onTertiaryContainer = Color(0xFF022C22),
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
    onPrimary = Color(0xFF041C2C),
    primaryContainer = DarkCyanContainer,
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = DarkSkySecondary,
    onSecondary = Color(0xFF1E1042),
    secondaryContainer = Color(0xFF23184A),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = DarkMintTertiary,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = DarkMintContainer,
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = StudioErrorDark,
    onError = Color(0xFF450A0A)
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
