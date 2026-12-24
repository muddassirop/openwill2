package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Openwill Obsidian Pitch & Porcelain Editorial Palette
val VeloBg = Color(0xFF050609)             // True OLED pitch obsidian
val VeloBgElevated = Color(0xFF0B0D13)     // Deep smoked obsidian
val VeloSurface = Color(0xFF10131B)        // Smoked glass fill
val VeloSurfaceHigh = Color(0xFF181C27)    // Elevated interactive surface
val VeloSurfaceHighest = Color(0xFF232938) // Pressed / focus surface
val VeloOutline = Color(0xFF262C3B)
val VeloOutlineVariant = Color(0xFF161A24)

// Restraint-first Signature Accents
val VeloEmerald = Color(0xFF63E6BE)        // Live status indicator dot only
val VeloEmeraldDim = Color(0xFF298E71)
val VeloCobalt = Color(0xFF94BDFF)         // Soft moonlight blue
val VeloViolet = Color(0xFFC2B2FF)         // Subtle dusk lavender
val VeloAmber = Color(0xFFF0CB92)          // Warm champagne gold
val VeloRose = Color(0xFFFF91AE)           // Sakura rose (studio primary mark)
val VeloCyan = Color(0xFF8DE6F4)           // Glacial mist cyan
val FrostWhite = Color(0xFFF6F7FA)         // Crisp porcelain white ink

// Text Hierarchy
val VeloTextPrimary = Color(0xFFF6F7FA)
val VeloTextSecondary = Color(0xFF969EB0)
val VeloTextMuted = Color(0xFF5C6475)
val VeloOnAccent = Color(0xFF050609)

// Directional Specular Glass Brushes (top-lit milled glass)
val SpecularBorderBrush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.20f),
        Color.White.copy(alpha = 0.06f),
        Color.White.copy(alpha = 0.02f)
    )
)

val SpecularBorderSoftBrush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.13f),
        Color.White.copy(alpha = 0.04f),
        Color.White.copy(alpha = 0.015f)
    )
)

val GlassSurfaceBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xD9161A25),
        Color(0xD90E1118)
    )
)

val GlassDockBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xEB171B26),
        Color(0xEB0D1017)
    )
)

// Syntax Highlighting Tokens (refined muted luxury tones for Code viewer)
val SynKeyword = Color(0xFFCDB6FF)
val SynString = Color(0xFF8CE5BE)
val SynComment = Color(0xFF5B6478)
val SynNumber = Color(0xFFF0CB92)
val SynType = Color(0xFF94BDFF)
val SynFunction = Color(0xFF8DE6F4)
val SynOperator = Color(0xFFFF91AE)
val SynAnnotation = Color(0xFFF5E2A6)

// Light fallback
val VeloLightBg = Color(0xFFF6F7FA)
val VeloLightSurface = Color(0xFFFFFFFF)
val VeloLightSurfaceHigh = Color(0xFFECEFF4)
val VeloLightOutline = Color(0xFFD5DAE4)
val VeloLightText = Color(0xFF0B0E14)
val VeloLightTextMuted = Color(0xFF4E5668)
val VeloLightPrimary = Color(0xFF0F7A5E)
