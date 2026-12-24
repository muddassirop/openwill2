package com.example.studio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class ExportedVideoResult(
    val file: File,
    val width: Int,
    val height: Int,
    val fps: Int,
    val durationSeconds: Int,
    val sizeBytes: Long
)

/**
 * Genuine on-device H.264 (.mp4) video renderer powered by Android MediaCodec + MediaMuxer.
 * Zero external binaries or storage permissions required.
 */
object VideoMp4Exporter {

    private const val MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC

    suspend fun exportPresetToMp4(
        context: Context,
        preset: ThreePreset,
        titleText: String,
        resolution: String,
        fps: Int,
        durationSeconds: Int,
        onProgress: (Float) -> Unit
    ): Result<ExportedVideoResult> = withContext(Dispatchers.Default) {
        runCatching {
            // Keep dimensions aligned to multiples of 16 for universal H.264 encoder compatibility
            val (width, height) = when (resolution) {
                "1080x1920" -> 720 to 1280
                "1080x1080" -> 720 to 720
                else -> 1280 to 720
            }
            val safeFps = fps.coerceIn(24, 30) // smooth & fast on all mobile encoders
            val safeDuration = durationSeconds.coerceIn(3, 12)
            val totalFrames = safeFps * safeDuration

            val outDir = File(context.cacheDir, "openwill_videos").apply { mkdirs() }
            val outFile = File(outDir, "openwill_${preset.id}_${System.currentTimeMillis()}.mp4")
            if (outFile.exists()) outFile.delete()

            val bitRate = (width * height * 4).coerceIn(2_000_000, 6_000_000)
            val format = MediaFormat.createVideoFormat(MIME_TYPE, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val encoder = MediaCodec.createEncoderByType(MIME_TYPE)
            var muxer: MediaMuxer? = null
            var trackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()

            try {
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val inputSurface = encoder.createInputSurface()
                encoder.start()

                muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

                fun drain(endOfStream: Boolean) {
                    if (endOfStream) encoder.signalEndOfInputStream()
                    while (true) {
                        val outIdx = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                        when {
                            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                                if (!endOfStream) break
                            }
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                if (!muxerStarted) {
                                    trackIndex = muxer!!.addTrack(encoder.outputFormat)
                                    muxer!!.start()
                                    muxerStarted = true
                                }
                            }
                            outIdx >= 0 -> {
                                val data = encoder.getOutputBuffer(outIdx)
                                if (data != null && bufferInfo.size > 0 && muxerStarted && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    data.position(bufferInfo.offset)
                                    data.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer!!.writeSampleData(trackIndex, data, bufferInfo)
                                }
                                encoder.releaseOutputBuffer(outIdx, false)
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                            }
                        }
                    }
                }

                val painter = AnimeSceneCanvasRenderer(preset, width, height, titleText.trim())

                for (frame in 0 until totalFrames) {
                    val t = frame.toFloat() / safeFps.toFloat()
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        painter.draw(canvas, t, safeDuration.toFloat())
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drain(endOfStream = false)
                    if (frame % 4 == 0 || frame == totalFrames - 1) {
                        onProgress((frame + 1).toFloat() / totalFrames.toFloat())
                    }
                }

                drain(endOfStream = true)

                ExportedVideoResult(
                    file = outFile,
                    width = width,
                    height = height,
                    fps = safeFps,
                    durationSeconds = safeDuration,
                    sizeBytes = outFile.length()
                )
            } finally {
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
                if (muxerStarted) runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
            }
        }
    }
}

private class AnimeSceneCanvasRenderer(
    private val preset: ThreePreset,
    private val w: Int,
    private val h: Int,
    private val titleText: String
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F0F6FF")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val accentColor = runCatching { Color.parseColor(preset.accentHex) }.getOrDefault(Color.parseColor("#38E8B5"))
    private val bgShader = LinearGradient(
        0f, 0f, 0f, h.toFloat(),
        intArrayOf(Color.parseColor("#060B18"), Color.parseColor("#111E36"), Color.parseColor("#070B15")),
        null,
        Shader.TileMode.CLAMP
    )
    private val glowShader = RadialGradient(
        w * 0.5f, h * 0.48f, min(w, h) * 0.55f,
        intArrayOf(Color.argb(95, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)), Color.TRANSPARENT),
        null,
        Shader.TileMode.CLAMP
    )

    private val stars = Array(110) { i ->
        Triple(
            ((i * 73) % 1000) / 1000f,
            ((i * 397) % 1000) / 1000f,
            1.2f + (i % 5) * 0.7f
        )
    }
    private val petals = Array(32) { i ->
        floatArrayOf(
            ((i * 157) % 1000) / 1000f,
            ((i * 293) % 1000) / 1000f,
            0.09f + (i % 7) * 0.025f,
            4f + (i % 6) * 2.1f,
            (i % 2 * 2 - 1).toFloat()
        )
    }

    private fun project(x: Double, y: Double, z: Double): FloatArray {
        val fov = min(w, h) * 0.85
        val s = fov / (fov + z + 5.2)
        val scale = min(w, h) * 0.22
        return floatArrayOf(
            (w * 0.5 + x * s * scale).toFloat(),
            (h * 0.5 + y * s * scale).toFloat(),
            s.toFloat()
        )
    }

    private fun rotXY(x: Double, y: Double, z: Double, ax: Double, ay: Double): DoubleArray {
        val cy = cos(ay); val sy = sin(ay)
        val x1 = x * cy - z * sy
        val z1 = x * sy + z * cy
        val cx = cos(ax); val sx = sin(ax)
        return doubleArrayOf(x1, y * cx - z1 * sx, y * sx + z1 * cx)
    }

    fun draw(canvas: Canvas, t: Float, duration: Float) {
        // Sky gradient
        paint.style = Paint.Style.FILL
        paint.shader = bgShader
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        // Aurora glow halo
        paint.shader = glowShader
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null

        // Twinkling anime stars
        for (i in stars.indices) {
            val (sx, sy, sr) = stars[i]
            val twinkle = (0.35 + 0.65 * sin(t * 2.2 + i * 1.1)).toFloat().coerceIn(0.15f, 1f)
            paint.color = Color.argb((twinkle * 210).toInt(), 210, 238, 255)
            canvas.drawCircle(sx * w, sy * h, sr, paint)
        }

        // Preset Hero Animation
        when (preset) {
            ThreePreset.SAKURA_NIGHTFALL -> drawSakuraNightfall(canvas, t)
            ThreePreset.MECHA_AURORA -> drawMechaAurora(canvas, t)
            ThreePreset.NEON_ORBIT -> drawNeonOrbit(canvas, t)
            ThreePreset.CYBER_VORTEX -> drawCyberVortex(canvas, t)
            ThreePreset.CRYSTAL_GRID -> drawCrystalGrid(canvas, t)
            ThreePreset.WAVE_TERRAIN -> drawWaveTerrain(canvas, t)
        }

        // Floating sakura petals & snow overlay
        for (i in petals.indices) {
            val p = petals[i]
            val px = ((p[0] + sin(t * 0.9 + i) * 0.04 + 1.0) % 1.0).toFloat() * w
            val py = ((p[1] + t * p[2]) % 1.0f) * h
            val r = p[3] * (min(w, h) / 720f)
            val isSakura = preset == ThreePreset.SAKURA_NIGHTFALL || i % 3 == 0
            canvas.save()
            canvas.rotate((t * 60f * p[4] + i * 29f) % 360f, px, py)
            paint.color = if (isSakura) Color.argb(175, 255, 160, 195) else Color.argb(165, 240, 248, 255)
            if (isSakura) {
                canvas.drawOval(RectF(px - r * 1.1f, py - r * 0.6f, px + r * 1.1f, py + r * 0.6f), paint)
            } else {
                canvas.drawCircle(px, py, r * 0.55f, paint)
            }
            canvas.restore()
        }

        // Optional anime title caption with smooth fade-in
        if (titleText.isNotEmpty()) {
            val fade = min(1f, t / 0.8f).coerceIn(0f, 1f)
            textPaint.textSize = min(w, h) * 0.075f
            textPaint.color = Color.argb((fade * 245).toInt(), 240, 246, 255)
            textPaint.setShadowLayer(18f, 0f, 4f, Color.argb((fade * 200).toInt(), 7, 12, 23))
            canvas.drawText(titleText, w * 0.5f, h * 0.86f, textPaint)
            textPaint.clearShadowLayer()
        }

        // Slim subtle progress line at bottom edge
        paint.color = Color.argb(160, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        val prog = (t / duration).coerceIn(0f, 1f)
        canvas.drawRect(0f, h - 6f, w * prog, h.toFloat(), paint)
    }

    private fun drawSakuraNightfall(canvas: Canvas, t: Float) {
        // Luminous anime crescent moon + aurora ribbons
        val cx = w * 0.5f
        val cy = h * 0.42f
        val moonR = min(w, h) * 0.16f
        paint.color = Color.argb(220, 255, 224, 236)
        canvas.drawCircle(cx, cy, moonR, paint)
        paint.color = Color.parseColor("#0D172B")
        canvas.drawCircle(cx + moonR * 0.32f, cy - moonR * 0.18f, moonR * 0.88f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = min(w, h) * 0.01f
        for (band in 0..2) {
            val path = Path()
            paint.color = when (band) {
                0 -> Color.argb(150, 56, 232, 181)
                1 -> Color.argb(135, 255, 126, 157)
                else -> Color.argb(120, 117, 180, 255)
            }
            for (i in 0..60) {
                val frac = i / 60f
                val x = frac * w
                val y = h * (0.28f + band * 0.07f) + sin(frac * PI * 3.0 + t * 1.4 + band * 1.5).toFloat() * h * 0.06f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawMechaAurora(canvas: Canvas, t: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = min(w, h) * 0.008f
        val cx = w * 0.5f
        val cy = h * 0.48f
        for (ring in 0..3) {
            val r = min(w, h) * (0.14f + ring * 0.075f)
            paint.color = if (ring % 2 == 0) Color.argb(200, 103, 232, 249) else Color.argb(180, 183, 162, 255)
            val start = (t * (45f + ring * 25f) * if (ring % 2 == 0) 1 else -1) % 360f
            canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), start, 210f, false, paint)
        }
        // Central glowing diamond core
        val d = min(w, h) * (0.09f + 0.015f * sin(t * 3.2).toFloat())
        val path = Path().apply {
            moveTo(cx, cy - d)
            lineTo(cx + d * 0.8f, cy)
            lineTo(cx, cy + d)
            lineTo(cx - d * 0.8f, cy)
            close()
        }
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(200, 56, 232, 181)
        canvas.drawPath(path, paint)
    }

    private fun drawNeonOrbit(canvas: Canvas, t: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = min(w, h) * 0.009f
        var prev: FloatArray? = null
        val segs = 180
        for (i in 0..segs) {
            val u = (i.toDouble() / segs) * PI * 2.0
            val r = (2.0 + cos(3.0 * u)) * 0.58
            val pt3 = rotXY(r * cos(2.0 * u), r * sin(2.0 * u), -sin(3.0 * u) * 0.8, t * 0.55, t * 0.85)
            val pt = project(pt3[0], pt3[1], pt3[2])
            if (prev != null) {
                paint.color = Color.HSVToColor(225, floatArrayOf((155f + (i.toFloat() / segs) * 90f) % 360f, 0.78f, 0.98f))
                canvas.drawLine(prev[0], prev[1], pt[0], pt[1], paint)
            }
            prev = pt
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawCyberVortex(canvas: Canvas, t: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = min(w, h) * 0.007f
        for (ring in 0..13) {
            val depth = (((ring * 0.65 - t * 2.1) % 9.1) + 9.1) % 9.1 - 4.0
            val radius = 0.85 + ring * 0.14
            paint.color = if (ring % 2 == 0) Color.argb(195, 117, 180, 255) else Color.argb(180, 56, 232, 181)
            val path = Path()
            for (i in 0..40) {
                val a = (i / 40.0) * PI * 2.0 + t * 0.4 + ring * 0.15
                val pt = project(cos(a) * radius, sin(a) * radius, depth)
                if (i == 0) path.moveTo(pt[0], pt[1]) else path.lineTo(pt[0], pt[1])
            }
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawCrystalGrid(canvas: Canvas, t: Float) {
        val verts = arrayOf(
            doubleArrayOf(-1.0, -1.0, -1.0), doubleArrayOf(1.0, -1.0, -1.0),
            doubleArrayOf(1.0, 1.0, -1.0), doubleArrayOf(-1.0, 1.0, -1.0),
            doubleArrayOf(-1.0, -1.0, 1.0), doubleArrayOf(1.0, -1.0, 1.0),
            doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(-1.0, 1.0, 1.0)
        )
        val edges = arrayOf(
            0 to 1, 1 to 2, 2 to 3, 3 to 0, 4 to 5, 5 to 6, 6 to 7, 7 to 4,
            0 to 4, 1 to 5, 2 to 6, 3 to 7
        )
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = min(w, h) * 0.008f
        for (k in -1..1) {
            val size = if (k == 0) 1.0 else 0.58
            val ox = k * 1.85
            val oy = sin(t * 1.7 + k * 1.3) * 0.35
            val pts = verts.map { v ->
                val r = rotXY(v[0] * size, v[1] * size, v[2] * size, t * (0.5 + k * 0.2), t * 0.75)
                project(r[0] + ox, r[1] + oy, r[2])
            }
            paint.color = when (k) {
                0 -> Color.parseColor("#B7A2FF")
                -1 -> Color.parseColor("#38E8B5")
                else -> Color.parseColor("#75B4FF")
            }
            for ((a, b) in edges) canvas.drawLine(pts[a][0], pts[a][1], pts[b][0], pts[b][1], paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawWaveTerrain(canvas: Canvas, t: Float) {
        val cols = 16
        val rows = 11
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = min(w, h) * 0.006f
        for (r in 0 until rows) {
            paint.color = Color.HSVToColor(195, floatArrayOf(28f + r * 6f, 0.78f, 0.98f))
            val path = Path()
            for (c in 0 until cols) {
                val gx = (c - cols / 2.0) * 0.42
                val gz = (r - rows / 2.0) * 0.42
                val gy = sin(gx * 1.4 + t * 2.2) * cos(gz * 1.4 - t * 1.5) * 0.6 + 0.45
                val rot = rotXY(gx, gy, gz, 0.38, sin(t * 0.3) * 0.25)
                val pt = project(rot[0], rot[1], rot[2])
                if (c == 0) path.moveTo(pt[0], pt[1]) else path.lineTo(pt[0], pt[1])
            }
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
    }
}
