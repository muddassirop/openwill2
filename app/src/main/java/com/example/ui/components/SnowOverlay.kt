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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCyan
import com.example.ui.theme.VeloRose
import kotlin.math.sin
import kotlin.random.Random

enum class AmbientSkyMode(val label: String) {
    BOTH("Snow & Sakura"),
    SNOW("Snow"),
    SAKURA("Sakura"),
    OFF("Off");

    companion object {
        fun fromRaw(raw: String): AmbientSkyMode =
            entries.firstOrNull { it.name == raw } ?: BOTH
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
 * Lightweight anime-inspired ambient sky overlay (falling snow & drifting sakura petals)
 * rendered in a single Canvas pass with zero layout recomposition.
 */
@Composable
fun SnowOverlay(
    enabled: Boolean = true,
    mode: AmbientSkyMode = if (enabled) AmbientSkyMode.BOTH else AmbientSkyMode.OFF,
    modifier: Modifier = Modifier,
    flakeCount: Int = 26
) {
    if (!enabled || mode == AmbientSkyMode.OFF) return

    val particles = remember(flakeCount, mode) {
        val rng = Random(20261225)
        List(flakeCount) { idx ->
            val isPetal = when (mode) {
                AmbientSkyMode.SAKURA -> true
                AmbientSkyMode.SNOW -> false
                AmbientSkyMode.BOTH -> idx % 3 == 0
                AmbientSkyMode.OFF -> false
            }
            val tint = if (isPetal) {
                if (idx % 2 == 0) VeloRose else Color(0xFFFFB7CE)
            } else {
                when {
                    idx % 9 == 0 -> VeloAmber
                    idx % 5 == 0 -> VeloCyan
                    else -> FrostWhite
                }
            }
            SkyParticle(
                xSeed = rng.nextFloat(),
                ySeed = rng.nextFloat(),
                speed = if (isPetal) 0.014f + rng.nextFloat() * 0.020f else 0.016f + rng.nextFloat() * 0.026f,
                radiusDp = if (isPetal) 2.2f + rng.nextFloat() * 2.0f else 0.9f + rng.nextFloat() * 1.4f,
                drift = if (isPetal) 0.020f + rng.nextFloat() * 0.026f else 0.008f + rng.nextFloat() * 0.016f,
                alpha = if (isPetal) 0.16f + rng.nextFloat() * 0.20f else 0.09f + rng.nextFloat() * 0.20f,
                spinSpeed = (if (idx % 2 == 0) 1f else -1f) * (18f + rng.nextFloat() * 34f),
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
        val density = density
        for (i in particles.indices) {
            val p = particles[i]
            val yFrac = (p.ySeed + clockSeconds * p.speed) % 1f
            val xFrac = (p.xSeed + sin(clockSeconds * 0.85f + i * 1.17f) * p.drift + 1f) % 1f
            val cx = xFrac * w
            val cy = yFrac * h
            if (p.isPetal) {
                val r = p.radiusDp * density
                val angle = (clockSeconds * p.spinSpeed + i * 37f) % 360f
                rotate(degrees = angle, pivot = Offset(cx, cy)) {
                    drawOval(
                        color = p.tint.copy(alpha = p.alpha),
                        topLeft = Offset(cx - r * 0.8f, cy - r * 0.48f),
                        size = Size(r * 1.6f, r * 0.96f)
                    )
                }
            } else {
                drawCircle(
                    color = p.tint.copy(alpha = p.alpha),
                    radius = p.radiusDp * density,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
