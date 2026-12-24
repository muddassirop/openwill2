package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.AttachmentKind
import com.example.data.DraftAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

object MediaHelper {

    suspend fun buildAttachment(context: Context, uri: Uri): DraftAttachment? =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri).orEmpty()
                val name = queryDisplayName(context, uri) ?: "attachment"
                val kind = when {
                    mime.startsWith("image/") -> AttachmentKind.IMAGE
                    mime.startsWith("video/") -> AttachmentKind.VIDEO
                    else -> AttachmentKind.FILE
                }

                val thumbnail: Bitmap? = when (kind) {
                    AttachmentKind.IMAGE -> decodeScaledBitmap(context, uri, 1024)
                    AttachmentKind.VIDEO -> extractVideoFrame(context, uri)
                    AttachmentKind.FILE -> null
                }

                val textSnippet: String? = if (kind == AttachmentKind.FILE && isLikelyTextFile(mime, name)) {
                    resolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes().take(12_000).toByteArray()
                        String(bytes, Charsets.UTF_8)
                    }
                } else null

                DraftAttachment(
                    id = UUID.randomUUID().toString().take(12),
                    uri = uri,
                    name = name,
                    mimeType = mime,
                    kind = kind,
                    thumbnail = thumbnail,
                    textSnippet = textSnippet
                )
            } catch (_: Exception) {
                null
            }
        }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            // Re-compress mildly so inline Gemini payload stays crisp & fast
            val out = ByteArrayOutputStream()
            decoded.compress(Bitmap.CompressFormat.JPEG, 82, out)
            val compressed = out.toByteArray()
            BitmapFactory.decodeByteArray(compressed, 0, compressed.size) ?: decoded
        } catch (_: Exception) {
            null
        }
    }

    private fun extractVideoFrame(context: Context, uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            frame?.let {
                val maxSide = maxOf(it.width, it.height)
                if (maxSide > 768) {
                    val scale = 768f / maxSide
                    Bitmap.createScaledBitmap(it, (it.width * scale).toInt(), (it.height * scale).toInt(), true)
                } else it
            }
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun isLikelyTextFile(mime: String, name: String): Boolean {
        if (mime.startsWith("text/")) return true
        if (mime.contains("json") || mime.contains("xml") || mime.contains("javascript")) return true
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf(
            "txt", "md", "json", "js", "ts", "jsx", "tsx", "kt", "kts", "java",
            "py", "ps1", "sh", "html", "css", "xml", "yaml", "yml", "csv", "sql", "toml"
        )
    }
}
