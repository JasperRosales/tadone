package com.tadone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** Renders the small Markdown subset Tadone writes and Gemini replies with: headings, lists, quotes, code, bold, italic. */
@Composable
fun MarkdownText(md: String, modifier: Modifier = Modifier, color: Color = Tone.ink, base: TextStyle = MaterialTheme.typography.bodyMedium) {
    val type = MaterialTheme.typography
    Column(modifier) {
        var code: StringBuilder? = null
        var gap = false
        md.lines().forEach { raw ->
            val line = raw.trimEnd()
            if (line.trimStart().startsWith("```")) {
                if (code == null) code = StringBuilder() else { CodeBlock(code.toString().trimEnd()); code = null }
                return@forEach
            }
            code?.let { it.appendLine(line); return@forEach }
            val t = line.trim()
            if (t.startsWith("<!--")) return@forEach
            if (t.isEmpty()) { gap = true; return@forEach }
            if (gap) { Spacer(Modifier.height(8.dp)); gap = false }
            val indent = (line.length - line.trimStart().length) / 2
            when {
                t.startsWith("### ") -> Text(mdInline(t.drop(4), color), style = type.titleSmall, color = color, modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))
                t.startsWith("## ") -> Text(mdInline(t.drop(3), color), style = type.titleLarge, color = color, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                t.startsWith("# ") -> Text(mdInline(t.drop(2), color), style = type.headlineSmall, color = color, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                t.startsWith("> ") -> Row(Modifier.padding(vertical = 2.dp).height(IntrinsicSize.Min)) {
                    Box(Modifier.width(3.dp).fillMaxHeight().background(Tone.now, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(10.dp))
                    Text(mdInline(t.drop(2), color), style = base, color = Tone.inkSoft)
                }
                Regex("^[-*•]\\s+(\\[[ xX]]\\s+)?").containsMatchIn(t) -> {
                    val m = Regex("^[-*•]\\s+(\\[[ xX]]\\s+)?").find(t)!!
                    val box = m.groupValues[1].trim()
                    ListRow(indent, if (box.isEmpty()) "•" else if (box.contains('x', true)) "☑" else "☐", mdInline(t.substring(m.range.last + 1), color), base, color)
                }
                Regex("^\\d+[.)]\\s+").containsMatchIn(t) -> {
                    val m = Regex("^(\\d+)[.)]\\s+").find(t)!!
                    ListRow(indent, "${m.groupValues[1]}.", mdInline(t.substring(m.range.last + 1), color), base, color)
                }
                else -> Text(mdInline(t, color), style = base, color = color, modifier = Modifier.padding(vertical = 1.dp))
            }
        }
        code?.let { CodeBlock(it.toString().trimEnd()) }
    }
}

@Composable
private fun ListRow(indent: Int, marker: String, text: AnnotatedString, base: TextStyle, color: Color) {
    Row(Modifier.padding(start = (indent * 16).dp, top = 1.dp, bottom = 1.dp)) {
        Box(Modifier.width(22.dp), contentAlignment = Alignment.TopStart) {
            Text(marker, style = base, color = if (marker == "•") Tone.now else Tone.inkSoft, fontWeight = FontWeight.SemiBold)
        }
        Text(text, style = base, color = color)
    }
}

@Composable
private fun CodeBlock(code: String) {
    Text(code, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = Tone.ink,
        modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth().well(10.dp).padding(10.dp))
}

/** **bold**, *italic* / _italic_ and `code` inside a line. */
fun mdInline(text: String, color: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) && text.indexOf("**", i + 2) > i + 2 -> {
                val end = text.indexOf("**", i + 2)
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(text.substring(i + 2, end)) }; i = end + 2
            }
            text[i] == '`' && text.indexOf('`', i + 1) > i + 1 -> {
                val end = text.indexOf('`', i + 1)
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Tone.sunk, color = color)) { append(text.substring(i + 1, end)) }; i = end + 1
            }
            (text[i] == '*' || text[i] == '_') && (i == 0 || text[i - 1] == ' ') && text.indexOf(text[i], i + 1) > i + 1 -> {
                val end = text.indexOf(text[i], i + 1)
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(text.substring(i + 1, end)) }; i = end + 1
            }
            else -> { append(text[i]); i++ }
        }
    }
}
