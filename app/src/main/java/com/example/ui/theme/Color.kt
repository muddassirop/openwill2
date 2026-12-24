package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Openwill Anime Studio Palette — Bold Crunchyroll Sunset Orange & Deep Cinema Charcoal
val VeloBg = Color(0xFF0B0C0F)             // True anime theater black-charcoal
val VeloBgElevated = Color(0xFF141519)     // Signature Crunchyroll-style dark charcoal
val VeloSurface = Color(0xFF1D1E24)        // Crisp anime panel surface
val VeloSurfaceHigh = Color(0xFF272932)    // Elevated interactive card
val VeloSurfaceHighest = Color(0xFF343742) // Pressed / focus surface
val VeloOutline = Color(0xFF3C3F4D)        // Clean ink rule
val VeloOutlineVariant = Color(0xFF252730)

// Punchy Anime Brand Accents
val VeloEmerald = Color(0xFF2CE094)        // Live / ready emerald
val VeloEmeraldDim = Color(0xFF157A50)
val VeloCobalt = Color(0xFF4DA3FF)         // Crisp anime sky blue
val VeloViolet = Color(0xFFA78BFA)         // Dusk violet
val VeloAmber = Color(0xFFFFBA38)          // Golden-hour sunset highlight
val VeloRose = Color(0xFFFD6301)           // Iconic Openwill Anime Flame Orange (matches launcher icon)
val VeloCyan = Color(0xFF38BDF8)           // Bright sky cyan
val FrostWhite = Color(0xFFFFFBF5)         // Clean manga cream-white ink

// Text Hierarchy
val VeloTextPrimary = Color(0xFFFFFBF5)
val VeloTextSecondary = Color(0xFFB3B7C4)
val VeloTextMuted = Color(0xFF727788)
val VeloOnAccent = Color(0xFF101014)

// Crisp Anime Panel Border Brushes
val SpecularBorderBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFFFBF5).copy(alpha = 0.20f),
        Color(0xFFFD6301).copy(alpha = 0.16f),
        Color(0xFFFFFBF5).copy(alpha = 0.06f)
    )
)

val SpecularBorderSoftBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFFFBF5).copy(alpha = 0.14f),
        Color(0xFFFFFBF5).copy(alpha = 0.05f),
        Color(0xFFFFFBF5).copy(alpha = 0.03f)
    )
)

val GlassSurfaceBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xF0202229),
        Color(0xF015161B)
    )
)

val GlassDockBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xF71E2027),
        Color(0xF7131419)
    )
)

// Syntax Highlighting Tokens (crisp anime dark IDE)
val SynKeyword = Color(0xFFFF7A2E)
val SynString = Color(0xFF4BE0A0)
val SynComment = Color(0xFF727788)
val SynNumber = Color(0xFFFFBA38)
val SynType = Color(0xFF6BB5FF)
val SynFunction = Color(0xFF38BDF8)
val SynOperator = Color(0xFFFF8F6B)
val SynAnnotation = Color(0xFFFFD166)

// Light fallback
val VeloLightBg = Color(0xFFFFFBF5)
val VeloLightSurface = Color(0xFFFFFFFF)
val VeloLightSurfaceHigh = Color(0xFFF3EFE8)
val VeloLightOutline = Color(0xFFD9D3C9)
val VeloLightText = Color(0xFF141519)
val VeloLightTextMuted = Color(0xFF5A5D68)
val VeloLightPrimary = Color(0xFFFD6301)
