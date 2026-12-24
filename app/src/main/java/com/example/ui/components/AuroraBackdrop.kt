package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.min

/**
 * Pure OLED pitch-obsidian canvas with ultra-subtle architectural lighting.
 * Removes busy moving RGB gradients so artwork, typography, and glass surfaces breathe cleanly.
 */
@Composable
fun AuroraBackdrop(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val r = min(w, h)

        // Deep OLED pitch-obsidian base
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF080A10), Color(0xFF050609), Color(0xFF040507))
            )
        )

        // Whisper-quiet upper spotlight
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1A2540).copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.04f),
                radius = r * 1.15f
            ),
            center = Offset(w * 0.5f, h * 0.04f),
            radius = r * 1.15f
        )

        // Subtle warm sakura ambient ground behind composer dock
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF3A1A29).copy(alpha = 0.14f), Color.Transparent),
                center = Offset(w * 0.72f, h * 0.96f),
                radius = r * 0.85f
            ),
            center = Offset(w * 0.72f, h * 0.96f),
            radius = r * 0.85f
        )
    }
}
