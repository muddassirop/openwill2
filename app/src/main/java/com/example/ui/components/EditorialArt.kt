package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloBg
import com.example.ui.theme.VeloCobalt
import com.example.ui.theme.VeloCyan
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class PosterVariant {
    AUTH_HORIZON,
    CHAT_MOTIF,
    STUDIO_VIDEO,
    CODE_GUIDE,
    SCENE_DIRECTOR,
    STUDIO_HEADER,
    PRESET_ORBIT,
    PRESET_PRISM,
    PRESET_WAVE,
    PRESET_ARC,
    PRESET_GRID,
    PRESET_PULSE
}

/**
 * Openwill anime hanko-seal star mark: a crisp 4-point Shinkai twilight star
 * inside a crimson-accented diamond stamp.
 */
@Composable
fun OpenwillMark(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    inkColor: Color = FrostWhite,
    accentColor: Color = VeloRose
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val outerR = w * 0.44f
        val innerR = w * 0.14f

        // Crimson diamond stamp ring behind the star
        val diamond = Path().apply {
            moveTo(cx, h * 0.08f)
            lineTo(w * 0.92f, cy)
            lineTo(cx, h * 0.92f)
            lineTo(w * 0.08f, cy)
            close()
        }
        drawPath(
            path = diamond,
            color = accentColor.copy(alpha = 0.25f)
        )
        drawPath(
            path = diamond,
            color = accentColor,
            style = Stroke(width = (w * 0.085f).coerceAtLeast(1.2f))
        )

        // Crisp 4-point anime sparkle star in cream ink
        val star = Path().apply {
            moveTo(cx, cy - outerR)
            quadraticTo(cx + innerR * 0.3f, cy - innerR * 0.3f, cx + outerR, cy)
            quadraticTo(cx + innerR * 0.3f, cy + innerR * 0.3f, cx, cy + outerR)
            quadraticTo(cx - innerR * 0.3f, cy + innerR * 0.3f, cx - outerR, cy)
            quadraticTo(cx - innerR * 0.3f, cy - innerR * 0.3f, cx, cy - outerR)
            close()
        }
        drawPath(path = star, color = inkColor)
    }
}

private fun DrawScope.drawStarSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    val ir = radius * 0.20f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + ir, center.y - ir, center.x + radius, center.y)
        quadraticTo(center.x + ir, center.y + ir, center.x, center.y + radius)
        quadraticTo(center.x - ir, center.y + ir, center.x - radius, center.y)
        quadraticTo(center.x - ir, center.y - ir, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawSakuraPetal(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    color: Color
) {
    rotate(degrees = angleDeg, pivot = center) {
        val path = Path().apply {
            moveTo(center.x, center.y + radius * 0.9f)
            cubicTo(
                center.x - radius * 1.1f, center.y + radius * 0.2f,
                center.x - radius * 0.95f, center.y - radius * 0.85f,
                center.x - radius * 0.16f, center.y - radius * 0.95f
            )
            // Classic sakura petal notch
            lineTo(center.x, center.y - radius * 0.62f)
            lineTo(center.x + radius * 0.16f, center.y - radius * 0.95f)
            cubicTo(
                center.x + radius * 0.95f, center.y - radius * 0.85f,
                center.x + radius * 1.1f, center.y + radius * 0.2f,
                center.x, center.y + radius * 0.9f
            )
            close()
        }
        drawPath(path, color = color)
    }
}

private fun DrawScope.drawHalftoneCorner(
    originX: Float,
    originY: Float,
    maxRadius: Float,
    step: Float,
    color: Color
) {
    val cols = (maxRadius / step).toInt()
    for (r in 0..cols) {
        for (c in 0..cols) {
            val dx = c * step
            val dy = r * step
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            if (dist < maxRadius) {
                val frac = 1f - dist / maxRadius
                val dotR = (step * 0.28f) * frac
                if (dotR > 0.6f) {
                    val px = if (originX == 0f) dx else originX - dx
                    val py = if (originY == 0f) dy else originY - dy
                    drawCircle(color = color, radius = dotR, center = Offset(px, py))
                }
            }
        }
    }
}

private fun DrawScope.drawShinkaiClouds(
    baseY: Float,
    w: Float,
    h: Float,
    bodyColor: Color,
    rimColor: Color,
    direction: Float = 1f
) {
    val puffOffsets = listOf(
        Triple(0.08f, -0.02f, 0.11f),
        Triple(0.22f, -0.07f, 0.14f),
        Triple(0.38f, -0.04f, 0.12f),
        Triple(0.55f, -0.09f, 0.16f),
        Triple(0.73f, -0.05f, 0.13f),
        Triple(0.89f, -0.01f, 0.12f)
    )
    // Rim highlight (upper lit edge)
    puffOffsets.forEach { (xf, yf, rf) ->
        val cx = if (direction > 0f) w * xf else w * (1f - xf)
        drawCircle(
            color = rimColor,
            radius = w * rf,
            center = Offset(cx, baseY + h * yf - 4.dp.toPx())
        )
    }
    // Cel-shaded cloud belly
    puffOffsets.forEach { (xf, yf, rf) ->
        val cx = if (direction > 0f) w * xf else w * (1f - xf)
        drawCircle(
            color = bodyColor,
            radius = w * rf,
            center = Offset(cx, baseY + h * yf + 2.dp.toPx())
        )
    }
    drawRect(
        color = bodyColor,
        topLeft = Offset(0f, baseY),
        size = Size(w, h * 0.25f)
    )
}

private fun DrawScope.drawToriiGate(
    centerX: Float,
    baseY: Float,
    scale: Float,
    color: Color
) {
    val pillarW = 10f * scale
    val pillarH = 92f * scale
    val span = 62f * scale
    val leftX = centerX - span * 0.5f
    val rightX = centerX + span * 0.5f

    // Two slightly angled pillars
    val lp = Path().apply {
        moveTo(leftX - pillarW * 0.5f, baseY - pillarH)
        lineTo(leftX + pillarW * 0.5f, baseY - pillarH)
        lineTo(leftX + pillarW * 0.72f, baseY)
        lineTo(leftX - pillarW * 0.72f, baseY)
        close()
    }
    val rp = Path().apply {
        moveTo(rightX - pillarW * 0.5f, baseY - pillarH)
        lineTo(rightX + pillarW * 0.5f, baseY - pillarH)
        lineTo(rightX + pillarW * 0.72f, baseY)
        lineTo(rightX - pillarW * 0.72f, baseY)
        close()
    }
    drawPath(lp, color)
    drawPath(rp, color)

    // Lower crossbeam (nuki)
    drawRect(
        color = color,
        topLeft = Offset(leftX - 24f * scale, baseY - pillarH * 0.74f),
        size = Size(span + 48f * scale, 8f * scale)
    )
    // Center tablet (gakuzuka)
    drawRect(
        color = color,
        topLeft = Offset(centerX - 6f * scale, baseY - pillarH * 0.96f),
        size = Size(12f * scale, 22f * scale)
    )
    // Curved upper lintel (kasagi)
    val kasagi = Path().apply {
        moveTo(leftX - 38f * scale, baseY - pillarH * 1.07f)
        quadraticTo(centerX, baseY - pillarH * 0.91f, rightX + 38f * scale, baseY - pillarH * 1.07f)
        lineTo(rightX + 34f * scale, baseY - pillarH * 0.94f)
        quadraticTo(centerX, baseY - pillarH * 0.80f, leftX - 34f * scale, baseY - pillarH * 0.94f)
        close()
    }
    drawPath(kasagi, color)
}

/**
 * Hand-crafted cel-shaded anime Canvas illustrations — Shinkai twilight skies,
 * crimson torii silhouettes, manga speedline cuts, halftone screentones, comets,
 * lanterns, and drifting sakura petals. Zero generic stock JPGs!
 */
@Composable
fun AtelierPosterCanvas(
    variant: PosterVariant,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (variant) {
            PosterVariant.AUTH_HORIZON -> {
                // Dramatic anime twilight sky: indigo -> plum -> crimson -> marigold horizon
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF120C24),
                            0.36f to Color(0xFF2B1842),
                            0.64f to Color(0xFF8B2349),
                            0.84f to Color(0xFFE05E54),
                            1.0f to Color(0xFFFFB266)
                        )
                    )
                )
                // Giant glowing cream full moon framed behind clouds
                val moonCenter = Offset(w * 0.72f, h * 0.30f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x55FFF1D6), Color.Transparent),
                        center = moonCenter,
                        radius = w * 0.42f
                    ),
                    radius = w * 0.42f,
                    center = moonCenter
                )
                drawCircle(color = Color(0xFFFFF4DC), radius = w * 0.16f, center = moonCenter)

                // Twinkling 4-point anime stars
                drawStarSparkle(Offset(w * 0.18f, h * 0.14f), 9f, FrostWhite)
                drawStarSparkle(Offset(w * 0.44f, h * 0.19f), 6f, Color(0xFFFFE5B4))
                drawStarSparkle(Offset(w * 0.28f, h * 0.28f), 5f, FrostWhite.copy(alpha = 0.85f))
                drawStarSparkle(Offset(w * 0.88f, h * 0.14f), 7f, FrostWhite.copy(alpha = 0.9f))
                drawStarSparkle(Offset(w * 0.56f, h * 0.10f), 4.5f, VeloCyan)

                // Shooting comet arc (Your Name tribute)
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, VeloCyan.copy(alpha = 0.8f), FrostWhite),
                        start = Offset(w * 0.04f, h * 0.09f),
                        end = Offset(w * 0.46f, h * 0.31f)
                    ),
                    start = Offset(w * 0.04f, h * 0.09f),
                    end = Offset(w * 0.46f, h * 0.31f),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawStarSparkle(Offset(w * 0.46f, h * 0.31f), 11f, FrostWhite)

                // Back golden-lit cumulus clouds
                drawShinkaiClouds(
                    baseY = h * 0.56f,
                    w = w,
                    h = h,
                    bodyColor = Color(0xFF3E1C3D),
                    rimColor = Color(0xFFFFB266),
                    direction = 1f
                )

                // Classic Japanese hillside silhouette + crimson-black Torii gate
                val hill = Path().apply {
                    moveTo(0f, h * 0.68f)
                    quadraticTo(w * 0.24f, h * 0.62f, w * 0.52f, h * 0.67f)
                    quadraticTo(w * 0.78f, h * 0.60f, w, h * 0.66f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(hill, color = Color(0xFF140D1F))
                drawToriiGate(
                    centerX = w * 0.74f,
                    baseY = h * 0.67f,
                    scale = (w / 420f).coerceIn(0.8f, 1.35f),
                    color = Color(0xFF0E0916)
                )
                // Crisp crimson lantern glow hanging under the torii
                drawCircle(
                    color = VeloRose.copy(alpha = 0.85f),
                    radius = 6f,
                    center = Offset(w * 0.74f, h * 0.52f)
                )

                // Iconic anime power-line silhouette sweeping across the sky
                drawLine(
                    color = Color(0xFF120B1C),
                    start = Offset(0f, h * 0.46f),
                    end = Offset(w * 0.48f, h * 0.63f),
                    strokeWidth = 2.2f
                )
                drawLine(
                    color = Color(0xFF120B1C),
                    start = Offset(0f, h * 0.50f),
                    end = Offset(w * 0.45f, h * 0.66f),
                    strokeWidth = 1.6f
                )

                // Subtle manga halftone fade on top left
                drawHalftoneCorner(0f, 0f, w * 0.34f, 11f, FrostWhite.copy(alpha = 0.10f))

                // Drifting cel-shaded sakura petals
                drawSakuraPetal(Offset(w * 0.22f, h * 0.44f), 9f, 28f, Color(0xFFFFB7CE))
                drawSakuraPetal(Offset(w * 0.58f, h * 0.40f), 7f, -40f, Color(0xFFFF96B8))
                drawSakuraPetal(Offset(w * 0.86f, h * 0.48f), 8.5f, 14f, Color(0xFFFFD1E0))
                drawSakuraPetal(Offset(w * 0.38f, h * 0.57f), 6f, -18f, Color(0xFFFFB7CE))

                // Seamless melt into app background
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.58f to VeloBg.copy(alpha = 0.48f),
                            0.84f to VeloBg.copy(alpha = 0.88f),
                            1.0f to VeloBg
                        )
                    )
                )
            }

            PosterVariant.CHAT_MOTIF -> {
                // Rich twilight anime sky banner with shooting comet and halftone corners
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF281642),
                            0.50f to Color(0xFF6B2249),
                            0.82f to Color(0xFFB54155),
                            1.0f to VeloBg
                        )
                    )
                )
                drawHalftoneCorner(w, 0f, w * 0.42f, 10f, FrostWhite.copy(alpha = 0.11f))

                // Sweeping twilight comet
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, VeloAmber.copy(alpha = 0.7f), FrostWhite),
                        start = Offset(w * 0.32f, h * 0.10f),
                        end = Offset(w * 0.88f, h * 0.36f)
                    ),
                    start = Offset(w * 0.32f, h * 0.10f),
                    end = Offset(w * 0.88f, h * 0.36f),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawStarSparkle(Offset(w * 0.88f, h * 0.36f), 11f, FrostWhite)
                drawStarSparkle(Offset(w * 0.16f, h * 0.22f), 6.5f, VeloAmber)
                drawStarSparkle(Offset(w * 0.62f, h * 0.14f), 5f, FrostWhite)

                // Soft glowing clouds peeking above headline
                drawShinkaiClouds(
                    baseY = h * 0.68f,
                    w = w,
                    h = h,
                    bodyColor = Color(0xFF221536),
                    rimColor = Color(0xFFFFB266).copy(alpha = 0.78f),
                    direction = -1f
                )
                drawSakuraPetal(Offset(w * 0.78f, h * 0.48f), 7f, 22f, Color(0xFFFFB7CE))
                drawSakuraPetal(Offset(w * 0.14f, h * 0.40f), 5.5f, -35f, Color(0xFFFF9BBF))

                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.55f to VeloBg.copy(alpha = 0.52f),
                            1.0f to VeloBg
                        )
                    )
                )
            }

            PosterVariant.STUDIO_VIDEO -> {
                // High-energy anime action manga panel: crimson sky + diagonal speedlines + film clapper
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF2A1128), Color(0xFF9C1D3E), Color(0xFFFF4D67)),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )
                // Dynamic radial manga speedlines emanating from right focal point
                val focus = Offset(w * 0.82f, h * 0.36f)
                for (i in 0..18) {
                    val ang = (i / 18f) * PI.toFloat() * 2f
                    val end = Offset(focus.x + cos(ang) * w * 1.1f, focus.y + sin(ang) * h * 1.4f)
                    drawLine(
                        color = if (i % 3 == 0) FrostWhite.copy(alpha = 0.24f) else Color(0xFF140814).copy(alpha = 0.35f),
                        start = Offset(focus.x + cos(ang) * 26f, focus.y + sin(ang) * 26f),
                        end = end,
                        strokeWidth = if (i % 4 == 0) 3.5f else 1.8f
                    )
                }
                // Bright anime lens burst + clapper silhouette
                drawStarSparkle(focus, 20f, FrostWhite)
                drawRoundRect(
                    color = Color(0xFF150C1B),
                    topLeft = Offset(w * 0.54f, h * 0.16f),
                    size = Size(w * 0.36f, h * 0.34f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawHalftoneCorner(0f, h, w * 0.45f, 9f, Color(0xFF140814).copy(alpha = 0.35f))
            }

            PosterVariant.CODE_GUIDE -> {
                // Midnight indigo classroom window & glowing crescent moon
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF121836), Color(0xFF282055), Color(0xFF45306F))
                    )
                )
                // Moonlit window pane
                drawRect(
                    color = Color(0xFF1F2B5A),
                    topLeft = Offset(w * 0.50f, h * 0.12f),
                    size = Size(w * 0.40f, h * 0.58f)
                )
                drawCircle(color = Color(0xFFFFF4DC), radius = h * 0.14f, center = Offset(w * 0.72f, h * 0.30f))
                drawCircle(color = Color(0xFF1F2B5A), radius = h * 0.12f, center = Offset(w * 0.77f, h * 0.27f))
                // Window mullions
                drawLine(Color(0xFF110D1C), Offset(w * 0.70f, h * 0.12f), Offset(w * 0.70f, h * 0.70f), 4f)
                drawLine(Color(0xFF110D1C), Offset(w * 0.50f, h * 0.42f), Offset(w * 0.90f, h * 0.42f), 4f)
                // Diagonal moonlight beam across desk
                val beam = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.50f, h * 0.70f)
                    lineTo(w * 0.14f, h * 0.92f)
                    lineTo(w * 0.24f, h * 0.36f)
                    close()
                }
                drawPath(beam, color = VeloEmerald.copy(alpha = 0.16f))
                drawStarSparkle(Offset(w * 0.58f, h * 0.24f), 6f, FrostWhite)
                drawStarSparkle(Offset(w * 0.82f, h * 0.54f), 4.5f, VeloEmerald)
            }

            PosterVariant.SCENE_DIRECTOR -> {
                // Shinkai sunset rooftop skyline with glowing marigold windows
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF1B1942),
                            0.45f to Color(0xFF7B2B5C),
                            0.78f to Color(0xFFFF7A5A),
                            1.0f to Color(0xFFFFC96B)
                        )
                    )
                )
                drawCircle(color = Color(0xFFFFE59D), radius = h * 0.18f, center = Offset(w * 0.74f, h * 0.50f))
                // City skyline silhouettes
                val buildings = listOf(
                    Triple(0.02f, 0.48f, 0.16f),
                    Triple(0.16f, 0.36f, 0.18f),
                    Triple(0.32f, 0.52f, 0.14f),
                    Triple(0.45f, 0.30f, 0.16f),
                    Triple(0.60f, 0.44f, 0.15f),
                    Triple(0.74f, 0.34f, 0.14f),
                    Triple(0.86f, 0.42f, 0.16f)
                )
                buildings.forEach { (x, y, bw) ->
                    drawRect(
                        color = Color(0xFF140E21),
                        topLeft = Offset(w * x, h * y),
                        size = Size(w * bw, h * (1f - y))
                    )
                }
                // Warm marigold tiny window dots
                for (i in 0..7) {
                    drawRect(
                        color = VeloAmber.copy(alpha = 0.82f),
                        topLeft = Offset(w * (0.20f + i * 0.08f), h * (0.48f + (i % 3) * 0.06f)),
                        size = Size(4f, 4f)
                    )
                }
                drawStarSparkle(Offset(w * 0.24f, h * 0.20f), 7f, FrostWhite)
            }

            PosterVariant.STUDIO_HEADER -> {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF1A1229), Color(0xFF331838), Color(0xFF5E1D3B))
                    )
                )
                drawHalftoneCorner(w, 0f, h * 1.4f, 9f, FrostWhite.copy(alpha = 0.10f))
                drawStarSparkle(Offset(w * 0.88f, h * 0.32f), 10f, VeloAmber)
                drawSakuraPetal(Offset(w * 0.72f, h * 0.46f), 6.5f, 25f, Color(0xFFFFB7CE))
                drawLine(VeloRose, Offset(0f, h - 2f), Offset(w, h - 2f), 2.5f)
            }

            PosterVariant.PRESET_ORBIT -> {
                // Eclipse Torii
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF1A0F29), Color(0xFF8C1F42), Color(0xFFFF7A5A)))
                )
                drawCircle(color = Color(0xFFFFF1CE), radius = h * 0.24f, center = Offset(w * 0.70f, h * 0.36f))
                drawToriiGate(w * 0.70f, h * 0.82f, 0.48f, Color(0xFF120B1C))
            }

            PosterVariant.PRESET_PRISM -> {
                // Starlight Shard
                drawRect(
                    brush = Brush.linearGradient(listOf(Color(0xFF111D3B), Color(0xFF2B2466), Color(0xFF6BA6F5)))
                )
                val shard = Path().apply {
                    moveTo(w * 0.72f, h * 0.10f)
                    lineTo(w * 0.88f, h * 0.44f)
                    lineTo(w * 0.70f, h * 0.74f)
                    lineTo(w * 0.54f, h * 0.40f)
                    close()
                }
                drawPath(shard, color = Color(0xCCFFF7ED))
                drawStarSparkle(Offset(w * 0.30f, h * 0.30f), 8f, FrostWhite)
                drawStarSparkle(Offset(w * 0.82f, h * 0.22f), 5f, VeloCyan)
            }

            PosterVariant.PRESET_ARC -> {
                // Comet Crossing
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF131333), Color(0xFF3E225B), Color(0xFFC24C6D)))
                )
                drawLine(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, VeloCyan, FrostWhite),
                        Offset(w * 0.10f, h * 0.16f),
                        Offset(w * 0.82f, h * 0.46f)
                    ),
                    start = Offset(w * 0.10f, h * 0.16f),
                    end = Offset(w * 0.82f, h * 0.46f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawStarSparkle(Offset(w * 0.82f, h * 0.46f), 11f, FrostWhite)
            }

            PosterVariant.PRESET_PULSE -> {
                // Festival Lanterns
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF1D1229), Color(0xFF471C3B), Color(0xFF7D2E3B)))
                )
                drawLine(Color(0xFF110A1A), Offset(0f, h * 0.22f), Offset(w, h * 0.34f), 2f)
                listOf(0.24f to 0.26f, 0.52f to 0.30f, 0.78f to 0.34f).forEachIndexed { idx, (xf, yf) ->
                    val lx = w * xf
                    val ly = h * (yf + 0.16f)
                    drawCircle(color = VeloAmber.copy(alpha = 0.28f), radius = h * 0.20f, center = Offset(lx, ly))
                    drawOval(
                        color = if (idx == 1) VeloRose else VeloAmber,
                        topLeft = Offset(lx - 10f, ly - 13f),
                        size = Size(20f, 26f)
                    )
                }
            }

            PosterVariant.PRESET_GRID -> {
                // Twilight Rooftop
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF1C173B), Color(0xFF563272), Color(0xFFD9879C)))
                )
                drawHalftoneCorner(w, 0f, w * 0.42f, 8f, FrostWhite.copy(alpha = 0.14f))
                drawRect(Color(0xFF140D21), Offset(0f, h * 0.62f), Size(w, h * 0.38f))
                drawRect(Color(0xFF140D21), Offset(w * 0.62f, h * 0.32f), Size(w * 0.22f, h * 0.32f))
                drawStarSparkle(Offset(w * 0.26f, h * 0.28f), 7f, FrostWhite)
            }

            PosterVariant.PRESET_WAVE -> {
                // Sunset Tide
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF281542), Color(0xFFBD3C5A), Color(0xFFFFB266)))
                )
                drawCircle(color = Color(0xFFFFF3CC), radius = h * 0.18f, center = Offset(w * 0.64f, h * 0.44f))
                drawRect(Color(0xFF201336), Offset(0f, h * 0.56f), Size(w, h * 0.44f))
                for (i in 0..3) {
                    drawLine(
                        color = VeloAmber.copy(alpha = 0.65f - i * 0.12f),
                        start = Offset(w * (0.48f - i * 0.06f), h * (0.62f + i * 0.08f)),
                        end = Offset(w * (0.80f + i * 0.06f), h * (0.62f + i * 0.08f)),
                        strokeWidth = 2.5f
                    )
                }
            }
        }
    }
}
