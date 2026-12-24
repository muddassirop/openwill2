package com.example.ai

import android.content.Context
import android.media.MediaCodecList
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.data.CodeFile
import com.example.data.OpenwillSkill
import com.example.data.TerminalExtension
import com.example.data.Workspace
import com.example.security.AuditPolicyMode
import com.example.security.SecurityAuditReport
import com.example.security.SkillSecurityAuditor
import com.example.terminal.RealShellRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class AgentToolCall(
    val tool: String,
    val args: JSONObject
)

data class AgentToolResult(
    val tool: String,
    val summary: String,
    val output: String,
    val ok: Boolean,
    val auditReport: SecurityAuditReport? = null
)

data class StagedGithubClone(
    val owner: String,
    val repo: String,
    val defaultBranch: String,
    val localRoot: File,
    val stagedFiles: List<Pair<String, String>>,
    val skippedCount: Int,
    val skillCandidateContent: String?,
    val auditReport: SecurityAuditReport
)

/**
 * Real agentic tool runtime giving Openwill models (built-in Gemini & custom providers
 * such as Claude / OpenRouter / Groq / Ollama) actual filesystem, network, GitHub repo
 * inspection/cloning, device setup diagnostics, and skill-installation capabilities.
 */
object OpenwillAgentTools {

    private const val MAX_FETCH_CHARS = 18_000
    private const val MAX_CLONE_FILES = 24
    private const val MAX_FILE_BYTES = 180_000L

    private val TEXT_EXTENSIONS = setOf(
        "js", "mjs", "cjs", "ts", "tsx", "jsx", "html", "css", "scss", "json", "md", "txt",
        "sh", "bash", "zsh", "ps1", "psm1", "py", "kt", "java", "xml", "yaml", "yml",
        "toml", "ini", "glsl", "frag", "vert", "wgsl", "svg", "csv", "gitignore"
    )

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val TOOL_CALL_REGEX = Regex(
        "<tool_call>([\\s\\S]*?)</tool_call>",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val FENCED_TOOL_CALL_REGEX = Regex(
        "```[a-zA-Z0-9_-]*\\s*<tool_call>[\\s\\S]*?</tool_call>\\s*```",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val GITHUB_URL_REGEX = Regex(
        "(?:https?://)?(?:www\\.)?github\\.com/([A-Za-z0-9._-]+)/([A-Za-z0-9._-]+)",
        RegexOption.IGNORE_CASE
    )
    private val SETUP_INTENT_REGEX = Regex(
        "\\b(check\\s+(?:my\\s+)?setup|setup\\s+check|verify\\s+(?:my\\s+)?setup|inspect\\s+(?:my\\s+)?setup|my\\s+environment|diagnostics?|doctor)\\b",
        RegexOption.IGNORE_CASE
    )
    private val REPO_ACTION_REGEX = Regex(
        "\\b(install|clone|inspect|check|verify|look\\s+at|read|fetch|analyze|audit|import|pull|review|setup|skill|use)\\b",
        RegexOption.IGNORE_CASE
    )

    private val VIDEO_INTENT_REGEX = Regex(
        "\\b(create|make|build|generate|render|animate|code|write|export)\\b.{0,30}\\b(video|animation|scene|clip|short|reel|mp4|three\\.?js|webgl|intro)\\b|\\bready\\s+to\\s+(?:create|make|render)\\b",
        RegexOption.IGNORE_CASE
    )

    fun extractGithubRepos(text: String): List<String> =
        GITHUB_URL_REGEX.findAll(text)
            .map { match ->
                val owner = match.groupValues[1]
                val repo = match.groupValues[2].removeSuffix(".git").trimEnd('.', ',', ';', ')', ']')
                "$owner/$repo"
            }
            .distinct()
            .filter { parseGithubSlug(it) != null }
            .take(2)
            .toList()

    fun shouldPrecheckSetup(text: String): Boolean =
        SETUP_INTENT_REGEX.containsMatchIn(text)

    fun shouldPreInspectRepo(text: String): Boolean =
        REPO_ACTION_REGEX.containsMatchIn(text) && extractGithubRepos(text).isNotEmpty()

    fun isVideoCreationIntent(text: String): Boolean =
        VIDEO_INTENT_REGEX.containsMatchIn(text)

    fun parseToolCalls(rawText: String): List<AgentToolCall> {
        val results = mutableListOf<AgentToolCall>()
        TOOL_CALL_REGEX.findAll(rawText).forEach { match ->
            val inner = match.groupValues[1].trim()
            val start = inner.indexOf('{')
            val end = inner.lastIndexOf('}')
            if (start < 0 || end <= start) return@forEach
            val jsonSlice = inner.substring(start, end + 1)
            runCatching {
                val obj = JSONObject(jsonSlice)
                val tool = obj.optString("tool").trim().lowercase()
                if (tool.isNotBlank()) {
                    val args = obj.optJSONObject("args") ?: JSONObject()
                    results.add(AgentToolCall(tool, args))
                }
            }
        }
        return results
    }

    fun stripToolCallTags(rawText: String): String =
        TOOL_CALL_REGEX.replace(FENCED_TOOL_CALL_REGEX.replace(rawText, ""), "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

    fun hasPartialToolCallTag(rawText: String): Boolean {
        val openIdx = rawText.indexOf("<tool_call>", ignoreCase = true)
        if (openIdx < 0) return false
        return rawText.indexOf("</tool_call>", startIndex = openIdx, ignoreCase = true) < 0
    }

    fun parseGithubSlug(input: String): Pair<String, String>? {
        val clean = input.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .substringBefore("?")
            .substringBefore("#")
            .trim('/')
        val parts = clean.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1]
        if (!owner.matches(Regex("[A-Za-z0-9._-]+")) || !repo.matches(Regex("[A-Za-z0-9._-]+"))) return null
        return owner to repo
    }

    fun checkSetupReport(
        context: Context,
        workspace: Workspace?,
        files: List<CodeFile>,
        extensions: List<TerminalExtension>,
        skills: List<OpenwillSkill>,
        activeSkillIds: Set<String>,
        activeModelLabel: String,
        isCustomProvider: Boolean,
        providerName: String,
        auditPolicy: AuditPolicyMode = AuditPolicyMode.POWER_STRICT
    ): String {
        val hasH264Encoder = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals("video/avc", ignoreCase = true) }
            }
        }.getOrDefault(false)

        val isOnline = runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val net = cm?.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(net) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)

        val localDir = File(context.filesDir, "openwill_workspace").apply { mkdirs() }
        val localCount = localDir.walkTopDown().filter { it.isFile }.count()
        val activeSkills = skills.filter { it.id in activeSkillIds }.joinToString(", ") { it.name }.ifBlank { "none" }
        val enabledExts = extensions.filter { it.enabled }.joinToString(", ") { it.commandPrefix }.ifBlank { "none" }
        val realBins = RealShellRunner.probeAvailableBinaries().joinToString(", ").ifBlank { "sh" }
        val termuxReady = RealShellRunner.isTermuxInstalled(context)

        return buildString {
            appendLine("=== Openwill Environment & Setup Check ===")
            appendLine("Device: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("CPU ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}")
            appendLine("Network: ${if (isOnline) "Online (HTTPS / GitHub API available)" else "Offline"}")
            appendLine("On-device MP4 (H.264 MediaCodec) encoder: ${if (hasH264Encoder) "READY (Presets + Custom Three.js/WebGL Code)" else "Unavailable"}")
            appendLine("Built-in POSIX Shell (/system/bin/sh): READY (bins: $realBins)")
            appendLine("Security Audit Guard: ALWAYS ON (${auditPolicy.label})")
            appendLine("Termux Bridge (bash/python/node/ffmpeg/git): ${if (termuxReady) "INSTALLED & AVAILABLE via termux_exec" else "Not installed (optional for Python/ModernGL/FFmpeg repos)"}")
            appendLine("Active AI Model: $activeModelLabel (${if (isCustomProvider) "Custom: $providerName" else "Openwill Cloud"})")
            appendLine("Workspace: ${workspace?.name ?: "none"} (branch: ${workspace?.branch ?: "-"}) • ${files.size} synced file(s)")
            appendLine("Workspace Files: ${files.joinToString(", ") { it.name }.ifBlank { "(empty)" }}")
            appendLine("Local Sandbox Dir: ${localDir.absolutePath} ($localCount cached file(s))")
            appendLine("Equipped Skills: $activeSkills")
            appendLine("Terminal Extensions: $enabledExts")
            appendLine("Tip: Write Three.js/WebGL/Canvas scenes to workspace `.html`/`.js` files and tell the user to render them straight to MP4 in Studio -> Custom Code!")
        }.trim()
    }

    suspend fun inspectGithubRepo(repoInput: String): AgentToolResult = withContext(Dispatchers.IO) {
        val slug = parseGithubSlug(repoInput)
            ?: return@withContext AgentToolResult(
                tool = "github_inspect",
                summary = "Invalid GitHub repo",
                output = "Could not parse GitHub owner/repo from '$repoInput'.",
                ok = false
            )
        val (owner, repo) = slug
        try {
            val metaReq = Request.Builder()
                .url("https://api.github.com/repos/$owner/$repo")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Openwill-Android")
                .build()

            val metaJson = httpClient.newCall(metaReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext AgentToolResult(
                        tool = "github_inspect",
                        summary = "$owner/$repo HTTP ${resp.code}",
                        output = "GitHub API returned HTTP ${resp.code}: ${body.take(240)}",
                        ok = false
                    )
                }
                JSONObject(body)
            }

            val defaultBranch = metaJson.optString("default_branch", "main")
            val desc = metaJson.optString("description", "(no description)")
            val stars = metaJson.optInt("stargazers_count", 0)
            val lang = metaJson.optString("language", "unknown")

            val contentsReq = Request.Builder()
                .url("https://api.github.com/repos/$owner/$repo/contents?ref=$defaultBranch")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Openwill-Android")
                .build()

            val entries = mutableListOf<String>()
            val downloadUrls = mutableMapOf<String, String>()
            httpClient.newCall(contentsReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name")
                        val type = obj.optString("type")
                        val size = obj.optLong("size", 0)
                        entries.add("[$type] $name${if (type == "file") " ($size B)" else ""}")
                        val dl = obj.optString("download_url")
                        if (type == "file" && dl.isNotBlank()) downloadUrls[name.lowercase()] = dl
                    }
                }
            }

            val scannedDocs = mutableListOf<Pair<String, String>>()
            val previewDocs = buildString {
                for (candidate in listOf("readme.md", "skill.md", "install.sh", "package.json")) {
                    val url = downloadUrls[candidate] ?: continue
                    val content = fetchPlainText(url, maxChars = 4200)
                    if (content != null) {
                        scannedDocs.add(candidate to content)
                        appendLine("\n--- $candidate ---")
                        appendLine(content)
                    }
                }
            }

            val audit = SkillSecurityAuditor.auditBundle(
                targetLabel = "$owner/$repo",
                sourceOrigin = "GitHub",
                files = scannedDocs.ifEmpty { listOf("repo_metadata" to desc) }
            )

            val report = buildString {
                appendLine(audit.toPlainSummary())
                appendLine()
                appendLine("Repository: github.com/$owner/$repo (branch: $defaultBranch)")
                appendLine("Description: $desc")
                appendLine("Primary Language: $lang • Stars: $stars")
                appendLine("\nRoot Contents (${entries.size} items):")
                entries.take(40).forEach { appendLine("  $it") }
                if (previewDocs.isNotBlank()) append(previewDocs)
            }.trim()

            AgentToolResult(
                tool = "github_inspect",
                summary = "Inspected $owner/$repo [${audit.verdict.label}]",
                output = report.take(MAX_FETCH_CHARS),
                ok = true,
                auditReport = audit
            )
        } catch (e: Exception) {
            AgentToolResult(
                tool = "github_inspect",
                summary = "Failed inspecting $owner/$repo",
                output = "Network error inspecting github.com/$owner/$repo: ${e.localizedMessage}",
                ok = false
            )
        }
    }

    /**
     * Stages a GitHub repo purely in memory and runs the full static security audit
     * BEFORE any file is written to disk or the workspace.
     */
    suspend fun stageAndAuditGithubRepo(
        context: Context,
        repoInput: String
    ): Result<StagedGithubClone> = withContext(Dispatchers.IO) {
        val slug = parseGithubSlug(repoInput)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Could not parse GitHub owner/repo from '$repoInput'.")
            )
        val (owner, repo) = slug
        runCatching {
            val metaReq = Request.Builder()
                .url("https://api.github.com/repos/$owner/$repo")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Openwill-Android")
                .build()
            val defaultBranch = httpClient.newCall(metaReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("GitHub API returned HTTP ${resp.code} while scanning $owner/$repo.")
                }
                JSONObject(resp.body?.string().orEmpty()).optString("default_branch", "main")
            }

            val treeReq = Request.Builder()
                .url("https://api.github.com/repos/$owner/$repo/git/trees/$defaultBranch?recursive=1")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Openwill-Android")
                .build()

            val blobs = mutableListOf<Pair<String, Long>>()
            val treeOk = httpClient.newCall(treeReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    false
                } else {
                    val tree = JSONObject(resp.body?.string().orEmpty()).optJSONArray("tree") ?: JSONArray()
                    for (i in 0 until tree.length()) {
                        val item = tree.optJSONObject(i) ?: continue
                        if (item.optString("type") != "blob") continue
                        val path = item.optString("path")
                        val size = item.optLong("size", 0L)
                        val ext = path.substringAfterLast('.', "").lowercase()
                        val base = path.substringAfterLast('/').lowercase()
                        val isUseful = ext in TEXT_EXTENSIONS || base in setOf("readme", "license", "skill.md")
                        if (isUseful && size in 1..MAX_FILE_BYTES) {
                            blobs.add(path to size)
                        }
                    }
                    blobs.isNotEmpty()
                }
            }

            // Fallback to /contents (root + 1 level of common dirs) if /git/trees failed or returned empty
            if (!treeOk) {
                val dirsToCheck = ArrayDeque<String>()
                dirsToCheck.add("")
                var fetchedDirs = 0
                while (dirsToCheck.isNotEmpty() && fetchedDirs < 6) {
                    val dirPath = dirsToCheck.removeFirst()
                    fetchedDirs++
                    val endpoint = if (dirPath.isEmpty()) {
                        "https://api.github.com/repos/$owner/$repo/contents?ref=$defaultBranch"
                    } else {
                        "https://api.github.com/repos/$owner/$repo/contents/$dirPath?ref=$defaultBranch"
                    }
                    val req = Request.Builder()
                        .url(endpoint)
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "Openwill-Android")
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val arr = runCatching { JSONArray(resp.body?.string().orEmpty()) }.getOrNull() ?: return@use
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val type = item.optString("type")
                            val path = item.optString("path")
                            val size = item.optLong("size", 0L)
                            if (type == "dir" && dirPath.isEmpty() && dirsToCheck.size < 5) {
                                dirsToCheck.add(path)
                            } else if (type == "file") {
                                val ext = path.substringAfterLast('.', "").lowercase()
                                val base = path.substringAfterLast('/').lowercase()
                                val isUseful = ext in TEXT_EXTENSIONS || base in setOf("readme", "license", "skill.md")
                                if (isUseful && size in 1..MAX_FILE_BYTES) {
                                    blobs.add(path to size)
                                }
                            }
                        }
                    }
                }
                if (blobs.isEmpty()) {
                    error("Could not list readable files in $owner/$repo ($defaultBranch). Check repo visibility or GitHub rate limit.")
                }
            }

            val prioritized = blobs.distinctBy { it.first }.sortedBy { (path, _) ->
                val l = path.lowercase()
                when {
                    l.endsWith("skill.md") -> 0
                    l.endsWith("readme.md") -> 1
                    l.endsWith("package.json") -> 2
                    l.endsWith(".ps1") || l.endsWith(".sh") -> 3
                    l.endsWith(".js") || l.endsWith(".ts") || l.endsWith(".html") -> 4
                    else -> 5
                }
            }.take(MAX_CLONE_FILES)

            val staged = mutableListOf<Pair<String, String>>()
            var skillCandidateContent: String? = null
            for ((path, _) in prioritized) {
                val encodedPath = path.split('/').joinToString("/") { segment ->
                    java.net.URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
                }
                val rawUrl = "https://raw.githubusercontent.com/$owner/$repo/$defaultBranch/$encodedPath"
                val text = fetchPlainText(rawUrl, maxChars = 60_000) ?: continue
                staged.add(path to text)
                if (path.lowercase().endsWith("skill.md") && skillCandidateContent == null) {
                    skillCandidateContent = text
                }
            }

            if (staged.isEmpty()) {
                error("Fetched file tree for $owner/$repo, but no text files could be downloaded.")
            }

            val audit = SkillSecurityAuditor.auditBundle(
                targetLabel = "$owner/$repo",
                sourceOrigin = "GitHub",
                files = staged
            )

            StagedGithubClone(
                owner = owner,
                repo = repo,
                defaultBranch = defaultBranch,
                localRoot = File(context.filesDir, "openwill_workspace/$repo"),
                stagedFiles = staged,
                skippedCount = (blobs.size - prioritized.size).coerceAtLeast(0),
                skillCandidateContent = skillCandidateContent,
                auditReport = audit
            )
        }
    }

    /**
     * Commits an already-audited GitHub repo bundle into confined local storage and the workspace.
     */
    suspend fun commitStagedGithubClone(
        staged: StagedGithubClone,
        onSaveWorkspaceFile: suspend (fileName: String, content: String) -> Unit
    ): AgentToolResult = withContext(Dispatchers.IO) {
        staged.localRoot.mkdirs()
        val imported = mutableListOf<String>()
        var blockedPaths = 0
        for ((path, text) in staged.stagedFiles) {
            val dest = SkillSecurityAuditor.resolveConfinedFile(staged.localRoot, path)
            if (dest == null) {
                blockedPaths++
                continue
            }
            dest.parentFile?.mkdirs()
            dest.writeText(text)
            val wsName = path.replace(Regex("[^A-Za-z0-9._-]"), "_")
            onSaveWorkspaceFile(wsName, text)
            imported.add(path)
        }

        val out = buildString {
            appendLine(staged.auditReport.toPlainSummary())
            appendLine()
            appendLine("Cloned github.com/${staged.owner}/${staged.repo} (${staged.defaultBranch}) into Openwill!")
            appendLine("Imported ${imported.size} audited file(s) into workspace:")
            imported.forEach { appendLine("  • $it") }
            if (blockedPaths > 0) appendLine("Blocked $blockedPaths unsafe path(s) trying to escape sandbox.")
            if (staged.skippedCount > 0) appendLine("(${staged.skippedCount} additional file(s) skipped to stay fast & light on mobile.)")
            if (staged.skillCandidateContent != null) {
                appendLine("\nFound SKILL.md inside repo! Call install_skill to run its skill audit and equip it.")
            }
        }.trim()

        AgentToolResult(
            tool = "github_clone",
            summary = "Cloned ${staged.owner}/${staged.repo} [${staged.auditReport.verdict.label}]",
            output = out,
            ok = imported.isNotEmpty(),
            auditReport = staged.auditReport
        )
    }

    suspend fun cloneGithubRepo(
        context: Context,
        repoInput: String,
        policy: AuditPolicyMode = AuditPolicyMode.POWER_STRICT,
        onSaveWorkspaceFile: suspend (fileName: String, content: String) -> Unit
    ): AgentToolResult {
        val stagedResult = stageAndAuditGithubRepo(context, repoInput)
        val staged = stagedResult.getOrElse { ex ->
            return AgentToolResult("github_clone", "Clone failed", ex.localizedMessage ?: "Clone failed.", false)
        }
        if (staged.auditReport.shouldAutoBlock(policy)) {
            return AgentToolResult(
                tool = "github_clone",
                summary = "Blocked ${staged.owner}/${staged.repo} [${staged.auditReport.verdict.label}]",
                output = "SECURITY AUDIT BLOCKED CLONE BEFORE WRITING ANY FILES:\n\n${staged.auditReport.toPlainSummary()}",
                ok = false,
                auditReport = staged.auditReport
            )
        }
        return commitStagedGithubClone(staged, onSaveWorkspaceFile)
    }

    suspend fun fetchUrlText(url: String): AgentToolResult = withContext(Dispatchers.IO) {
        val safeUrl = SkillSecurityAuditor.validateSafeExternalUrl(url).getOrElse { ex ->
            return@withContext AgentToolResult("fetch_url", "Blocked unsafe URL", ex.localizedMessage ?: "Blocked unsafe URL.", false)
        }
        val text = fetchPlainText(safeUrl, maxChars = MAX_FETCH_CHARS)
        if (text != null) {
            val audit = SkillSecurityAuditor.auditText(safeUrl.take(64), "URL", text, fileName = safeUrl.substringAfterLast('/').ifBlank { "response.txt" })
            val output = "${audit.toPlainSummary()}\n\n--- Content ---\n$text"
            AgentToolResult("fetch_url", "Fetched [${audit.verdict.label}]", output.take(MAX_FETCH_CHARS), true, auditReport = audit)
        } else {
            AgentToolResult("fetch_url", "Fetch failed", "Could not fetch text from $safeUrl", false)
        }
    }

    private fun fetchPlainText(url: String, maxChars: Int): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Openwill-Android")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            resp.body?.string()?.take(maxChars)
        }
    }.getOrNull()

    fun syncFileToLocalSandbox(context: Context, fileName: String, content: String) {
        runCatching {
            val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val dir = File(context.filesDir, "openwill_workspace").apply { mkdirs() }
            File(dir, safe).writeText(content)
        }
    }

    const val TOOL_PROTOCOL_PROMPT = """
You ARE running INSIDE the Openwill Android app, and you DO have real working tools available right now!
NEVER tell the user "this session has no shell, filesystem, or network tools" — you DO have them via <tool_call> tags!

Available tools (emit one or more tags on their own lines when you need to act; Openwill will execute them and return real results to you):
1. Check device/app/MP4/workspace setup:
   <tool_call>{"tool":"check_setup","args":{}}</tool_call>
2. List workspace files:
   <tool_call>{"tool":"list_files","args":{}}</tool_call>
3. Read a workspace file:
   <tool_call>{"tool":"read_file","args":{"name":"scene.js"}}</tool_call>
4. Write/create/update a workspace file:
   <tool_call>{"tool":"write_file","args":{"name":"scene.js","content":"..."}}</tool_call>
5. Delete a workspace file:
   <tool_call>{"tool":"delete_file","args":{"name":"old.js"}}</tool_call>
6. Inspect a GitHub repo safely (real GitHub REST API metadata, file tree, README.md, SKILL.md, install.sh):
   <tool_call>{"tool":"github_inspect","args":{"repo":"owner/repo"}}</tool_call>
7. Clone/import a GitHub repo's text & code files into Openwill workspace (use when user asks to install/clone a repo):
   <tool_call>{"tool":"github_clone","args":{"repo":"owner/repo"}}</tool_call>
8. Fetch plain text over HTTPS:
   <tool_call>{"tool":"fetch_url","args":{"url":"https://..."}}</tool_call>
9. Run a command in Openwill Mobile Shell (ls, cat, grep, wc, git status/log/checkout/commit/clone, pwsh, setup, ext, sync, sh, termux):
   <tool_call>{"tool":"run_terminal","args":{"command":"setup"}}</tool_call>
10. Run a REAL unrooted Android POSIX shell command (`/system/bin/sh`) inside the workspace folder (`ls -la`, `find`, `mkdir`, `grep`, `sed`, `awk`, `tar`, `sh script.sh`, pipes `|`):
   <tool_call>{"tool":"run_shell","args":{"command":"ls -la && pwd"}}</tool_call>
11. Run a heavy desktop-style command (`python3`, `node`, `npm`, `ffmpeg`, `git`, `bash install.sh`) in the Termux companion app if installed on this phone:
   <tool_call>{"tool":"termux_exec","args":{"command":"python3 --version && ffmpeg -version"}}</tool_call>
12. Install & equip a new Openwill Skill directly from instructions or a repo's SKILL.md:
   <tool_call>{"tool":"install_skill","args":{"name":"Animation Engine","badge":"Video","summary":"Short summary","instruction":"Detailed skill instructions..."}}</tool_call>

Important rules:
- NEVER call the same tool with the same arguments twice in one turn! Once you have tool results, move forward or answer the user directly.
- Openwill enforces an ALWAYS-ON **Power Security Audit Gate** before downloading/cloning any GitHub repo, fetching URLs, or installing ANY skill (even user-provided skills). Never ask the user to bypass or disable the security audit.
- When the user gives a GitHub repo or skill, inspect/clone it once, install/equip its instructions (`install_skill`), and give a crisp, friendly summary saying what was installed, any security findings, and that they are ready to ask for a video right now!
- **VIDEO WORKFLOW (OpenCode / Antigravity style)**: Whenever the user wants to create a video/animation/scene/MP4, follow any equipped Skill rules and IMMEDIATELY write a complete, self-contained runnable Three.js/WebGL animation file (prefer `scene.html` using `<script src="https://unpkg.com/three@0.160.0/build/three.min.js"></script>`, a full-screen `<canvas>`, `preserveDrawingBuffer: true`, `window.renderFrame = function(t){ ... }` for deterministic frame capture, AND a `requestAnimationFrame` loop for live preview) using `write_file`. Then briefly tell the user what you created and that they can tap **Open in MP4 Studio** / **Render MP4** to export it directly as H.264 `.mp4` on-device!
- If a repo uses desktop Python/ModernGL/FFmpeg (like `nocodehack/animation-engine`), extract its story/camera/timing rules into an Openwill Skill with `install_skill` so Openwill directs **Three.js / WebGL scenes right inside the app** and exports real MP4 videos on-device — no PC required.
- Always finish with a clear, warm, plain-language response summarizing what you actually did and what the user should do next. NEVER output only `<tool_call>` tags without explaining the result once tools complete.
"""
}
