package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.editor.highlightCode
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlassSurfaceBrush
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpecularBorderBrush
import com.example.ui.theme.SpecularBorderSoftBrush
import com.example.ui.theme.VeloBg
import com.example.ui.theme.VeloCobalt
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloSurfaceHigh
import com.example.ui.theme.VeloTextMuted
import com.example.ui.theme.VeloTextSecondary

/**
 * Directional top-lit glass surface evoking milled anodized hardware and OLED depth.
 * Supports spring-damped scale press feedback and subtle haptics when [onClick] is supplied.
 */
@Composable
fun SpecularGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    borderBrush: Brush = SpecularBorderSoftBrush,
    backgroundBrush: Brush = GlassSurfaceBrush,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.978f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "glass_card_scale"
    )

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = FrostWhite.copy(alpha = 0.14f)),
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(backgroundBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickableMod),
        content = content
    )
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = Color(0xD9191A20),
        border = BorderStroke(1.dp, FrostWhite.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = dotColor, modifier = Modifier.size(12.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp
                ),
                color = FrostWhite.copy(alpha = 0.90f)
            )
        }
    }
}

sealed interface MarkdownSegment {
    data class TextBlock(val text: String) : MarkdownSegment
    data class CodeBlock(val language: String, val code: String) : MarkdownSegment
}

fun parseMarkdownSegments(raw: String): List<MarkdownSegment> {
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\r?\\n([\\s\\S]*?)```")
    val segments = mutableListOf<MarkdownSegment>()
    var cursor = 0
    regex.findAll(raw).forEach { match ->
        if (match.range.first > cursor) {
            val before = raw.substring(cursor, match.range.first).trim()
            if (before.isNotEmpty()) segments.add(MarkdownSegment.TextBlock(before))
        }
        val lang = match.groupValues[1].ifBlank { "text" }
        val code = match.groupValues[2].trimEnd()
        segments.add(MarkdownSegment.CodeBlock(lang, code))
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tailRaw = raw.substring(cursor)
        val unclosedMatch = Regex("```([a-zA-Z0-9_+-]*)\\r?\\n([\\s\\S]*)$").find(tailRaw)
        if (unclosedMatch != null) {
            val before = tailRaw.substring(0, unclosedMatch.range.first).trim()
            if (before.isNotEmpty()) segments.add(MarkdownSegment.TextBlock(before))
            val lang = unclosedMatch.groupValues[1].ifBlank { "text" }
            val code = unclosedMatch.groupValues[2].trimEnd()
            segments.add(MarkdownSegment.CodeBlock(lang, code))
        } else {
            val tail = tailRaw.trim()
            if (tail.isNotEmpty()) segments.add(MarkdownSegment.TextBlock(tail))
        }
    }
    return segments
}

private val ShellLanguages = setOf(
    "bash", "sh", "zsh", "shell", "ps1", "powershell", "cmd", "bat", "console", "terminal"
)

fun isShellLanguage(language: String): Boolean {
    return language.trim().lowercase() in ShellLanguages
}

/**
 * Formats lightweight markdown (`code`, **bold**, *italic*, [links](url),
 * bullet lists, blockquotes, and # headings) so chat replies read cleanly
 * without leaking raw syntax tokens.
 */
fun formatInlineMarkdown(raw: String): AnnotatedString = buildAnnotatedString {
    val tokenRegex = Regex("(`[^`\\n]+`|\\*\\*[^*\\n]+\\*\\*|(?<!\\*)\\*(?!\\s)[^*\\n]+(?<!\\s)\\*(?!\\*)|\\[([^\\]\\n]+)\\]\\(([^)\\s]+)\\))")
    val headingRegex = Regex("^(#{1,6})\\s+(.*)$")
    val bulletRegex = Regex("^([-*])\\s+(.*)$")
    val quoteRegex = Regex("^>\\s?(.*)$")
    val lines = raw.split('\n')

    lines.forEachIndexed { lineIdx, rawLine ->
        val trimmedStart = rawLine.trimStart()
        val headingMatch = headingRegex.matchEntire(trimmedStart)
        val bulletMatch = if (headingMatch == null) bulletRegex.matchEntire(trimmedStart) else null
        val quoteMatch = if (headingMatch == null && bulletMatch == null) quoteRegex.matchEntire(trimmedStart) else null

        val isHeading = headingMatch != null
        val headingLevel = headingMatch?.groupValues?.get(1)?.length ?: 0
        val isQuote = quoteMatch != null
        val contentLine = when {
            headingMatch != null -> headingMatch.groupValues[2]
            bulletMatch != null -> {
                val start = length
                append("•  ")
                addStyle(SpanStyle(color = VeloRose, fontWeight = FontWeight.Bold), start, length)
                bulletMatch.groupValues[2]
            }
            quoteMatch != null -> {
                val start = length
                append("│ ")
                addStyle(SpanStyle(color = VeloRose, fontWeight = FontWeight.Bold), start, length)
                quoteMatch.groupValues[1]
            }
            else -> rawLine
        }

        val baseStyle = when {
            isHeading && headingLevel <= 2 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, color = FrostWhite)
            isHeading -> SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, color = FrostWhite)
            isQuote -> SpanStyle(fontStyle = FontStyle.Italic, color = VeloTextSecondary)
            else -> null
        }

        var cursor = 0
        tokenRegex.findAll(contentLine).forEach { match ->
            if (match.range.first > cursor) {
                val plain = contentLine.substring(cursor, match.range.first)
                val start = length
                append(plain)
                if (baseStyle != null) addStyle(baseStyle, start, length)
            }
            val token = match.value
            when {
                token.startsWith('`') && token.endsWith('`') && token.length >= 2 -> {
                    val inner = token.substring(1, token.length - 1)
                    val start = length
                    append(inner)
                    addStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.5.sp,
                            color = FrostWhite,
                            background = Color(0xFF272932)
                        ),
                        start,
                        length
                    )
                }
                token.startsWith("**") && token.endsWith("**") && token.length >= 4 -> {
                    val inner = token.substring(2, token.length - 2)
                    val start = length
                    append(inner)
                    addStyle(
                        SpanStyle(fontWeight = FontWeight.SemiBold, color = FrostWhite),
                        start,
                        length
                    )
                }
                token.startsWith('*') && token.endsWith('*') && token.length >= 3 -> {
                    val inner = token.substring(1, token.length - 1)
                    val start = length
                    append(inner)
                    addStyle(
                        SpanStyle(fontStyle = FontStyle.Italic, color = FrostWhite.copy(alpha = 0.92f)),
                        start,
                        length
                    )
                }
                token.startsWith('[') && match.groupValues.size >= 4 -> {
                    val label = match.groupValues[2]
                    val start = length
                    append(label)
                    addStyle(
                        SpanStyle(color = VeloCobalt, textDecoration = TextDecoration.Underline),
                        start,
                        length
                    )
                }
                else -> append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < contentLine.length) {
            val tail = contentLine.substring(cursor)
            val start = length
            append(tail)
            if (baseStyle != null) addStyle(baseStyle, start, length)
        }
        if (lineIdx < lines.lastIndex) append('\n')
    }
}

private fun isRenderableSceneBlock(language: String, code: String): Boolean {
    val lang = language.lowercase()
    val isWebOrJs = lang in setOf("html", "htm", "js", "javascript", "mjs", "threejs", "ts", "canvas")
    if (!isWebOrJs) return false
    return code.contains("THREE.", ignoreCase = false) ||
        code.contains("WebGLRenderer", ignoreCase = true) ||
        code.contains("<canvas", ignoreCase = true) ||
        code.contains("getContext('2d')", ignoreCase = true) ||
        code.contains("getContext(\"2d\")", ignoreCase = true) ||
        code.contains("getContext('webgl", ignoreCase = true) ||
        code.contains("getContext(\"webgl", ignoreCase = true) ||
        code.contains("renderFrame", ignoreCase = true)
}

@Composable
fun SyntaxCodeCard(
    language: String,
    code: String,
    onApplyCode: ((String) -> Unit)? = null,
    onRunCode: ((String) -> Unit)? = null,
    onRenderVideo: ((code: String, language: String) -> Unit)? = null
) {
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var copied by remember(code) { mutableStateOf(false) }
    val isShell = remember(language) { isShellLanguage(language) }
    val isRenderable = remember(language, code) { isRenderableSceneBlock(language, code) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF121318))
            .border(1.dp, SpecularBorderBrush, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1D1E24))
                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Code,
                contentDescription = null,
                tint = VeloTextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = language.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp
                ),
                color = VeloTextSecondary,
                modifier = Modifier.weight(1f)
            )
            if (isRenderable && onRenderVideo != null) {
                TextButton(
                    onClick = { onRenderVideo(code, language) },
                    modifier = Modifier.testTag("render_video_code_button")
                ) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = VeloRose,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text("Render MP4", color = VeloRose, style = MaterialTheme.typography.labelMedium)
                }
            } else if (isShell && onRunCode != null) {
                TextButton(
                    onClick = { onRunCode(code) },
                    modifier = Modifier.testTag("run_code_button")
                ) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = FrostWhite,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Run", color = FrostWhite, style = MaterialTheme.typography.labelMedium)
                }
            } else if (onApplyCode != null) {
                TextButton(
                    onClick = { onApplyCode(code) },
                    modifier = Modifier.testTag("apply_code_button")
                ) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = FrostWhite,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Apply", color = FrostWhite, style = MaterialTheme.typography.labelMedium)
                }
            }
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    clipboard.setText(AnnotatedString(code))
                    copied = true
                    scope.launch {
                        delay(1500L)
                        copied = false
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("copy_code_button")
            ) {
                Icon(
                    if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = if (copied) stringResource(R.string.cd_copied) else stringResource(R.string.cd_copy),
                    tint = if (copied) VeloEmerald else VeloTextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                text = highlightCode(code, language),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(VeloSurfaceHigh)
                .border(1.dp, SpecularBorderBrush, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = FrostWhite.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = FrostWhite)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = VeloTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun EditorialSectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.6.sp
        ),
        color = VeloTextMuted,
        modifier = modifier
    )
}
