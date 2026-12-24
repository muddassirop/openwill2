package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ColorMixOrangeContainer = Color(0xFF361908)
private val ColorMixAmberContainer = Color(0xFF33260C)
private val ColorMixSkyContainer = Color(0xFF13253D)
private val ColorMixErrorContainer = Color(0xFF3A151B)

private val VeloDarkColorScheme = darkColorScheme(
    primary = VeloRose,
    onPrimary = Color.White,
    primaryContainer = ColorMixOrangeContainer,
    onPrimaryContainer = Color(0xFFFF8F47),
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
    error = Color(0xFFFF5468),
    onError = Color.White,
    errorContainer = ColorMixErrorContainer,
    onErrorContainer = Color(0xFFFF8A98)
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
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VeloDarkColorScheme,
        typography = VeloTypography,
        shapes = VeloShapes,
        content = content
    )
}
