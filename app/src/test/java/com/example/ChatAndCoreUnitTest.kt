package com.example

import com.example.ai.AiEngine
import com.example.data.ChatExportFormatter
import com.example.data.ProviderProtocol
import com.example.data.ThreadMessage
import com.example.ui.components.MarkdownSegment
import com.example.ui.components.formatInlineMarkdown
import com.example.ui.components.isShellLanguage
import com.example.ui.components.parseMarkdownSegments
import com.example.update.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Pure JVM unit tests covering chat export formatting, markdown parsing,
 * shell language detection, update URL/version helpers, and network errors.
 */
class ChatAndCoreUnitTest {

    @Test
    fun parseMarkdownSegments_splitsProseAndFencedCodeBlocks() {
        val raw = """
            Here is a quick snippet:
            ```kotlin
            fun greet() = "hi"
            ```
            Done!
        """.trimIndent()

        val segments = parseMarkdownSegments(raw)
        assertEquals(3, segments.size)
        assertEquals(MarkdownSegment.TextBlock("Here is a quick snippet:"), segments[0])
        assertEquals(MarkdownSegment.CodeBlock("kotlin", "fun greet() = \"hi\""), segments[1])
        assertEquals(MarkdownSegment.TextBlock("Done!"), segments[2])
    }

    @Test
    fun parseMarkdownSegments_handlesUnclosedStreamingCodeFence() {
        val streaming = "Working on it:\n```js\nconst scene = new THREE.Scene();"
        val segments = parseMarkdownSegments(streaming)
        assertEquals(2, segments.size)
        assertEquals(MarkdownSegment.TextBlock("Working on it:"), segments[0])
        assertEquals(
            MarkdownSegment.CodeBlock("js", "const scene = new THREE.Scene();"),
            segments[1]
        )
    }

    @Test
    fun formatInlineMarkdown_rendersHeadingsBulletsBoldItalicAndLinks() {
        val raw = """
            ## Title
            - **Bold** item with *italic* and `code`
            > Quote note [Docs](https://example.com)
        """.trimIndent()

        val formatted = formatInlineMarkdown(raw).text
        assertTrue(formatted.contains("Title"))
        assertTrue(formatted.contains("•  Bold item with italic and code"))
        assertTrue(formatted.contains("│ Quote note Docs"))
        assertFalse(formatted.contains("```"))
        assertFalse(formatted.contains("**"))
        assertFalse(formatted.contains("https://example.com"))
    }

    @Test
    fun isShellLanguage_matchesKnownShellAliases() {
        assertTrue(isShellLanguage("bash"))
        assertTrue(isShellLanguage("PowerShell"))
        assertTrue(isShellLanguage(" ps1 "))
        assertFalse(isShellLanguage("kotlin"))
        assertFalse(isShellLanguage("javascript"))
    }

    @Test
    fun chatExportFormatter_producesCleanMarkdownAndPlainText() {
        val messages = listOf(
            ThreadMessage(id = "1", role = "user", content = "Write a hello script"),
            ThreadMessage(
                id = "2",
                role = "assistant",
                modelLabel = "Gemini 4 Hydrogen",
                content = "```sh\necho hello\n```"
            )
        )

        val md = ChatExportFormatter.toMarkdown("Shell Demo", messages)
        assertTrue(md.startsWith("# Shell Demo"))
        assertTrue(md.contains("## You"))
        assertTrue(md.contains("## Gemini 4 Hydrogen"))
        assertTrue(md.contains("```sh\necho hello\n```"))
        assertTrue(md.contains("---"))

        val txt = ChatExportFormatter.toPlainText("Shell Demo", messages)
        assertTrue(txt.startsWith("Shell Demo\n=========="))
        assertTrue(txt.contains("You:\nWrite a hello script"))
        assertTrue(txt.contains("Gemini 4 Hydrogen:"))
    }

    @Test
    fun chatExportFormatter_handlesEmptyMessagesAndBlankTitle() {
        val md = ChatExportFormatter.toMarkdown("   ", emptyList())
        assertTrue(md.startsWith("# Openwill Chat"))
        assertTrue(md.contains("_No messages yet._"))

        val txt = ChatExportFormatter.toPlainText("", emptyList())
        assertTrue(txt.startsWith("Openwill Chat"))
        assertTrue(txt.contains("No messages yet."))
    }

    @Test
    fun appUpdateManager_normalizesGithubBlobUrlAndComparesVersions() {
        val blob = "https://github.com/muddassirop/openwill2/blob/main/version.json"
        assertEquals(
            "https://raw.githubusercontent.com/muddassirop/openwill2/main/version.json",
            AppUpdateManager.normalizeGithubUrl(blob)
        )
        assertEquals(
            "https://raw.githubusercontent.com/muddassirop/openwill2/main/version.json",
            AppUpdateManager.normalizeGithubUrl(
                "  https://raw.githubusercontent.com/muddassirop/openwill2/main/version.json  "
            )
        )
        assertTrue(AppUpdateManager.isNewerVersion(remoteCode = 11, currentCode = 10))
        assertFalse(AppUpdateManager.isNewerVersion(remoteCode = 10, currentCode = 10))
        assertFalse(AppUpdateManager.isNewerVersion(remoteCode = 0, currentCode = 0))
    }

    @Test
    fun aiEngine_buildsDiscoveryUrlsAndClassifiesRetryableCodes() {
        val engine = AiEngine()
        assertEquals(
            "https://openrouter.ai/api/v1/models",
            engine.buildModelsUrl("https://openrouter.ai/api/v1/", ProviderProtocol.OPENAI_COMPAT)
        )
        assertEquals(
            "https://api.example.com/v1/models",
            engine.buildModelsUrl("https://api.example.com/v1/chat/completions", ProviderProtocol.OPENAI_COMPAT)
        )
        assertEquals(
            "http://10.0.2.2:11434/api/tags",
            engine.buildModelsUrl("http://10.0.2.2:11434/", ProviderProtocol.OLLAMA)
        )
        assertTrue(engine.isRetryableProviderCode(429))
        assertTrue(engine.isRetryableProviderCode(503))
        assertFalse(engine.isRetryableProviderCode(401))
        assertFalse(engine.isRetryableProviderCode(404))
        assertTrue(engine.friendlyNetworkError(UnknownHostException("offline")).contains("network", ignoreCase = true))
        assertTrue(engine.friendlyNetworkError(SocketTimeoutException("timeout")).contains("Retry"))
    }
}
