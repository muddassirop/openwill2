package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.security.SkillSecurityAuditor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class RemoteAppVersion(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val apkUrl: String,
    val releaseNotes: String
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersionCode: Int, val currentVersionName: String) : AppUpdateState
    data class Available(val info: RemoteAppVersion) : AppUpdateState
    data class Downloading(
        val info: RemoteAppVersion,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class NeedsInstallPermission(val info: RemoteAppVersion, val apkFile: File) : AppUpdateState
    data class ReadyToInstall(val info: RemoteAppVersion, val apkFile: File) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

/**
 * Fetches a GitHub-hosted `version.json` containing:
 * {
 *   "latestVersionCode": 2,
 *   "latestVersionName": "1.1", // optional
 *   "apkUrl": "https://github.com/<user>/<repo>/releases/download/v1.1/Openwill.apk",
 *   "releaseNotes": "Bug fixes and faster MP4 export."
 * }
 * Downloads the APK into cacheDir/openwill_updates/ and launches Android's package installer
 * via FileProvider after verifying unknown-sources install permission on Android 8+.
 */
object AppUpdateManager {

    private const val UPDATES_DIR = "openwill_updates"
    private const val MAX_JSON_BYTES = 64 * 1024L
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L

    // Optionally replace with your own raw GitHub version.json URL so fresh installs auto-check immediately.
    const val DEFAULT_VERSION_JSON_URL = "https://raw.githubusercontent.com/muddassirop/openwill2/main/version.json"

    private val updateCheckClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Converts standard GitHub blob links into raw download links so users can paste either form.
     */
    fun normalizeGithubUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val blobRegex = Regex("^https?://(?:www\\.)?github\\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.+)$", RegexOption.IGNORE_CASE)
        val match = blobRegex.find(trimmed) ?: return trimmed
        val (owner, repo, branch, path) = match.destructured
        return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
    }

    private fun validateHttpsPublicUrl(rawUrl: String): Result<String> {
        val normalized = normalizeGithubUrl(rawUrl)
        val validated = SkillSecurityAuditor.validateSafeExternalUrl(normalized).getOrElse {
            return Result.failure(it)
        }
        val uri = runCatching { Uri.parse(validated) }.getOrNull()
        if (uri == null || !uri.scheme.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Update links must use HTTPS."))
        }
        return Result.success(validated)
    }

    suspend fun checkForUpdate(
        versionJsonUrl: String,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): Result<RemoteAppVersion?> = withContext(Dispatchers.IO) {
        try {
            val safeUrl = validateHttpsPublicUrl(versionJsonUrl).getOrElse {
                return@withContext Result.failure(it)
            }
            val request = Request.Builder()
                .url(safeUrl)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "Openwill-Updater/${BuildConfig.VERSION_NAME}")
                .build()

            val result = withTimeoutOrNull(5_000L) {
                updateCheckClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withTimeoutOrNull Result.failure<RemoteAppVersion?>(
                            IllegalStateException("Could not reach version.json (HTTP ${response.code}).")
                        )
                    }
                    val bodyBytes = response.body?.bytes() ?: ByteArray(0)
                    if (bodyBytes.isEmpty() || bodyBytes.size > MAX_JSON_BYTES) {
                        return@withTimeoutOrNull Result.failure<RemoteAppVersion?>(
                            IllegalStateException("version.json response is empty or too large.")
                        )
                    }
                    val json = JSONObject(String(bodyBytes, Charsets.UTF_8))
                    val latestCode = json.optInt("latestVersionCode", -1)
                    val apkUrlRaw = json.optString("apkUrl").trim()
                    val releaseNotes = json.optString("releaseNotes").trim()
                        .ifBlank { "New build available with improvements and fixes." }
                    val latestName = json.optString("latestVersionName").trim()
                        .ifBlank { "Build $latestCode" }

                    if (latestCode <= 0) {
                        return@withTimeoutOrNull Result.failure<RemoteAppVersion?>(
                            IllegalStateException("version.json is missing a valid latestVersionCode.")
                        )
                    }
                    val safeApkUrl = validateHttpsPublicUrl(apkUrlRaw).getOrElse {
                        return@withTimeoutOrNull Result.failure<RemoteAppVersion?>(
                            IllegalArgumentException("Invalid apkUrl in version.json: ${it.localizedMessage}")
                        )
                    }

                    if (latestCode > currentVersionCode) {
                        Result.success(
                            RemoteAppVersion(
                                latestVersionCode = latestCode,
                                latestVersionName = latestName,
                                apkUrl = safeApkUrl,
                                releaseNotes = releaseNotes
                            )
                        )
                    } else {
                        Result.success(null)
                    }
                }
            }
            result ?: Result.failure(IllegalStateException("Update check timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(t.localizedMessage ?: "Failed to check for updates.")
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: RemoteAppVersion,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        // Clean older cached APK builds to keep storage light
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

        val targetFile = File(updatesDir, "openwill_v${info.latestVersionCode}.apk")
        val tempFile = File(updatesDir, "openwill_v${info.latestVersionCode}.apk.part")

        try {
            val safeApkUrl = validateHttpsPublicUrl(info.apkUrl).getOrElse {
                return@withContext Result.failure(it)
            }
            val request = Request.Builder()
                .url(safeApkUrl)
                .header("User-Agent", "Openwill-Updater/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("APK download failed (HTTP ${response.code}).")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty APK download response."))
                val total = body.contentLength()
                if (total > MAX_APK_BYTES) {
                    return@withContext Result.failure(IllegalStateException("APK file exceeds size limit."))
                }

                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastReported = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                error("APK file exceeds size limit.")
                            }
                            if (downloaded - lastReported >= 64 * 1024L || (total > 0 && downloaded == total)) {
                                lastReported = downloaded
                                val pct = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                                onProgress(pct, downloaded, total)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (tempFile.length() < 1024L) {
                runCatching { tempFile.delete() }
                return@withContext Result.failure(IllegalStateException("Downloaded file is too small to be a valid APK."))
            }

            // Confirm Android recognizes this as a valid APK archive before handing to installer
            val pkgInfo = context.packageManager.getPackageArchiveInfo(tempFile.absolutePath, 0)
            if (pkgInfo == null) {
                runCatching { tempFile.delete() }
                return@withContext Result.failure(IllegalStateException("Downloaded file is not a valid Android APK."))
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            Result.success(targetFile)
        } catch (e: CancellationException) {
            runCatching { tempFile.delete() }
            throw e
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            Result.failure(
                IllegalStateException(t.localizedMessage ?: "Failed to download APK update.")
            )
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallPermissionSettings(context: Context): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Launches Android's system package installer for the downloaded APK using FileProvider.
     */
    fun launchPackageInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        require(apkFile.exists() && apkFile.length() > 0L) { "Update APK file is missing." }
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
