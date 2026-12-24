package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorMixEmeraldContainer = androidx.compose.ui.graphics.Color(0xFF0E2C26)
private val ColorMixCobaltContainer = androidx.compose.ui.graphics.Color(0xFF142442)
private val ColorMixAmberContainer = androidx.compose.ui.graphics.Color(0xFF2E2216)
private val ColorMixRoseContainer = androidx.compose.ui.graphics.Color(0xFF311622)

private val VeloDarkColorScheme = darkColorScheme(
    primary = VeloEmerald,
    onPrimary = VeloOnAccent,
    primaryContainer = ColorMixEmeraldContainer,
    onPrimaryContainer = VeloEmerald,
    secondary = VeloCobalt,
    onSecondary = VeloOnAccent,
    secondaryContainer = ColorMixCobaltContainer,
    onSecondaryContainer = VeloCobalt,
    tertiary = VeloAmber,
    onTertiary = VeloOnAccent,
    tertiaryContainer = ColorMixAmberContainer,
    onTertiaryContainer = VeloAmber,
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
    error = VeloRose,
    onError = VeloOnAccent,
    errorContainer = ColorMixRoseContainer,
    onErrorContainer = VeloRose
)

val VeloShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
