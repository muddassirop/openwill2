package com.example.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.ui.theme.SynAnnotation
import com.example.ui.theme.SynComment
import com.example.ui.theme.SynFunction
import com.example.ui.theme.SynKeyword
import com.example.ui.theme.SynNumber
import com.example.ui.theme.SynOperator
import com.example.ui.theme.SynString
import com.example.ui.theme.SynType
import com.example.ui.theme.VeloTextPrimary

class CodeSyntaxVisualTransformation(
    private val language: String
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(
            text = highlightCode(text.text, language),
            offsetMapping = OffsetMapping.Identity
        )
    }
}

private val JS_KEYWORDS = setOf(
    "import", "export", "from", "const", "let", "var", "function", "return",
    "if", "else", "for", "while", "new", "class", "extends", "async", "await",
    "try", "catch", "true", "false", "null", "undefined", "this", "switch", "case", "default"
)

private val KT_KEYWORDS = setOf(
    "package", "import", "fun", "val", "var", "class", "data", "object", "interface",
    "sealed", "enum", "return", "if", "else", "when", "for", "while", "try", "catch",
    "true", "false", "null", "private", "public", "override", "suspend", "companion"
)

private val PS_KEYWORDS = setOf(
    "param", "function", "foreach", "if", "else", "throw", "return", "try", "catch",
    "in", "not", "and", "or", "Write-Host", "Test-Path", "New-Item", "Remove-Item",
    "Set-Content", "Get-Command", "Out-Null"
)

private val PY_KEYWORDS = setOf(
    "def", "class", "import", "from", "return", "if", "elif", "else", "for", "while",
    "try", "except", "with", "as", "True", "False", "None", "async", "await", "pass"
)

private val NUMBER_REGEX = Regex("\\b\\d+(\\.\\d+)?f?\\b")
private val STRING_REGEX = Regex("(\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`(?:\\\\.|[^`\\\\])*`)")
private val COMMENT_SLASH_REGEX = Regex("(//[^\\n]*|/\\*[\\s\\S]*?\\*/)")
private val COMMENT_HASH_REGEX = Regex("(#[^\\n]*|<#[\\s\\S]*?#>)")
private val ANNOTATION_REGEX = Regex("@[A-Za-z_][A-Za-z0-9_]*")
private val PS_VAR_REGEX = Regex("\\$[A-Za-z_][A-Za-z0-9_]*")
private val FUNC_CALL_REGEX = Regex("\\b([a-zA-Z_][a-zA-Z0-9_]*)\\s*(?=\\()")
private val TYPE_REGEX = Regex("\\b[A-Z][A-Za-z0-9_]+\\b")
private val OPERATOR_REGEX = Regex("(=>|->|===|!==|==|!=|<=|>=|&&|\\|\\|)")
private val WORD_REGEX = Regex("\\b[A-Za-z][A-Za-z0-9_-]*\\b")

fun highlightCode(code: String, language: String): AnnotatedString {
    val builder = AnnotatedString.Builder(code)
    val lang = language.lowercase()

    // Base color
    if (code.isNotEmpty()) {
        builder.addStyle(SpanStyle(color = VeloTextPrimary), 0, code.length)
    }

    val keywords = when (lang) {
        "kotlin" -> KT_KEYWORDS
        "powershell" -> PS_KEYWORDS
        "python" -> PY_KEYWORDS
        "javascript", "typescript" -> JS_KEYWORDS
        else -> JS_KEYWORDS + KT_KEYWORDS
    }

    // Types
    TYPE_REGEX.findAll(code).forEach { match ->
        builder.addStyle(SpanStyle(color = SynType), match.range.first, match.range.last + 1)
    }

    // Function calls
    FUNC_CALL_REGEX.findAll(code).forEach { match ->
        val group = match.groups[1] ?: return@forEach
        if (group.value !in keywords) {
            builder.addStyle(SpanStyle(color = SynFunction), group.range.first, group.range.last + 1)
        }
    }

    // Keywords
    WORD_REGEX.findAll(code).forEach { match ->
        if (match.value in keywords) {
            builder.addStyle(
                SpanStyle(color = SynKeyword, fontWeight = FontWeight.Medium),
                match.range.first,
                match.range.last + 1
            )
        }
    }

    // Numbers & Operators
    NUMBER_REGEX.findAll(code).forEach { match ->
        builder.addStyle(SpanStyle(color = SynNumber), match.range.first, match.range.last + 1)
    }
    OPERATOR_REGEX.findAll(code).forEach { match ->
        builder.addStyle(SpanStyle(color = SynOperator), match.range.first, match.range.last + 1)
    }

    // Annotations / PowerShell vars
    if (lang == "powershell") {
        PS_VAR_REGEX.findAll(code).forEach { match ->
            builder.addStyle(SpanStyle(color = SynAnnotation), match.range.first, match.range.last + 1)
        }
    } else {
        ANNOTATION_REGEX.findAll(code).forEach { match ->
            builder.addStyle(SpanStyle(color = SynAnnotation), match.range.first, match.range.last + 1)
        }
    }

    // Strings override inner keywords/numbers
    STRING_REGEX.findAll(code).forEach { match ->
        builder.addStyle(SpanStyle(color = SynString), match.range.first, match.range.last + 1)
    }

    // Comments take highest visual priority
    val commentRegex = if (lang == "powershell" || lang == "python" || lang == "shell" || lang == "yaml") {
        COMMENT_HASH_REGEX
    } else {
        COMMENT_SLASH_REGEX
    }
    commentRegex.findAll(code).forEach { match ->
        builder.addStyle(
            SpanStyle(color = SynComment, fontStyle = FontStyle.Italic),
            match.range.first,
            match.range.last + 1
        )
    }

    return builder.toAnnotatedString()
}
