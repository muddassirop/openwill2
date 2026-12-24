package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloRose
import kotlin.math.sin
import kotlin.random.Random

enum class AmbientSkyMode(val label: String) {
    BOTH("Sakura & Stars"),
    SNOW("Twinkling Stars"),
    SAKURA("Sakura Petals"),
    OFF("Clean");

    companion object {
        fun fromRaw(raw: String): AmbientSkyMode =
            entries.firstOrNull { it.name == raw } ?: SAKURA
    }
}

private data class SkyParticle(
    val xSeed: Float,
    val ySeed: Float,
    val speed: Float,
    val radiusDp: Float,
    val drift: Float,
    val alpha: Float,
    val spinSpeed: Float,
    val tint: Color,
    val isPetal: Boolean
)

/**
 * Poetic anime ambient layer: notched cherry-blossom petals drifting diagonally
 * and crisp 4-point twilight star sparkles in a single zero-allocation Canvas pass.
 */
@Composable
fun SnowOverlay(
    enabled: Boolean = true,
    mode: AmbientSkyMode = if (enabled) AmbientSkyMode.SAKURA else AmbientSkyMode.OFF,
    modifier: Modifier = Modifier,
    flakeCount: Int = 18
) {
    if (!enabled || mode == AmbientSkyMode.OFF) return

    val particles = remember(flakeCount, mode) {
        val rng = Random(20261225)
        List(flakeCount) { idx ->
            val isPetal = when (mode) {
                AmbientSkyMode.SAKURA -> true
                AmbientSkyMode.SNOW -> false
                AmbientSkyMode.BOTH -> idx % 2 == 0
                AmbientSkyMode.OFF -> false
            }
            val tint = if (isPetal) {
                when (idx % 3) {
                    0 -> Color(0xFFFFB7CE)
                    1 -> Color(0xFFFF96B6)
                    else -> VeloRose.copy(alpha = 0.85f)
                }
            } else {
                if (idx % 3 == 0) VeloAmber else FrostWhite
            }
            SkyParticle(
                xSeed = rng.nextFloat(),
                ySeed = rng.nextFloat(),
                speed = if (isPetal) 0.015f + rng.nextFloat() * 0.018f else 0.008f + rng.nextFloat() * 0.012f,
                radiusDp = if (isPetal) 3.4f + rng.nextFloat() * 2.4f else 2.2f + rng.nextFloat() * 1.8f,
                drift = if (isPetal) 0.028f + rng.nextFloat() * 0.025f else 0.006f + rng.nextFloat() * 0.008f,
                alpha = if (isPetal) 0.18f + rng.nextFloat() * 0.22f else 0.14f + rng.nextFloat() * 0.24f,
                spinSpeed = (if (idx % 2 == 0) 1f else -1f) * (22f + rng.nextFloat() * 34f),
                tint = tint,
                isPetal = isPetal
            )
        }
    }

    var clockSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                clockSeconds = (frameNanos - startNanos) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val d = density
        for (i in particles.indices) {
            val p = particles[i]
            val yFrac = (p.ySeed + clockSeconds * p.speed) % 1f
            val xFrac = (p.xSeed + sin(clockSeconds * 0.72f + i * 1.29f) * p.drift + 1f) % 1f
            val cx = xFrac * w
            val cy = yFrac * h
            val r = p.radiusDp * d

            if (p.isPetal) {
                val angle = (clockSeconds * p.spinSpeed + i * 41f) % 360f
                rotate(degrees = angle, pivot = Offset(cx, cy)) {
                    val petal = Path().apply {
                        moveTo(cx, cy + r * 0.9f)
                        cubicTo(cx - r * 1.1f, cy + r * 0.2f, cx - r * 0.9f, cy - r * 0.8f, cx - r * 0.18f, cy - r * 0.95f)
                        lineTo(cx, cy - r * 0.58f)
                        lineTo(cx + r * 0.18f, cy - r * 0.95f)
                        cubicTo(cx + r * 0.9f, cy - r * 0.8f, cx + r * 1.1f, cy + r * 0.2f, cx, cy + r * 0.9f)
                        close()
                    }
                    drawPath(petal, color = p.tint.copy(alpha = p.alpha))
                }
            } else {
                val twinkle = 0.6f + 0.4f * sin(clockSeconds * 2.2f + i * 1.7f)
                val sr = r * twinkle
                val ir = sr * 0.22f
                val star = Path().apply {
                    moveTo(cx, cy - sr)
                    quadraticTo(cx + ir, cy - ir, cx + sr, cy)
                    quadraticTo(cx + ir, cy + ir, cx, cy + sr)
                    quadraticTo(cx - ir, cy + ir, cx - sr, cy)
                    quadraticTo(cx - ir, cy - ir, cx, cy - sr)
                    close()
                }
                drawPath(star, color = p.tint.copy(alpha = p.alpha * twinkle))
            }
        }
    }
}
