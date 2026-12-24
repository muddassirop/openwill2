package com.example.terminal

import com.example.data.CodeFile
import com.example.data.GitCommit
import com.example.data.TerminalExtension
import com.example.data.TerminalLineType
import com.example.data.Workspace

data class TerminalCommandOutput(
    val lines: List<Pair<String, TerminalLineType>>,
    val clearScreen: Boolean = false
)

interface TerminalActions {
    suspend fun createFile(name: String, content: String): String
    suspend fun deleteFile(name: String): String
    suspend fun commit(message: String): String
    suspend fun checkoutBranch(branch: String): String
    suspend fun syncNow(): String
    suspend fun askAi(prompt: String): String
    suspend fun checkSetup(): String
    suspend fun cloneGithub(repo: String): String
    suspend fun fetchUrl(url: String): String
    suspend fun runSh(command: String): String
    suspend fun runTermux(command: String): String
}

private val REAL_SH_VERBS = setOf(
    "sh", "find", "mkdir", "cp", "mv", "head", "tail", "uname", "whoami",
    "df", "sed", "awk", "tar", "sha256sum", "date", "stat", "printf", "expr", "id"
)

object TerminalEngine {

    suspend fun execute(
        rawCommand: String,
        workspace: Workspace?,
        files: List<CodeFile>,
        commits: List<GitCommit>,
        extensions: List<TerminalExtension>,
        actions: TerminalActions
    ): TerminalCommandOutput {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return TerminalCommandOutput(emptyList())
        val parts = cmd.split(Regex("\\s+"))
        val head = parts[0].lowercase()
        val args = parts.drop(1)

        val isGitClone = head == "git" && args.firstOrNull()?.lowercase() == "clone"
        val isRealShell = head in REAL_SH_VERBS || head == "termux" || head == "bash"
        if (workspace == null && !isGitClone && !isRealShell && head !in setOf("help", "clear", "ext", "sync", "setup", "doctor", "env", "curl")) {
            return TerminalCommandOutput(
                listOf("No active workspace selected. Open the Files tab to create or join one." to TerminalLineType.ERROR)
            )
        }

        // Check installed enabled extensions first
        val matchingExt = extensions.firstOrNull {
            it.enabled && it.commandPrefix.equals(head, ignoreCase = true)
        }
        if (matchingExt != null) {
            return TerminalCommandOutput(
                listOf(
                    "[ext:${matchingExt.name}] executing template..." to TerminalLineType.ACCENT,
                    matchingExt.scriptTemplate to TerminalLineType.DIM,
                    when (matchingExt.commandPrefix.lowercase()) {
                        "three" -> "Three.js render ready -> switch to Studio tab or run render_threejs.ps1 in desktop PowerShell."
                        "pslint" -> runPowerShellAudit(files)
                        "gflow" -> "Branch: ${workspace?.branch ?: "main"} | Files: ${files.size} | Commits: ${commits.size}"
                        else -> "Macro '${matchingExt.name}' executed in workspace '${workspace?.name}'."
                    } to TerminalLineType.SUCCESS
                )
            )
        }

        return when (head) {
            "clear", "cls" -> TerminalCommandOutput(emptyList(), clearScreen = true)
            "help" -> TerminalCommandOutput(
                listOf(
                    "Openwill Mobile Shell — Available Commands:" to TerminalLineType.ACCENT,
                    "  ls                       List files in workspace" to TerminalLineType.OUTPUT,
                    "  cat <file>               Print file contents" to TerminalLineType.OUTPUT,
                    "  touch <file>             Create a new file" to TerminalLineType.OUTPUT,
                    "  rm <file>                Delete a file" to TerminalLineType.OUTPUT,
                    "  grep <pattern>           Search across workspace files" to TerminalLineType.OUTPUT,
                    "  wc <file>                Count lines and characters" to TerminalLineType.OUTPUT,
                    "  pwd                      Show active workspace path" to TerminalLineType.OUTPUT,
                    "  git status               Check branch & workspace status" to TerminalLineType.OUTPUT,
                    "  git branch               Show current branch" to TerminalLineType.OUTPUT,
                    "  git checkout -b <name>   Switch or create branch" to TerminalLineType.OUTPUT,
                    "  git commit -m \"msg\"      Record a cloud-synced commit" to TerminalLineType.OUTPUT,
                    "  git log                  View recent commits" to TerminalLineType.OUTPUT,
                    "  setup / doctor           Inspect device, MP4 encoder, shell & Termux" to TerminalLineType.OUTPUT,
                    "  sh <command>             Run real Android POSIX shell (/system/bin/sh)" to TerminalLineType.OUTPUT,
                    "  termux <command>         Run bash/python/node/ffmpeg in Termux app" to TerminalLineType.OUTPUT,
                    "  git clone <owner/repo>   Clone GitHub repo files into workspace" to TerminalLineType.OUTPUT,
                    "  curl <https://url>       Fetch plain text from HTTPS URL" to TerminalLineType.OUTPUT,
                    "  pwsh [script.ps1]        Analyze PowerShell Three.js pipeline" to TerminalLineType.OUTPUT,
                    "  ext list                 List installed extensions" to TerminalLineType.OUTPUT,
                    "  ai <prompt>              Send quick prompt to active AI" to TerminalLineType.OUTPUT,
                    "  sync                     Push offline changes to cloud" to TerminalLineType.OUTPUT,
                    "  clear                    Clear terminal screen" to TerminalLineType.OUTPUT
                )
            )
            "setup", "doctor", "env" -> {
                val report = actions.checkSetup()
                TerminalCommandOutput(report.lines().map { it to TerminalLineType.OUTPUT })
            }
            "sh", "bash" -> {
                val script = cmd.removePrefix(parts[0]).trim()
                if (script.isEmpty()) {
                    TerminalCommandOutput(listOf("Usage: sh <POSIX command>  (e.g. sh ls -la && pwd)" to TerminalLineType.ERROR))
                } else {
                    val out = actions.runSh(script)
                    val isErr = out.startsWith("Shell error:") || out.contains("[exit ")
                    TerminalCommandOutput(out.lines().take(60).map { it to if (isErr && it.startsWith("Shell error:")) TerminalLineType.ERROR else TerminalLineType.OUTPUT })
                }
            }
            "termux" -> {
                val termuxCmd = cmd.removePrefix(parts[0]).trim()
                if (termuxCmd.isEmpty()) {
                    TerminalCommandOutput(listOf("Usage: termux <command>  (e.g. termux pkg install python ffmpeg nodejs git)" to TerminalLineType.ERROR))
                } else {
                    val out = actions.runTermux(termuxCmd)
                    val type = if (out.startsWith("Sent to Termux:")) TerminalLineType.SUCCESS else TerminalLineType.ERROR
                    TerminalCommandOutput(out.lines().map { it to type })
                }
            }
            "curl" -> {
                val url = args.firstOrNull()
                    ?: return TerminalCommandOutput(listOf("Usage: curl <https://url>" to TerminalLineType.ERROR))
                val out = actions.fetchUrl(url)
                TerminalCommandOutput(out.lines().take(40).map { it to TerminalLineType.DIM })
            }
            "pwd" -> TerminalCommandOutput(
                listOf("/openwill/${workspace!!.name.lowercase().replace(' ', '-')}" to TerminalLineType.OUTPUT)
            )
            "ls", "dir" -> {
                if (files.isEmpty()) {
                    TerminalCommandOutput(listOf("(workspace is empty)" to TerminalLineType.DIM))
                } else {
                    val lines = files.map { f ->
                        val size = f.content.length
                        String.format("%-24s %6d B  v%d  [%s]", f.name, size, f.version, f.language) to TerminalLineType.OUTPUT
                    }
                    TerminalCommandOutput(lines)
                }
            }
            "echo" -> TerminalCommandOutput(
                listOf(cmd.removePrefix(parts[0]).trim() to TerminalLineType.OUTPUT)
            )
            "cat" -> {
                val target = args.firstOrNull()
                    ?: return TerminalCommandOutput(listOf("Usage: cat <filename>" to TerminalLineType.ERROR))
                val file = files.firstOrNull { it.name.equals(target, ignoreCase = true) }
                    ?: return TerminalCommandOutput(listOf("cat: $target: No such file" to TerminalLineType.ERROR))
                val preview = file.content.lines().take(28).map { it to TerminalLineType.DIM }
                val suffix = if (file.content.lines().size > 28) {
                    listOf("... (${file.content.lines().size - 28} more lines — open in Code tab)" to TerminalLineType.ACCENT)
                } else emptyList()
                TerminalCommandOutput(preview + suffix)
            }
            "touch" -> {
                val target = args.firstOrNull()
                    ?: return TerminalCommandOutput(listOf("Usage: touch <filename>" to TerminalLineType.ERROR))
                val msg = actions.createFile(target, "// Created from Openwill Terminal\n")
                TerminalCommandOutput(listOf(msg to TerminalLineType.SUCCESS))
            }
            "rm" -> {
                val target = args.firstOrNull()
                    ?: return TerminalCommandOutput(listOf("Usage: rm <filename>" to TerminalLineType.ERROR))
                val msg = actions.deleteFile(target)
                TerminalCommandOutput(listOf(msg to TerminalLineType.SUCCESS))
            }
            "grep" -> {
                val pattern = args.joinToString(" ").trim()
                if (pattern.isEmpty()) {
                    return TerminalCommandOutput(listOf("Usage: grep <pattern>" to TerminalLineType.ERROR))
                }
                val hits = mutableListOf<Pair<String, TerminalLineType>>()
                files.forEach { file ->
                    file.content.lines().forEachIndexed { idx, line ->
                        if (line.contains(pattern, ignoreCase = true)) {
                            hits.add("${file.name}:${idx + 1}: ${line.trim().take(80)}" to TerminalLineType.OUTPUT)
                        }
                    }
                }
                if (hits.isEmpty()) {
                    TerminalCommandOutput(listOf("No matches for '$pattern'" to TerminalLineType.DIM))
                } else {
                    TerminalCommandOutput(hits.take(30))
                }
            }
            "wc" -> {
                val target = args.firstOrNull()
                    ?: return TerminalCommandOutput(listOf("Usage: wc <filename>" to TerminalLineType.ERROR))
                val file = files.firstOrNull { it.name.equals(target, ignoreCase = true) }
                    ?: return TerminalCommandOutput(listOf("wc: $target: No such file" to TerminalLineType.ERROR))
                val lines = file.content.lines().size
                val words = file.content.split(Regex("\\s+")).count { it.isNotBlank() }
                TerminalCommandOutput(
                    listOf("$lines lines  $words words  ${file.content.length} chars  ${file.name}" to TerminalLineType.OUTPUT)
                )
            }
            "git" -> {
                if (workspace == null && args.firstOrNull()?.lowercase() == "clone") {
                    val repoArg = args.getOrNull(1)
                    if (repoArg.isNullOrBlank()) {
                        TerminalCommandOutput(listOf("Usage: git clone <https://github.com/owner/repo>" to TerminalLineType.ERROR))
                    } else {
                        val out = actions.cloneGithub(repoArg)
                        TerminalCommandOutput(out.lines().map { it to TerminalLineType.SUCCESS })
                    }
                } else {
                    handleGit(args, cmd, workspace!!, files, commits, actions)
                }
            }
            "pwsh", "powershell" -> {
                val target = args.firstOrNull() ?: "render_threejs.ps1"
                val psFile = files.firstOrNull { it.name.equals(target, ignoreCase = true) }
                if (psFile == null) {
                    TerminalCommandOutput(
                        listOf(
                            "pwsh: '$target' not found. Open the Studio tab to generate render_threejs.ps1." to TerminalLineType.ERROR
                        )
                    )
                } else {
                    val hasFfmpeg = psFile.content.contains("ffmpeg", ignoreCase = true)
                    val hasNode = psFile.content.contains("puppeteer", ignoreCase = true) || psFile.content.contains("node", ignoreCase = true)
                    TerminalCommandOutput(
                        listOf(
                            "PS> Validating $target (${psFile.content.lines().size} lines)" to TerminalLineType.ACCENT,
                            "• Node / Puppeteer capture step: ${if (hasNode) "OK" else "Missing"}" to (if (hasNode) TerminalLineType.SUCCESS else TerminalLineType.ERROR),
                            "• FFmpeg MP4 encode step: ${if (hasFfmpeg) "OK" else "Missing"}" to (if (hasFfmpeg) TerminalLineType.SUCCESS else TerminalLineType.ERROR),
                            "• Desktop command: pwsh ./$target -Fps 60 -Duration 8" to TerminalLineType.OUTPUT,
                            "Note: Android sandboxes cannot execute Windows PowerShell natively; edit & export script here, then run on Windows/pwsh." to TerminalLineType.DIM
                        )
                    )
                }
            }
            "ext" -> {
                if (extensions.isEmpty()) {
                    TerminalCommandOutput(listOf("No extensions installed yet. Add one in the Extensions sub-tab." to TerminalLineType.DIM))
                } else {
                    TerminalCommandOutput(
                        extensions.map {
                            val badge = if (it.enabled) "ON " else "OFF"
                            "[$badge] ${it.commandPrefix.padEnd(10)} — ${it.name}: ${it.description}" to
                                if (it.enabled) TerminalLineType.SUCCESS else TerminalLineType.DIM
                        }
                    )
                }
            }
            "sync" -> {
                val msg = actions.syncNow()
                TerminalCommandOutput(listOf(msg to TerminalLineType.SUCCESS))
            }
            "ai" -> {
                val prompt = cmd.removePrefix(parts[0]).trim()
                if (prompt.isEmpty()) {
                    TerminalCommandOutput(listOf("Usage: ai <your coding question>" to TerminalLineType.ERROR))
                } else {
                    val msg = actions.askAi(prompt)
                    TerminalCommandOutput(listOf(msg to TerminalLineType.ACCENT))
                }
            }
            in REAL_SH_VERBS -> {
                val out = actions.runSh(cmd)
                TerminalCommandOutput(out.lines().take(60).map { it to TerminalLineType.OUTPUT })
            }
            else -> TerminalCommandOutput(
                listOf(
                    "Command not found: $head. Try 'sh $cmd', 'termux $cmd', or type 'help'." to TerminalLineType.ERROR
                )
            )
        }
    }

    private suspend fun handleGit(
        args: List<String>,
        fullCmd: String,
        workspace: Workspace,
        files: List<CodeFile>,
        commits: List<GitCommit>,
        actions: TerminalActions
    ): TerminalCommandOutput {
        val sub = args.firstOrNull()?.lowercase() ?: "status"
        return when (sub) {
            "status" -> TerminalCommandOutput(
                listOf(
                    "On branch ${workspace.branch}" to TerminalLineType.ACCENT,
                    "Tracked files: ${files.size} | Total commits: ${commits.size}" to TerminalLineType.OUTPUT,
                    "Collaborators: ${workspace.memberUids.size} | Invite: ${workspace.inviteCode}" to TerminalLineType.DIM,
                    "working tree synced with Openwill Cloud" to TerminalLineType.SUCCESS
                )
            )
            "branch" -> TerminalCommandOutput(
                listOf("* ${workspace.branch}" to TerminalLineType.SUCCESS)
            )
            "checkout" -> {
                val bIndex = args.indexOf("-b")
                val target = if (bIndex >= 0 && bIndex + 1 < args.size) args[bIndex + 1] else args.getOrNull(1)
                if (target.isNullOrBlank()) {
                    TerminalCommandOutput(listOf("Usage: git checkout -b <branch>" to TerminalLineType.ERROR))
                } else {
                    val msg = actions.checkoutBranch(target)
                    TerminalCommandOutput(listOf(msg to TerminalLineType.SUCCESS))
                }
            }
            "commit" -> {
                val match = Regex("-m\\s+[\"']([^\"']+)[\"']").find(fullCmd)
                val msg = match?.groupValues?.get(1) ?: args.drop(2).joinToString(" ").trim()
                if (msg.isBlank()) {
                    TerminalCommandOutput(listOf("Usage: git commit -m \"message\"" to TerminalLineType.ERROR))
                } else {
                    val out = actions.commit(msg)
                    TerminalCommandOutput(listOf(out to TerminalLineType.SUCCESS))
                }
            }
            "log" -> {
                if (commits.isEmpty()) {
                    TerminalCommandOutput(listOf("No commits recorded yet." to TerminalLineType.DIM))
                } else {
                    TerminalCommandOutput(
                        commits.take(10).map { c ->
                            "${c.hash} (${c.branch}) ${c.message} — ${c.authorName}" to TerminalLineType.OUTPUT
                        }
                    )
                }
            }
            "clone" -> {
                val repoArg = args.getOrNull(1)
                if (repoArg.isNullOrBlank()) {
                    TerminalCommandOutput(listOf("Usage: git clone <https://github.com/owner/repo>" to TerminalLineType.ERROR))
                } else {
                    val out = actions.cloneGithub(repoArg)
                    TerminalCommandOutput(out.lines().map { it to TerminalLineType.SUCCESS })
                }
            }
            else -> TerminalCommandOutput(
                listOf("git $sub: supported commands are status, branch, checkout, commit, log, clone." to TerminalLineType.ERROR)
            )
        }
    }

    private fun runPowerShellAudit(files: List<CodeFile>): String {
        val psFiles = files.filter { it.name.endsWith(".ps1", ignoreCase = true) }
        if (psFiles.isEmpty()) return "No .ps1 files found. Generate render_threejs.ps1 in Studio."
        val strict = psFiles.count { it.content.contains("ErrorActionPreference", ignoreCase = true) }
        return "Audited ${psFiles.size} PowerShell script(s): $strict enforce strict ErrorActionPreference."
    }
}
