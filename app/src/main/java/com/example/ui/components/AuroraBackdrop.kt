package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.VeloBg
import com.example.ui.theme.VeloRose
import kotlin.math.sqrt

/**
 * Clean Crunchyroll-inspired anime cinema charcoal canvas with subtle orange horizon warmth
 * and crisp bottom-corner manga halftone screentones.
 */
@Composable
fun AuroraBackdrop(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF131419),
                    0.45f to VeloBg,
                    1.0f to Color(0xFF0A0B0E)
                )
            )
        )

        // Subtle anime flame-orange ambient rim behind lower composer dock
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(VeloRose.copy(alpha = 0.085f), Color.Transparent),
                center = Offset(w * 0.84f, h * 0.94f),
                radius = w * 0.72f
            ),
            center = Offset(w * 0.84f, h * 0.94f),
            radius = w * 0.72f
        )

        // Crisp halftone manga dot pattern tucked into bottom-left corner
        val step = 16.dp.toPx()
        val maxR = w * 0.38f
        val cols = (maxR / step).toInt()
        val dotTint = FrostWhite.copy(alpha = 0.036f)
        for (r in 0..cols) {
            for (c in 0..cols) {
                val dx = c * step
                val dy = r * step
                val dist = sqrt(dx * dx + dy * dy)
                if (dist < maxR) {
                    val frac = 1f - dist / maxR
                    val dotR = (2.0.dp.toPx()) * frac
                    if (dotR > 0.4f) {
                        drawCircle(color = dotTint, radius = dotR, center = Offset(dx, h - dy))
                    }
                }
            }
        }
    }
}
