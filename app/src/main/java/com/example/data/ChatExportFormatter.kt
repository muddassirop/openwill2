package com.example.data

/**
 * Formats an Openwill chat conversation into portable Markdown or plain text
 * suitable for Android's share sheet or clipboard export.
 */
object ChatExportFormatter {

    fun toMarkdown(
        title: String,
        messages: List<ThreadMessage>
    ): String = buildString {
        val safeTitle = title.trim().ifBlank { "Openwill Chat" }
        append("# ").append(safeTitle).append("\n\n")
        if (messages.isEmpty()) {
            append("_No messages yet._\n")
            return@buildString
        }
        messages.forEachIndexed { index, msg ->
            val speaker = when (msg.role.lowercase()) {
                "user" -> "You"
                "assistant" -> msg.modelLabel.ifBlank { "Openwill" }
                else -> msg.role.replaceFirstChar { it.uppercase() }
            }
            append("## ").append(speaker).append("\n\n")
            if (msg.attachments.isNotEmpty()) {
                append("_Attachments: ")
                    .append(msg.attachments.joinToString(", "))
                    .append("_\n\n")
            }
            append(msg.content.trim())
            if (index < messages.lastIndex) {
                append("\n\n---\n\n")
            } else {
                append("\n")
            }
        }
    }

    fun toPlainText(
        title: String,
        messages: List<ThreadMessage>
    ): String = buildString {
        val safeTitle = title.trim().ifBlank { "Openwill Chat" }
        append(safeTitle).append("\n")
        append("=".repeat(safeTitle.length.coerceAtMost(48))).append("\n\n")
        if (messages.isEmpty()) {
            append("No messages yet.\n")
            return@buildString
        }
        messages.forEachIndexed { index, msg ->
            val speaker = when (msg.role.lowercase()) {
                "user" -> "You"
                "assistant" -> msg.modelLabel.ifBlank { "Openwill" }
                else -> msg.role.replaceFirstChar { it.uppercase() }
            }
            append(speaker).append(":\n")
            if (msg.attachments.isNotEmpty()) {
                append("[Attachments: ")
                    .append(msg.attachments.joinToString(", "))
                    .append("]\n")
            }
            append(msg.content.trim())
            if (index < messages.lastIndex) {
                append("\n\n")
            } else {
                append("\n")
            }
        }
    }
}
