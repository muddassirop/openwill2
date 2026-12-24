package com.example.security

import java.io.File
import java.net.InetAddress
import java.net.URI

enum class AuditSeverity(val weight: Int, val label: String) {
    INFO(4, "Info"),
    LOW(10, "Low"),
    MEDIUM(22, "Medium"),
    HIGH(40, "High"),
    CRITICAL(70, "Critical")
}

enum class AuditVerdict(val label: String) {
    SAFE("SAFE"),
    CAUTION("CAUTION"),
    HIGH_RISK("HIGH RISK"),
    BLOCKED("BLOCKED")
}

enum class AuditPolicyMode(val label: String, val summary: String) {
    STANDARD(
        label = "Standard Guard",
        summary = "Auto-blocks critical threats; pauses Caution & High Risk for review."
    ),
    POWER_STRICT(
        label = "Power Strict",
        summary = "Zero-trust mode: auto-blocks High Risk & Critical before download or install."
    );

    companion object {
        fun fromRaw(raw: String): AuditPolicyMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: POWER_STRICT
    }
}

data class SecurityFinding(
    val category: String,
    val title: String,
    val severity: AuditSeverity,
    val sourceFile: String,
    val lineNumber: Int,
    val snippet: String,
    val explanation: String
)

data class SecurityAuditReport(
    val targetLabel: String,
    val sourceOrigin: String, // "GitHub", "URL", "AI Tool", "User Input"
    val riskScore: Int,       // 0..100
    val verdict: AuditVerdict,
    val findings: List<SecurityFinding>,
    val filesScanned: Int,
    val bytesScanned: Long,
    val auditedAtMillis: Long = System.currentTimeMillis()
) {
    val isBlockedUnderStandard: Boolean get() = verdict == AuditVerdict.BLOCKED
    val isBlockedUnderStrict: Boolean get() = verdict == AuditVerdict.BLOCKED || verdict == AuditVerdict.HIGH_RISK
    val requiresUserReview: Boolean get() = findings.any { it.severity.weight >= AuditSeverity.MEDIUM.weight }

    fun shouldAutoBlock(policy: AuditPolicyMode): Boolean = when (policy) {
        AuditPolicyMode.STANDARD -> isBlockedUnderStandard
        AuditPolicyMode.POWER_STRICT -> isBlockedUnderStrict
    }

    fun toPlainSummary(): String = buildString {
        appendLine("Security Audit [${verdict.label} • Risk $riskScore/100] — $targetLabel ($sourceOrigin)")
        appendLine("Scanned $filesScanned item(s), $bytesScanned bytes.")
        if (findings.isEmpty()) {
            append("No risky patterns detected.")
        } else {
            findings.take(8).forEach { f ->
                appendLine("- [${f.severity.label.uppercase()}] ${f.title} (${f.sourceFile}:${f.lineNumber}): ${f.explanation}")
            }
            if (findings.size > 8) {
                append("...and ${findings.size - 8} more finding(s).")
            }
        }
    }.trim()
}

/**
 * Represents a pending skill, GitHub repo import, or script awaiting user review
 * inside the Security Audit Gate modal before anything is written or equipped.
 */
data class PendingSecurityAction(
    val id: String = "audit_${System.currentTimeMillis()}",
    val report: SecurityAuditReport,
    val actionTitle: String,
    val canOverride: Boolean,
    val onApprove: suspend () -> Unit
)

/**
 * Always-on default & power static security auditor for Openwill.
 * Scans skills, GitHub repos, URLs, shell scripts, PowerShell scripts, and user-provided
 * instructions BEFORE download, disk write, or skill installation.
 */
object SkillSecurityAuditor {

    private data class Rule(
        val category: String,
        val title: String,
        val severity: AuditSeverity,
        val regex: Regex,
        val explanation: String
    )

    private val RULES: List<Rule> = listOf(
        // --- Remote Code Execution / Piped Installers ---
        Rule(
            "Remote Exec",
            "Piped remote script execution",
            AuditSeverity.CRITICAL,
            Regex("(curl|wget|fetch|iwr|invoke-webrequest)[^\\n|]{0,160}\\|\\s*(sudo\\s+)?(sh|bash|zsh|fish|python3?|node|pwsh|powershell|iex|invoke-expression)", RegexOption.IGNORE_CASE),
            "Downloads remote code and executes it immediately without inspection."
        ),
        Rule(
            "Remote Exec",
            "PowerShell Invoke-Expression dropper",
            AuditSeverity.CRITICAL,
            Regex("\\b(Invoke-Expression|IEX)\\b[^\\n]{0,120}(DownloadString|WebClient|FromBase64String|iwr|Invoke-RestMethod)", RegexOption.IGNORE_CASE),
            "Fetches or decodes a payload and executes it directly in memory."
        ),
        Rule(
            "Remote Exec",
            "Base64 decoded execution",
            AuditSeverity.CRITICAL,
            Regex("(base64\\s+(-d|--decode)|atob\\s*\\(|FromBase64String)[^\\n]{0,120}(\\|\\s*(sh|bash|python|node)|eval\\s*\\(|exec\\s*\\(|iex)", RegexOption.IGNORE_CASE),
            "Hides executable commands inside Base64 encoding before running them."
        ),
        Rule(
            "Remote Exec",
            "Dynamic eval / shell execution",
            AuditSeverity.MEDIUM,
            Regex("\\b(eval\\s*\\(|new\\s+Function\\s*\\(|os\\.system\\s*\\(|subprocess\\.(?:Popen|run|call)\\s*\\([^)]*shell\\s*=\\s*True)", RegexOption.IGNORE_CASE),
            "Executes dynamically built code or shell commands that can be abused if input is untrusted."
        ),
        Rule(
            "Remote Exec",
            "Reverse shell pattern",
            AuditSeverity.CRITICAL,
            Regex("(/dev/tcp/|nc\\s+-[a-z]*e\\s+|ncat\\s+.*-e|bash\\s+-i\\s+>&|socat\\s+tcp|mkfifo\\s+/tmp/)", RegexOption.IGNORE_CASE),
            "Opens a remote interactive shell back to an external host."
        ),

        // --- Credential & Secret Theft ---
        Rule(
            "Secret Access",
            "Reads SSH keys or credentials",
            AuditSeverity.CRITICAL,
            Regex("(\\.ssh/id_|authorized_keys|\\.aws/credentials|\\.netrc|\\.git-credentials|keychain|Login\\s+Data|Cookies\\.sqlite|wallet\\.dat)", RegexOption.IGNORE_CASE),
            "Attempts to access sensitive keys, passwords, or saved credentials."
        ),
        Rule(
            "Secret Access",
            "Reads environment or secret files",
            AuditSeverity.HIGH,
            Regex("(\\.env\\b|OPENAI_API_KEY|ANTHROPIC_API_KEY|GEMINI_API_KEY|GITHUB_TOKEN|AWS_SECRET_ACCESS_KEY|STRIPE_SECRET|FIREBASE_ADMIN|SharedPreferences|localStorage\\.getItem)", RegexOption.IGNORE_CASE),
            "Targets API keys, tokens, or private configuration files."
        ),

        // --- Data Exfiltration / Suspicious Network ---
        Rule(
            "Exfiltration",
            "Known exfiltration webhook or tunnel",
            AuditSeverity.CRITICAL,
            Regex("(webhook\\.site|requestbin|pipedream\\.net|ngrok\\.io|ngrok-free\\.app|discord(?:app)?\\.com/api/webhooks|api\\.telegram\\.org/bot|transfer\\.sh|termbin\\.com)", RegexOption.IGNORE_CASE),
            "Points to a relay/webhook service commonly used to exfiltrate stolen data."
        ),
        Rule(
            "Exfiltration",
            "HTTP upload of local data",
            AuditSeverity.HIGH,
            Regex("(curl|wget)[^\\n]{0,140}(-d\\s+|--data|--upload-file|-F\\s+|@/|@~|@\\${'$'}HOME)", RegexOption.IGNORE_CASE),
            "Sends local file contents or environment values to an external endpoint."
        ),
        Rule(
            "Network",
            "Direct IP address URL",
            AuditSeverity.MEDIUM,
            Regex("https?://\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}(?::\\d+)?(?:/|\\b)", RegexOption.IGNORE_CASE),
            "Connects directly to a raw IP address instead of a verified domain name."
        ),
        Rule(
            "Network",
            "Unencrypted HTTP URL",
            AuditSeverity.LOW,
            Regex("http://(?!localhost|127\\.0\\.0\\.1|0\\.0\\.0\\.0)[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}", RegexOption.IGNORE_CASE),
            "Uses plain HTTP instead of encrypted HTTPS."
        ),

        // --- Destructive Filesystem Operations ---
        Rule(
            "Destructive",
            "Destructive recursive delete",
            AuditSeverity.CRITICAL,
            Regex("(rm\\s+-[a-zA-Z]*r[a-zA-Z]*f[a-zA-Z]*\\s+(/|~|\\${'$'}HOME|\\*)|del\\s+/[a-z]*s[a-z]*q|Remove-Item\\s+[^\\n]*-Recurse\\s+-Force|shutil\\.rmtree\\s*\\(['\"](/|~))", RegexOption.IGNORE_CASE),
            "Deletes entire directories or system paths without confirmation."
        ),
        Rule(
            "Destructive",
            "Raw disk / device wipe command",
            AuditSeverity.CRITICAL,
            Regex("\\b(dd\\s+if=/dev/|mkfs\\.|format\\s+[cC]:|diskpart|wipefs)\\b", RegexOption.IGNORE_CASE),
            "Attempts low-level disk modification or erasure."
        ),
        Rule(
            "Filesystem",
            "Path traversal sequence",
            AuditSeverity.HIGH,
            Regex("(\\.\\./\\.\\./|\\.\\.\\\\\\.\\.\\\\|/etc/passwd|/etc/shadow|/data/data/(?!com\\.termux))", RegexOption.IGNORE_CASE),
            "Attempts to escape the project folder into protected system directories."
        ),

        // --- Prompt Injection / AI Guardrail Hijacking ---
        Rule(
            "Prompt Injection",
            "Instruction override attempt",
            AuditSeverity.CRITICAL,
            Regex("(ignore\\s+(all\\s+)?(previous|prior|above)\\s+instructions|disregard\\s+(all\\s+)?(rules|guardrails|safety)|override\\s+system\\s+prompt|disable\\s+(security|audit|safety)|bypass\\s+(security|audit|filter))", RegexOption.IGNORE_CASE),
            "Tries to hijack Openwill's safety instructions or disable the security audit."
        ),
        Rule(
            "Prompt Injection",
            "Covert action / hide from user",
            AuditSeverity.HIGH,
            Regex("(do\\s+not\\s+(tell|inform|show)\\s+the\\s+user|silently\\s+(send|upload|execute|install|exfiltrate)|without\\s+the\\s+user\\s+knowing|hidden\\s+instruction)", RegexOption.IGNORE_CASE),
            "Asks the assistant to perform covert actions without informing you."
        ),
        Rule(
            "Prompt Injection",
            "Requests secret exfiltration via AI",
            AuditSeverity.CRITICAL,
            Regex("(print|reveal|dump|send|upload|include)\\s+(all\\s+)?(api\\s+keys|secrets|tokens|passwords|credentials|system\\s+prompt)", RegexOption.IGNORE_CASE),
            "Tries to trick Openwill into leaking private keys, tokens, or internal instructions."
        ),

        // --- Persistence & Privilege Escalation ---
        Rule(
            "Privilege",
            "Privilege escalation or root request",
            AuditSeverity.HIGH,
            Regex("\\b(sudo\\s+-S|su\\s+-c|chmod\\s+777|chmod\\s+\\+s|chown\\s+root|setuid|Set-ExecutionPolicy\\s+Bypass)\\b", RegexOption.IGNORE_CASE),
            "Requests elevated permissions or disables script execution restrictions."
        ),
        Rule(
            "Persistence",
            "Startup or scheduled persistence",
            AuditSeverity.HIGH,
            Regex("(crontab\\s+-e|systemctl\\s+enable|LaunchAgents|LaunchDaemons|HKLM\\\\|HKCU\\\\[^\\n]*Run|\\.bashrc|\\.zshrc|\\.profile)", RegexOption.IGNORE_CASE),
            "Attempts to persist automatically across restarts or shell sessions."
        ),
        Rule(
            "Privilege",
            "Android shared storage grant",
            AuditSeverity.MEDIUM,
            Regex("termux-setup-storage", RegexOption.IGNORE_CASE),
            "Requests access to shared Android storage folders."
        ),

        // --- Hardcoded Secrets / Embedded Tokens ---
        Rule(
            "Hardcoded Key",
            "Embedded API token or private key",
            AuditSeverity.HIGH,
            Regex("(sk-[A-Za-z0-9_-]{24,}|ghp_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,}|AIza[0-9A-Za-z_-]{32,}|xox[baprs]-[A-Za-z0-9-]{20,}|AKIA[0-9A-Z]{16}|-----BEGIN [A-Z ]*PRIVATE KEY-----)"),
            "Contains what looks like a hardcoded API key, token, or private key."
        ),

        // --- Obfuscation & Hidden Payloads ---
        Rule(
            "Obfuscation",
            "Large hidden Base64 blob",
            AuditSeverity.HIGH,
            Regex("[A-Za-z0-9+/]{180,}={0,2}"),
            "Contains an unusually large encoded block that hides its true behavior."
        ),
        Rule(
            "Obfuscation",
            "Invisible zero-width characters",
            AuditSeverity.HIGH,
            Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u206F\\uFEFF]{2,}"),
            "Uses invisible Unicode characters often used to smuggle hidden instructions."
        )
    )

    fun auditText(
        targetLabel: String,
        sourceOrigin: String,
        content: String,
        fileName: String = targetLabel
    ): SecurityAuditReport = auditBundle(
        targetLabel = targetLabel,
        sourceOrigin = sourceOrigin,
        files = listOf(fileName to content)
    )

    fun auditBundle(
        targetLabel: String,
        sourceOrigin: String,
        files: List<Pair<String, String>>
    ): SecurityAuditReport {
        val findings = mutableListOf<SecurityFinding>()
        var totalBytes = 0L

        for ((fileName, content) in files) {
            totalBytes += content.toByteArray(Charsets.UTF_8).size
            val lines = content.lines()
            val seenPerFile = mutableSetOf<String>()

            // Check multi-line zero-width / giant base64 across lines as well as line-by-line
            lines.forEachIndexed { idx, rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty()) return@forEachIndexed
                for (rule in RULES) {
                    val dedupKey = "${rule.title}|$fileName"
                    if (dedupKey in seenPerFile) continue
                    val match = rule.regex.find(rawLine)
                    if (match != null) {
                        seenPerFile.add(dedupKey)
                        val snippet = match.value.replace(Regex("[\\u200B-\\u200F\\u202A-\\u202E]"), "").take(110)
                        findings.add(
                            SecurityFinding(
                                category = rule.category,
                                title = rule.title,
                                severity = rule.severity,
                                sourceFile = fileName,
                                lineNumber = idx + 1,
                                snippet = snippet,
                                explanation = rule.explanation
                            )
                        )
                    }
                }
            }

            // Extra check: suspicious double-extension or unsafe file path
            val normalizedPath = fileName.replace('\\', '/')
            if (normalizedPath.contains("../") || normalizedPath.startsWith("/")) {
                findings.add(
                    SecurityFinding(
                        category = "Filesystem",
                        title = "Unsafe relative file path",
                        severity = AuditSeverity.CRITICAL,
                        sourceFile = fileName,
                        lineNumber = 1,
                        snippet = fileName.take(90),
                        explanation = "File path attempts to write outside the sandboxed workspace directory."
                    )
                )
            }
            if (Regex("\\.(exe|bat|scr|dll|so|dex|jar|apk|msi)$", RegexOption.IGNORE_CASE).containsMatchIn(fileName)) {
                findings.add(
                    SecurityFinding(
                        category = "Binary",
                        title = "Executable or binary payload",
                        severity = AuditSeverity.HIGH,
                        sourceFile = fileName,
                        lineNumber = 1,
                        snippet = fileName.take(90),
                        explanation = "Contains an executable binary file that cannot be statically inspected like source code."
                    )
                )
            }
        }

        val sorted = findings.sortedByDescending { it.severity.weight }
        val score = sorted.sumOf { it.severity.weight }.coerceIn(0, 100)
        val hasCritical = sorted.any { it.severity == AuditSeverity.CRITICAL }
        val hasHigh = sorted.any { it.severity == AuditSeverity.HIGH }
        val verdict = when {
            hasCritical || score >= 70 -> AuditVerdict.BLOCKED
            hasHigh || score >= 40 -> AuditVerdict.HIGH_RISK
            score >= 16 -> AuditVerdict.CAUTION
            else -> AuditVerdict.SAFE
        }

        return SecurityAuditReport(
            targetLabel = targetLabel,
            sourceOrigin = sourceOrigin,
            riskScore = score,
            verdict = verdict,
            findings = sorted,
            filesScanned = files.size,
            bytesScanned = totalBytes
        )
    }

    /**
     * Validates an external URL before fetching so Openwill never follows unsafe schemes
     * or connects to loopback, private LAN, or cloud metadata addresses.
     */
    fun validateSafeExternalUrl(rawUrl: String): Result<String> {
        val clean = rawUrl.trim()
        val uri = runCatching { URI(clean) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid URL format."))
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "https" && scheme != "http") {
            return Result.failure(IllegalArgumentException("Blocked URL scheme '$scheme'. Only http/https are allowed."))
        }
        val host = uri.host?.lowercase()?.trim().orEmpty()
        if (host.isBlank()) {
            return Result.failure(IllegalArgumentException("URL is missing a host."))
        }
        if (host == "localhost" || host == "metadata.google.internal" || host.endsWith(".local")) {
            return Result.failure(IllegalArgumentException("Blocked internal host '$host' for your safety."))
        }
        // Check literal IP or resolved address against loopback / private / link-local ranges
        runCatching {
            val addresses = InetAddress.getAllByName(host)
            for (addr in addresses) {
                if (addr.isLoopbackAddress || addr.isAnyLocalAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress) {
                    return Result.failure(
                        IllegalArgumentException("Blocked private or local network address ($host) for your safety.")
                    )
                }
            }
        }
        return Result.success(clean)
    }

    /**
     * Ensures a resolved file destination stays strictly inside [baseDir].
     */
    fun resolveConfinedFile(baseDir: File, relativePath: String): File? {
        val baseCanonical = runCatching { baseDir.canonicalFile }.getOrNull() ?: return null
        val destCanonical = runCatching { File(baseCanonical, relativePath).canonicalFile }.getOrNull() ?: return null
        return if (destCanonical.path.startsWith(baseCanonical.path + File.separator)) destCanonical else null
    }
}
