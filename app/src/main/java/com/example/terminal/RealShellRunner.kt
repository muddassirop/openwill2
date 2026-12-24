package com.example.terminal

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.CodeFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

data class ShellExecutionResult(
    val exitCode: Int,
    val output: String,
    val timedOut: Boolean = false
)

/**
 * Real unrooted POSIX shell execution on Android via the built-in `/system/bin/sh` (Toybox)
 * scoped strictly inside Openwill's private workspace directory (`filesDir/openwill_workspace`),
 * plus an optional Termux `RUN_COMMAND` intent bridge for heavy desktop packages (python, ffmpeg,
 * node, npm, git, install.sh).
 *
 * Play-Policy compliant: executes no dynamically downloaded native binaries.
 */
object RealShellRunner {

    private const val TERMUX_PACKAGE = "com.termux"
    private const val TERMUX_RUN_SERVICE = "com.termux.app.RunCommandService"
    private const val TERMUX_ACTION = "com.termux.RUN_COMMAND"
    private const val MAX_OUTPUT_CHARS = 12_000
    private const val TIMEOUT_SECONDS = 12L

    private val SHELL_PATH: String = if (File("/system/bin/sh").canExecute()) "/system/bin/sh" else "sh"

    fun workspaceDir(context: Context): File =
        File(context.filesDir, "openwill_workspace").apply { mkdirs() }

    /**
     * Mirror current workspace files into the real sandbox directory before executing shell commands
     * so `ls`, `cat`, `grep`, `sh script.sh`, etc. see up-to-date contents.
     */
    fun syncWorkspaceToDisk(context: Context, files: List<CodeFile>): File {
        val dir = workspaceDir(context)
        files.forEach { file ->
            runCatching {
                val safeName = file.name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "file.txt" }
                val target = File(dir, safeName)
                if (!target.exists() || target.readText() != file.content) {
                    target.writeText(file.content)
                }
            }
        }
        return dir
    }

    /**
     * Execute a real POSIX shell command inside `filesDir/openwill_workspace`.
     */
    suspend fun runSh(
        context: Context,
        command: String,
        files: List<CodeFile> = emptyList(),
        timeoutSeconds: Long = TIMEOUT_SECONDS
    ): ShellExecutionResult = withContext(Dispatchers.IO) {
        val clean = command.trim()
        if (clean.isEmpty()) return@withContext ShellExecutionResult(0, "")

        val workDir = syncWorkspaceToDisk(context, files)
        try {
            val pb = ProcessBuilder(SHELL_PATH, "-c", clean)
                .directory(workDir)
                .redirectErrorStream(true)
            pb.environment()["HOME"] = workDir.absolutePath
            pb.environment()["PWD"] = workDir.absolutePath
            pb.environment()["TMPDIR"] = context.cacheDir.absolutePath
            pb.environment()["OPENWILL_WORKSPACE"] = workDir.absolutePath

            val process = pb.start()
            val outBuilder = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    process.inputStream.bufferedReader().use { reader ->
                        val buf = CharArray(1024)
                        while (true) {
                            val read = reader.read(buf)
                            if (read <= 0) break
                            synchronized(outBuilder) {
                                if (outBuilder.length < MAX_OUTPUT_CHARS) {
                                    val remain = MAX_OUTPUT_CHARS - outBuilder.length
                                    outBuilder.append(buf, 0, read.coerceAtMost(remain))
                                }
                            }
                        }
                    }
                }
            }
            readerThread.start()

            val finished = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            } else {
                val deadlineMs = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(timeoutSeconds)
                var done = false
                while (System.currentTimeMillis() < deadlineMs) {
                    try {
                        process.exitValue()
                        done = true
                        break
                    } catch (_: IllegalThreadStateException) {
                        Thread.sleep(100L)
                    }
                }
                done
            }
            if (!finished) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process.destroyForcibly()
                } else {
                    process.destroy()
                }
                readerThread.join(600L)
                val partial = synchronized(outBuilder) { outBuilder.toString().trim() }
                return@withContext ShellExecutionResult(
                    exitCode = -1,
                    output = buildString {
                        if (partial.isNotEmpty()) appendLine(partial)
                        append("[Timed out after ${timeoutSeconds}s]")
                    },
                    timedOut = true
                )
            }

            readerThread.join(1000L)
            val exitCode = process.exitValue()
            val text = synchronized(outBuilder) { outBuilder.toString().trim() }
            ShellExecutionResult(
                exitCode = exitCode,
                output = text.ifEmpty { "(exit $exitCode, no output)" }
            )
        } catch (e: Exception) {
            ShellExecutionResult(
                exitCode = -1,
                output = "Shell error: ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        }
    }

    /**
     * Checks whether the optional Termux companion app is installed on this Android device.
     */
    fun isTermuxInstalled(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                TERMUX_PACKAGE,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        }
        true
    }.getOrDefault(false)

    /**
     * Dispatches a command to Termux via `RUN_COMMAND` when installed.
     * Supports bash, git, python3, node, npm, ffmpeg, and install.sh natively in Termux.
     */
    fun runInTermux(
        context: Context,
        command: String,
        background: Boolean = false
    ): Result<String> {
        if (!isTermuxInstalled(context)) {
            return Result.failure(
                IllegalStateException(
                    "Termux is not installed. Install Termux (F-Droid/GitHub), add `allow-external-apps=true` in ~/.termux/termux.properties, and grant Openwill the 'Run commands in Termux' permission."
                )
            )
        }
        val clean = command.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty Termux command."))
        }
        return runCatching {
            val intent = Intent().apply {
                setClassName(TERMUX_PACKAGE, TERMUX_RUN_SERVICE)
                action = TERMUX_ACTION
                putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
                putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", clean))
                putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
                putExtra("com.termux.RUN_COMMAND_BACKGROUND", background)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && background) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            "Sent to Termux: $clean"
        }.recoverCatching { ex ->
            throw IllegalStateException(
                "Could not invoke Termux (${ex.localizedMessage}). Enable `allow-external-apps=true` in ~/.termux/termux.properties and allow 'Run commands in Termux' in Android app settings."
            )
        }
    }

    /**
     * Probes which real binaries exist in Android's sandboxed `/system/bin` PATH.
     */
    fun probeAvailableBinaries(): List<String> {
        val candidates = listOf("sh", "toybox", "ls", "cat", "grep", "sed", "awk", "find", "tar", "sha256sum", "unzip", "curl", "python3", "node", "git", "ffmpeg")
        val pathDirs = listOf("/system/bin", "/system/xbin", "/vendor/bin")
        return candidates.filter { bin ->
            pathDirs.any { dir -> File(dir, bin).canExecute() }
        }
    }
}
