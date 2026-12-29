package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import androidx.compose.material3.lightColorScheme

private val ColorMixOrangeContainer = Color(0xFF361908)
private val ColorMixAmberContainer = Color(0xFF33260C)
private val ColorMixSkyContainer = Color(0xFF13253D)
private val ColorMixErrorContainer = Color(0xFF3A151B)

private val VeloDarkColorScheme = darkColorScheme(
    primary = VeloRose,
    onPrimary = VeloOnAccent,
    primaryContainer = ColorMixOrangeContainer,
    onPrimaryContainer = Color(0xFFFFA56B),
    secondary = VeloAmber,
    onSecondary = VeloOnAccent,
    secondaryContainer = ColorMixAmberContainer,
    onSecondaryContainer = VeloAmber,
    tertiary = VeloCobalt,
    onTertiary = VeloOnAccent,
    tertiaryContainer = ColorMixSkyContainer,
    onTertiaryContainer = VeloCobalt,
    background = VeloBg,
    onBackground = VeloTextPrimary,
    surface = VeloBgElevated,
    onSurface = VeloTextPrimary,
    surfaceVariant = VeloSurface,
    onSurfaceVariant = VeloTextSecondary,
    surfaceContainerLowest = VeloBg,
    surfaceContainerLow = VeloBgElevated,
    surfaceContainer = VeloSurface,
    surfaceContainerHigh = VeloSurfaceHigh,
    surfaceContainerHighest = VeloSurfaceHighest,
    outline = VeloOutline,
    outlineVariant = VeloOutlineVariant,
    error = Color(0xFFFF6B7D),
    onError = VeloOnAccent,
    errorContainer = ColorMixErrorContainer,
    onErrorContainer = Color(0xFFFFA3B0)
)

private val VeloLightColorScheme = lightColorScheme(
    primary = Color(0xFFC24400),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3D1),
    onPrimaryContainer = Color(0xFF3D1400),
    secondary = Color(0xFF7A5300),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE9B8),
    onSecondaryContainer = Color(0xFF2B1A00),
    tertiary = Color(0xFF0057A8),
    onTertiary = Color.White,
    background = VeloLightBg,
    onBackground = VeloLightText,
    surface = VeloLightSurface,
    onSurface = VeloLightText,
    surfaceVariant = VeloLightSurfaceHigh,
    onSurfaceVariant = VeloLightTextMuted,
    outline = VeloLightOutline,
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

// Punchy Crunchyroll / manga-panel shapes
val VeloShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun VeloCodeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) VeloDarkColorScheme else VeloLightColorScheme,
        typography = VeloTypography,
        shapes = VeloShapes,
        content = content
    )
}
