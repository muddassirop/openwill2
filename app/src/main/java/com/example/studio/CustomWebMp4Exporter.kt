package com.example.studio

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Base64
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.coroutines.resume

/**
 * Genuine custom code (HTML / Canvas2D / WebGL / Three.js) -> H.264 MP4 exporter.
 *
 * Uses a live hardware-accelerated Android WebView with a WebGL `preserveDrawingBuffer: true`
 * shim so real GPU frames can be extracted cleanly via `canvas.toDataURL('image/jpeg', 0.90)`
 * (avoiding the blank/black software-canvas bug that hits `webView.draw(canvas)` for WebGL).
 */
object CustomWebMp4Exporter {

    private const val MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC

    /**
     * Wraps a standalone `scene.js` or raw HTML document with a deterministic frame shim
     * that forces `preserveDrawingBuffer: true` on WebGL contexts and exposes
     * `window.__openwillCaptureFrame(tSeconds)` for MP4 encoding.
     */
    fun wrapCodeForPreviewAndCapture(
        fileName: String,
        sourceCode: String,
        width: Int,
        height: Int
    ): String {
        val shim = """
<script>
(function(){
  const origGetContext = HTMLCanvasElement.prototype.getContext;
  HTMLCanvasElement.prototype.getContext = function(type, attrs) {
    if (type && String(type).toLowerCase().includes('webgl')) {
      attrs = Object.assign({}, attrs || {}, { preserveDrawingBuffer: true, antialias: true });
    }
    return origGetContext.call(this, type, attrs);
  };
  window.__openwillCaptureFrame = function(t) {
    try {
      if (typeof window.__renderAt === 'function') {
        window.__renderAt(t);
      } else if (typeof window.renderFrame === 'function') {
        window.renderFrame(t);
      }
      const c = document.querySelector('canvas');
      if (!c) return '';
      return c.toDataURL('image/jpeg', 0.90);
    } catch (e) {
      return '';
    }
  };
})();
</script>
""".trimIndent()

        val trimmed = sourceCode.trim()
        val isHtml = fileName.endsWith(".html", ignoreCase = true) ||
            trimmed.startsWith("<!doctype", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true) ||
            trimmed.contains("<canvas", ignoreCase = true)

        if (isHtml) {
            return if (trimmed.contains("<head", ignoreCase = true)) {
                trimmed.replaceFirst(Regex("<head([^>]*)>", RegexOption.IGNORE_CASE), "<head$1>\n$shim\n")
            } else {
                "<!DOCTYPE html><html><head><meta charset=\"utf-8\"/><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"/>$shim</head><body style=\"margin:0;background:#070C17;overflow:hidden;\">$trimmed</body></html>"
            }
        }

        // Plain JS (e.g., Three.js ES module exporting createScene, or raw Canvas/WebGL script)
        val usesEsImport = trimmed.contains("import ") && trimmed.contains("three")
        return if (usesEsImport) {
            val moduleCode = trimmed
                .replace(Regex("import\\s+\\*\\s+as\\s+THREE\\s+from\\s+['\"]three['\"];?"), "")
                .replace("export function createScene", "function createScene")
                .replace("export default ", "const __defaultExport = ")
            """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <style>*{margin:0;padding:0;box-sizing:border-box}html,body{width:100%;height:100%;background:#070C17;overflow:hidden}canvas{width:100%;height:100%;display:block}</style>
  $shim
  <script src="https://unpkg.com/three@0.160.0/build/three.min.js"></script>
</head>
<body>
<script>
try {
$moduleCode
if (typeof createScene === 'function') {
  const res = createScene(window.innerWidth || $width, window.innerHeight || $height);
  if (res && typeof res.renderFrame === 'function') {
    window.__renderAt = (t) => res.renderFrame(t);
    let playing = true, elapsed = 0, last = performance.now();
    window.__setPlaying = (p) => { playing = p; };
    function loop(now) {
      const dt = Math.min(0.05, (now - last) / 1000); last = now;
      if (playing) elapsed += dt;
      res.renderFrame(elapsed);
      requestAnimationFrame(loop);
    }
    res.renderFrame(0);
    requestAnimationFrame(loop);
  }
}
} catch (err) {
  document.body.innerHTML = '<pre style="color:#ff7e9d;font:12px monospace;padding:14px;">' + String(err) + '</pre>';
}
</script>
</body>
</html>
""".trimIndent()
        } else {
            """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <style>*{margin:0;padding:0;box-sizing:border-box}html,body{width:100%;height:100%;background:#070C17;overflow:hidden}canvas{width:100%;height:100%;display:block}</style>
  $shim
  <script src="https://unpkg.com/three@0.160.0/build/three.min.js"></script>
</head>
<body>
<canvas id="stage" width="$width" height="$height"></canvas>
<script>
try {
$trimmed
} catch (err) {
  document.body.innerHTML = '<pre style="color:#ff7e9d;font:12px monospace;padding:14px;">' + String(err) + '</pre>';
}
</script>
</body>
</html>
""".trimIndent()
        }
    }

    /**
     * Captures live frames from the currently loaded WebView `<canvas>` and encodes them into
     * a real playable, shareable H.264 `.mp4` file via `MediaCodec` + `MediaMuxer`.
     */
    suspend fun exportWebViewToMp4(
        context: Context,
        webView: WebView,
        label: String,
        resolution: String,
        fps: Int,
        durationSeconds: Int,
        onProgress: (Float) -> Unit
    ): Result<ExportedVideoResult> = withContext(Dispatchers.Default) {
        runCatching {
            val (width, height) = when (resolution) {
                "1080x1920" -> 544 to 960
                "1080x1080" -> 640 to 640
                else -> 960 to 544
            }
            // Capture at smooth mobile rate (15–20fps yields crisp, fast WebGL readback without ANR)
            val safeFps = fps.coerceIn(15, 24)
            val safeDuration = durationSeconds.coerceIn(3, 10)
            val totalFrames = safeFps * safeDuration

            val safeLabel = label.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "custom" }
            val outDir = File(context.cacheDir, "openwill_videos").apply { mkdirs() }
            val outFile = File(outDir, "openwill_${safeLabel}_${System.currentTimeMillis()}.mp4")
            if (outFile.exists()) outFile.delete()

            val bitRate = (width * height * 4).coerceIn(1_800_000, 4_500_000)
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
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)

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
                            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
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

                var capturedAnyFrame = false
                for (frame in 0 until totalFrames) {
                    val t = frame.toFloat() / safeFps.toFloat()
                    val dataUrl = evalJsOnMain(
                        webView,
                        "window.__openwillCaptureFrame ? window.__openwillCaptureFrame($t) : ''"
                    )
                    val base64 = dataUrl.substringAfter("base64,", "")
                    val bmp = if (base64.isNotBlank()) {
                        runCatching {
                            val bytes = Base64.decode(base64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }.getOrNull()
                    } else null

                    if (bmp != null) capturedAnyFrame = true

                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        canvas.drawColor(Color.parseColor("#070C17"))
                        if (bmp != null) {
                            val srcRect = Rect(0, 0, bmp.width, bmp.height)
                            val dstRect = computeCenterCropRect(bmp.width, bmp.height, width, height)
                            canvas.drawBitmap(bmp, srcRect, dstRect, paint)
                            bmp.recycle()
                        }
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }

                    drain(endOfStream = false)
                    if (frame % 2 == 0 || frame == totalFrames - 1) {
                        onProgress((frame + 1).toFloat() / totalFrames.toFloat())
                    }
                    // Yield slightly so WebGL advances smoothly between frames
                    delay(12L)
                }

                drain(endOfStream = true)

                if (!capturedAnyFrame) {
                    outFile.delete()
                    error("No <canvas> frame could be captured from the selected code. Make sure it renders a Canvas or Three.js WebGL scene.")
                }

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

    private suspend fun evalJsOnMain(webView: WebView, script: String): String =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                webView.evaluateJavascript(script) { raw ->
                    val decoded = runCatching {
                        if (raw.isNullOrBlank() || raw == "null") ""
                        else JSONObject("{\"v\":$raw}").optString("v", "")
                    }.getOrDefault("")
                    if (cont.isActive) cont.resume(decoded)
                }
            }
        }

    private fun computeCenterCropRect(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Rect {
        val srcAspect = srcW.toFloat() / srcH.coerceAtLeast(1)
        val dstAspect = dstW.toFloat() / dstH.coerceAtLeast(1)
        return if (srcAspect > dstAspect) {
            val scaledW = (dstH * srcAspect).toInt()
            val offsetX = (dstW - scaledW) / 2
            Rect(offsetX, 0, offsetX + scaledW, dstH)
        } else {
            val scaledH = (dstW / srcAspect).toInt()
            val offsetY = (dstH - scaledH) / 2
            Rect(0, offsetY, dstW, offsetY + scaledH)
        }
    }
}
