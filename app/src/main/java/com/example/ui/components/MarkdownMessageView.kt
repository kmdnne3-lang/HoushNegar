package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CodeBlockBackgroundDark
import com.example.ui.theme.CodeBlockHeaderDark
import com.example.ui.theme.CodeBlockTextDark
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay

private sealed interface MarkdownSegment {
    data class Prose(val text: String) : MarkdownSegment
    data class CodeBlock(val language: String, val code: String) : MarkdownSegment
}

@Composable
fun MarkdownMessageView(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val segments = remember(markdown) { parseMarkdownSegments(markdown) }

    SelectionContainer(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            segments.forEach { segment ->
                when (segment) {
                    is MarkdownSegment.Prose -> {
                        val annotated = rememberStyledProse(segment.text)
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    is MarkdownSegment.CodeBlock -> {
                        CodeBlockCard(
                            language = segment.language,
                            code = segment.code
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = CodeBlockBackgroundDark
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = CodeBlockHeaderDark,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = language.ifBlank { "code" }.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = LuminousTeal
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(code))
                                copied = true
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("copy_code_button")
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = "کپی کد",
                                tint = if (copied) SuccessGreen else CodeBlockTextDark,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Text(
                    text = code,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    ),
                    color = CodeBlockTextDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun rememberStyledProse(text: String): AnnotatedString {
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh
    return remember(text, primaryColor, codeBg) {
        buildAnnotatedString {
            val lines = text.lines()
            lines.forEachIndexed { idx, rawLine ->
                val trimmed = rawLine.trimStart()
                when {
                    trimmed.startsWith("### ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = primaryColor)) {
                            appendInlineFormatted(trimmed.removePrefix("### "), primaryColor, codeBg)
                        }
                    }
                    trimmed.startsWith("## ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, color = primaryColor)) {
                            appendInlineFormatted(trimmed.removePrefix("## "), primaryColor, codeBg)
                        }
                    }
                    trimmed.startsWith("# ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp, color = primaryColor)) {
                            appendInlineFormatted(trimmed.removePrefix("# "), primaryColor, codeBg)
                        }
                    }
                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryColor)) {
                            append("• ")
                        }
                        appendInlineFormatted(trimmed.drop(2), primaryColor, codeBg)
                    }
                    else -> {
                        appendInlineFormatted(rawLine, primaryColor, codeBg)
                    }
                }
                if (idx < lines.lastIndex) {
                    append("\n")
                }
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineFormatted(
    line: String,
    accent: androidx.compose.ui.graphics.Color,
    inlineCodeBg: androidx.compose.ui.graphics.Color
) {
    var i = 0
    while (i < line.length) {
        when {
            line.startsWith("**", i) -> {
                val end = line.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(line.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(line[i])
                    i++
                }
            }
            line[i] == '`' -> {
                val end = line.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            background = inlineCodeBg,
                            color = accent,
                            fontSize = 13.sp
                        )
                    ) {
                        append(" ${line.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append(line[i])
                    i++
                }
            }
            else -> {
                append(line[i])
                i++
            }
        }
    }
}

private fun parseMarkdownSegments(input: String): List<MarkdownSegment> {
    val result = mutableListOf<MarkdownSegment>()
    val regex = Regex("```([a-zA-Z0-9_+\\-#.]*)\\n?([\\s\\S]*?)```")
    var lastIndex = 0

    for (match in regex.findAll(input)) {
        if (match.range.first > lastIndex) {
            val prose = input.substring(lastIndex, match.range.first).trim()
            if (prose.isNotEmpty()) {
                result.add(MarkdownSegment.Prose(prose))
            }
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2].trimEnd()
        result.add(MarkdownSegment.CodeBlock(lang, code))
        lastIndex = match.range.last + 1
    }

    if (lastIndex < input.length) {
        val remaining = input.substring(lastIndex).trim()
        if (remaining.isNotEmpty()) {
            // Check if a code fence is currently streaming (unclosed ```)
            val openFenceIdx = remaining.indexOf("```")
            if (openFenceIdx != -1) {
                val beforeFence = remaining.substring(0, openFenceIdx).trim()
                if (beforeFence.isNotEmpty()) result.add(MarkdownSegment.Prose(beforeFence))
                val afterTicks = remaining.substring(openFenceIdx + 3)
                val newlineIdx = afterTicks.indexOf('\n')
                val lang = if (newlineIdx != -1) afterTicks.substring(0, newlineIdx).trim() else ""
                val code = if (newlineIdx != -1) afterTicks.substring(newlineIdx + 1) else afterTicks
                result.add(MarkdownSegment.CodeBlock(lang, code))
            } else {
                result.add(MarkdownSegment.Prose(remaining))
            }
        }
    }

    if (result.isEmpty() && input.isNotBlank()) {
        result.add(MarkdownSegment.Prose(input))
    }
    return result
}
