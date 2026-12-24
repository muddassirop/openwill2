package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.VeloCyan
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloTextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class CutShard(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
    val isPetal: Boolean
)

/**
 * Cinema-style anime opening sequence:
 * 1. A crystalline snowflake forms and rotates in the midnight void.
 * 2. A blazing diagonal katana slash slices cleanly across the screen.
 * 3. The snowflake splits into two glowing halves with frost shards & sakura petals.
 * 4. "OPENWILL" reveals between the drifting halves, then fades smoothly into the app.
 */
@Composable
fun KatanaStartupSplash(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val latestOnFinished by rememberUpdatedState(onFinished)
    var didFinish by remember { mutableStateOf(false) }
    val finishOnce: () -> Unit = {
        if (!didFinish) {
            didFinish = true
            latestOnFinished()
        }
    }

    val shards = remember {
        val colors = listOf(FrostWhite, FrostWhite, VeloCyan, VeloRose)
        List(36) { i ->
            val spread = ((i / 36f) * PI * 2.0).toFloat()
            CutShard(
                angle = spread + (if (i % 2 == 0) 0.14f else -0.14f),
                speed = 0.22f + (i % 7) * 0.085f,
                size = 2.0f + (i % 5) * 1.4f,
                color = colors[i % colors.size],
                isPetal = i % 4 == 0
            )
        }
    }

    // Independent wall-clock safeguard: never stay on splash even if frame callbacks pause
    LaunchedEffect(Unit) {
        delay(1_500L)
        finishOnce()
    }

    LaunchedEffect(Unit) {
        try {
            withTimeoutOrNull(1_450L) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1_350, easing = LinearEasing)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Fall through to finishOnce
        } finally {
            finishOnce()
        }
    }

    val p = progress.value

    // Dramatic micro-shake right at katana impact (0.28..0.44)
    val shakeStrength = if (p in 0.27f..0.43f) {
        val local = (p - 0.27f) / 0.16f
        sin(local * PI * 5.0).toFloat() * (1f - local) * 18f
    } else 0f

    // Overall splash exit fade (0.80..1.0)
    val containerAlpha = if (p < 0.80f) 1f else (1f - (p - 0.80f) / 0.20f).coerceIn(0f, 1f)

    // Title reveal between cut halves (0.42..0.82)
    val titleAlpha = when {
        p < 0.42f -> 0f
        p < 0.58f -> ((p - 0.42f) / 0.16f).coerceIn(0f, 1f)
        p < 0.86f -> 1f
        else -> (1f - (p - 0.86f) / 0.14f).coerceIn(0f, 1f)
    }
    val titleScale = when {
        p < 0.42f -> 0.82f
        p < 0.60f -> 0.82f + 0.18f * easeOutCubic((p - 0.42f) / 0.18f)
        else -> 1f + (p - 0.60f) * 0.06f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = containerAlpha
                translationX = shakeStrength
                translationY = -shakeStrength * 0.5f
            }
            .background(Color(0xFF05070C))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = finishOnce
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.48f
            val flakeRadius = min(w, h) * 0.20f

            // Quiet moonlight bloom
            val glowAlpha = when {
                p < 0.26f -> 0.09f + (p / 0.26f) * 0.10f
                p < 0.40f -> 0.24f
                else -> 0.11f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        FrostWhite.copy(alpha = glowAlpha * 0.48f),
                        VeloCyan.copy(alpha = glowAlpha * 0.22f),
                        VeloRose.copy(alpha = glowAlpha * 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = min(w, h) * 0.65f
                ),
                center = Offset(cx, cy),
                radius = min(w, h) * 0.65f
            )

            // Diagonal katana cut line (top-right -> bottom-left at -32°)
            val slashStart = Offset(w * 1.12f, h * 0.16f)
            val slashEnd = Offset(-w * 0.12f, h * 0.80f)

            // Phase 1: Intact rotating crystalline snowflake (0..0.30)
            if (p < 0.31f) {
                val formT = easeOutCubic((p / 0.22f).coerceIn(0f, 1f))
                val spin = p * 85f
                rotate(degrees = spin, pivot = Offset(cx, cy)) {
                    drawCrystalSnowflake(
                        center = Offset(cx, cy),
                        radius = flakeRadius * (0.55f + 0.45f * formT),
                        alpha = formT
                    )
                }
            } else {
                // Phase 3: Snowflake sliced cleanly into TWO drifting halves!
                val splitT = easeOutCubic(((p - 0.31f) / 0.52f).coerceIn(0f, 1f))
                val driftDist = min(w, h) * 0.18f * splitT
                val halfAlpha = (1f - splitT * 0.85f).coerceIn(0f, 1f)
                // Normal perpendicular to cut line
                val nx = -0.52f
                val ny = -0.85f

                // Upper-left half
                val topHalfClip = Path().apply {
                    moveTo(slashStart.x, slashStart.y)
                    lineTo(slashEnd.x, slashEnd.y)
                    lineTo(-w * 0.25f, -h * 0.25f)
                    lineTo(w * 1.25f, -h * 0.25f)
                    close()
                }
                translate(left = nx * driftDist, top = ny * driftDist) {
                    clipPath(topHalfClip) {
                        rotate(degrees = 26f - splitT * 14f, pivot = Offset(cx, cy)) {
                            drawCrystalSnowflake(Offset(cx, cy), flakeRadius, halfAlpha)
                        }
                    }
                }

                // Lower-right half
                val botHalfClip = Path().apply {
                    moveTo(slashStart.x, slashStart.y)
                    lineTo(slashEnd.x, slashEnd.y)
                    lineTo(-w * 0.25f, h * 1.25f)
                    lineTo(w * 1.25f, h * 1.25f)
                    close()
                }
                translate(left = -nx * driftDist, top = -ny * driftDist) {
                    clipPath(botHalfClip) {
                        rotate(degrees = 26f + splitT * 16f, pivot = Offset(cx, cy)) {
                            drawCrystalSnowflake(Offset(cx, cy), flakeRadius, halfAlpha)
                        }
                    }
                }

                // Exploding frost shards & sakura petals along cut
                val burstMax = min(w, h) * 0.72f
                for (s in shards) {
                    val dist = burstMax * s.speed * splitT * 1.4f
                    val sx = cx + cos(s.angle) * dist
                    val sy = cy + sin(s.angle) * dist
                    val sAlpha = (1f - splitT * 0.9f).coerceIn(0f, 1f)
                    if (s.isPetal) {
                        val r = s.size * density * (1f + splitT * 0.4f)
                        rotate(degrees = s.angle * 57f + splitT * 180f, pivot = Offset(sx, sy)) {
                            drawOval(
                                color = s.color.copy(alpha = sAlpha * 0.9f),
                                topLeft = Offset(sx - r, sy - r * 0.55f),
                                size = Size(r * 2f, r * 1.1f)
                            )
                        }
                    } else {
                        drawCircle(
                            color = s.color.copy(alpha = sAlpha),
                            radius = s.size * density * 0.55f,
                            center = Offset(sx, sy)
                        )
                    }
                }
            }

            // Phase 2: Blazing Katana Slash Trail (0.24..0.56)
            if (p in 0.24f..0.56f) {
                val headT = easeOutCubic(((p - 0.24f) / 0.14f).coerceIn(0f, 1f))
                val tailT = easeOutCubic(((p - 0.34f) / 0.22f).coerceIn(0f, 1f))
                val startPt = lerpOffset(slashStart, slashEnd, tailT)
                val endPt = lerpOffset(slashStart, slashEnd, headT)
                val slashAlpha = (1f - tailT).coerceIn(0f, 1f)

                // Subtle sakura-steel blade shimmer
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, VeloRose.copy(alpha = slashAlpha * 0.42f), VeloCyan.copy(alpha = slashAlpha * 0.48f)),
                        start = startPt,
                        end = endPt
                    ),
                    start = startPt,
                    end = endPt,
                    strokeWidth = 12f * density * slashAlpha + 1.5f,
                    cap = StrokeCap.Round
                )
                // Inner ice edge
                drawLine(
                    color = VeloCyan.copy(alpha = slashAlpha * 0.78f),
                    start = startPt,
                    end = endPt,
                    strokeWidth = 4.6f * density * slashAlpha + 1f,
                    cap = StrokeCap.Round
                )
                // Razor-sharp porcelain white katana core
                drawLine(
                    color = FrostWhite.copy(alpha = slashAlpha),
                    start = startPt,
                    end = endPt,
                    strokeWidth = 2.2f * density,
                    cap = StrokeCap.Round
                )
            }

            // Crisp cinema impact flash right as blade crosses center (0.29..0.38)
            if (p in 0.29f..0.38f) {
                val flashT = 1f - ((p - 0.29f) / 0.09f)
                drawRect(color = FrostWhite.copy(alpha = flashT * 0.28f))
            }

            // Hairline shockwave ring from slash point (0.31..0.72)
            if (p in 0.31f..0.72f) {
                val ringT = easeOutCubic((p - 0.31f) / 0.41f)
                drawCircle(
                    color = FrostWhite.copy(alpha = (1f - ringT) * 0.36f),
                    radius = min(w, h) * (0.08f + ringT * 0.62f),
                    center = Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = (2.2f * (1f - ringT) + 0.8f) * density)
                )
            }
        }

        // Crisp anime-styled wordmark emerging from the frost
        if (titleAlpha > 0f) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        alpha = titleAlpha
                        scaleX = titleScale
                        scaleY = titleScale
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "OPENWILL",
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    letterSpacing = 9.sp,
                    color = FrostWhite
                )
                Text(
                    text = "STUDIO • ANIME • MP4",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 4.5.sp),
                    color = VeloTextSecondary
                )
            }
        }

        Text(
            text = "Tap to skip",
            style = MaterialTheme.typography.labelSmall,
            color = FrostWhite.copy(alpha = 0.38f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
        )
        Spacer(Modifier.height(1.dp))
    }
}

private fun DrawScope.drawCrystalSnowflake(
    center: Offset,
    radius: Float,
    alpha: Float
) {
    val mainStroke = 3.6f * density
    val branchStroke = 2.2f * density

    // 6 crystalline symmetric blades
    for (i in 0 until 6) {
        rotate(degrees = i * 60f, pivot = center) {
            val tip = Offset(center.x, center.y - radius)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(VeloCyan.copy(alpha = alpha), FrostWhite.copy(alpha = alpha)),
                    start = center,
                    end = tip
                ),
                start = center,
                end = tip,
                strokeWidth = mainStroke,
                cap = StrokeCap.Round
            )
            // Outer chevron barbs
            val b1Y = center.y - radius * 0.62f
            drawLine(
                color = FrostWhite.copy(alpha = alpha * 0.92f),
                start = Offset(center.x, b1Y),
                end = Offset(center.x - radius * 0.22f, b1Y - radius * 0.18f),
                strokeWidth = branchStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = FrostWhite.copy(alpha = alpha * 0.92f),
                start = Offset(center.x, b1Y),
                end = Offset(center.x + radius * 0.22f, b1Y - radius * 0.18f),
                strokeWidth = branchStroke,
                cap = StrokeCap.Round
            )
            // Inner delicate diamond barbs
            val b2Y = center.y - radius * 0.34f
            drawLine(
                color = VeloCyan.copy(alpha = alpha * 0.70f),
                start = Offset(center.x, b2Y),
                end = Offset(center.x - radius * 0.16f, b2Y - radius * 0.12f),
                strokeWidth = branchStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = VeloCyan.copy(alpha = alpha * 0.70f),
                start = Offset(center.x, b2Y),
                end = Offset(center.x + radius * 0.16f, b2Y - radius * 0.12f),
                strokeWidth = branchStroke,
                cap = StrokeCap.Round
            )
        }
    }
    // Delicate sakura ember core
    drawCircle(
        color = VeloRose.copy(alpha = alpha * 0.65f),
        radius = radius * 0.13f,
        center = center
    )
    drawCircle(
        color = FrostWhite.copy(alpha = alpha),
        radius = radius * 0.06f,
        center = center
    )
}

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
    Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun easeOutCubic(x: Float): Float {
    val inv = 1f - x.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}
