package com.example.data

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TaskStatus(val label: String) {
    TODO("To Do"),
    IN_PROGRESS("In Progress"),
    DONE("Done");

    companion object {
        fun fromRaw(raw: String): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: TODO
    }
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class ProviderProtocol(val label: String) {
    OPENAI_COMPAT("OpenAI Compatible"),
    OLLAMA("Ollama Local"),
    CUSTOM("Custom JSON");

    companion object {
        fun fromRaw(raw: String): ProviderProtocol =
            entries.firstOrNull { it.name == raw } ?: OPENAI_COMPAT
    }
}

enum class AttachmentKind { IMAGE, VIDEO, FILE }

data class DraftAttachment(
    val id: String,
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val kind: AttachmentKind,
    val sizeBytes: Long = 0L,
    val thumbnail: Bitmap? = null,
    val textSnippet: String? = null
)

data class ModelOption(
    val providerId: String,
    val providerName: String,
    val modelId: String,
    val displayName: String,
    val isBuiltIn: Boolean,
    val badge: String = ""
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val title: String = "New chat",
    val preview: String = "",
    val modelLabel: String = "Gemini 4 Hydrogen",
    val pinned: Boolean = false,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ThreadMessage(
    @DocumentId val id: String = "",
    val threadId: String = "",
    val role: String = "user",
    val content: String = "",
    val modelLabel: String = "Gemini 4 Hydrogen",
    val attachments: List<String> = emptyList(),
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val description: String = "",
    val language: String = "javascript",
    val branch: String = "main",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val memberEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkspaceInvite(
    @DocumentId val code: String = "",
    val workspaceId: String = "",
    val workspaceName: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CodeFile(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val workspaceId: String = "",
    val memberUids: List<String> = emptyList(),
    val path: String = "",
    val name: String = "",
    val language: String = "javascript",
    val content: String = "",
    val lastEditedBy: String = "",
    val lastEditedByName: String = "",
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GitCommit(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val workspaceId: String = "",
    val memberUids: List<String> = emptyList(),
    val message: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val branch: String = "main",
    val hash: String = "",
    val filesChanged: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val workspaceId: String = "",
    val memberUids: List<String> = emptyList(),
    val role: String = "user",
    val content: String = "",
    val providerLabel: String = "Gemini 4 Hydrogen",
    val authorUid: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DevTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val notes: String = "",
    val status: String = TaskStatus.TODO.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val workspaceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TerminalExtension(
    @DocumentId val id: String = "",
    val name: String = "",
    val commandPrefix: String = "",
    val description: String = "",
    val category: String = "Workflow",
    val scriptTemplate: String = "",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomProviderConfig(
    @DocumentId val id: String = "",
    val name: String = "",
    val baseUrl: String = "",
    val modelId: String = "",
    val models: List<String> = emptyList(),
    val protocol: String = ProviderProtocol.OPENAI_COMPAT.name,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class TerminalLine(
    val id: Long,
    val text: String,
    val type: TerminalLineType = TerminalLineType.OUTPUT
)

enum class TerminalLineType {
    COMMAND,
    OUTPUT,
    SUCCESS,
    ERROR,
    ACCENT,
    DIM
}

fun detectLanguageFromFileName(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "kt", "kts" -> "kotlin"
        "js", "mjs", "cjs" -> "javascript"
        "ts", "tsx" -> "typescript"
        "jsx" -> "javascript"
        "ps1", "psm1" -> "powershell"
        "py" -> "python"
        "json" -> "json"
        "html", "htm" -> "html"
        "css", "scss" -> "css"
        "md" -> "markdown"
        "sh", "bash" -> "shell"
        "yaml", "yml" -> "yaml"
        else -> "text"
    }
}
