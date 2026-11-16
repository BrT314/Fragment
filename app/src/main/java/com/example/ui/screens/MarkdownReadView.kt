package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberAccentLight
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.DividerColor

/**
 * Read-only Markdown rendering used by the note editor's reading mode.
 *
 * The note itself is still stored as one raw string: this file only turns that
 * string into rich text for display, it never writes anything back. Only the
 * subset the app actually receives from AI-generated text is supported:
 * H1-H3, **bold**, *italic*, ~~strikethrough~~, `inline code`, fenced code
 * blocks, ordered / unordered lists, block quotes and horizontal rules.
 */

private val CodeBlockBackground = Color(0xFFF1EDE5)
private val InlineCodeBackground = Color(0xFFF2EEE6)

internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Bullet(val text: String, val depth: Int) : MarkdownBlock
    data class Ordered(val marker: String, val text: String, val depth: Int) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Code(val code: String, val language: String?) : MarkdownBlock
    data class Math(val latex: String) : MarkdownBlock
    object Divider : MarkdownBlock
}

private val headingRegex = Regex("""^(#{1,6})\s+(.*)$""")
private val bulletRegex = Regex("""^(\s*)[-*+]\s+(.+)$""")
private val orderedRegex = Regex("""^(\s*)(\d{1,3}[.)])\s+(.+)$""")
private val quoteRegex = Regex("""^\s*>\s?(.*)$""")
private val dividerRegex = Regex("""^\s*([-*_])\1{2,}\s*$""")

private fun indentDepth(indent: String): Int =
    (indent.replace("\t", "  ").length / 2).coerceIn(0, 3)

internal fun parseMarkdown(text: String): List<MarkdownBlock> {
    val lines = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraph = StringBuilder()

    fun flushParagraph() {
        val value = paragraph.toString().trim()
        if (value.isNotEmpty()) blocks += MarkdownBlock.Paragraph(value)
        paragraph.setLength(0)
    }

    var index = 0

    // Display math ($$ ... $$ or \[ ... \]) is lifted out of the paragraph flow
    // so it can be laid out centered with real fractions and scrollable width.
    fun readMathBlock(): String {
        val first = lines[index].trim()
        val open = if (first.startsWith("$$")) "$$" else "\\["
        val close = if (open == "$$") "$$" else "\\]"
        val rest = first.substring(open.length)
        if (rest.contains(close)) {
            index++
            return rest.substringBefore(close).trim()
        }
        val body = StringBuilder(rest.trim())
        index++
        while (index < lines.size && !lines[index].trim().contains(close)) {
            if (body.isNotEmpty()) body.append('\n')
            body.append(lines[index].trim())
            index++
        }
        if (index < lines.size) {
            val closing = lines[index].trim().substringBefore(close).trim()
            if (closing.isNotEmpty()) {
                if (body.isNotEmpty()) body.append('\n')
                body.append(closing)
            }
            index++
        }
        return body.toString().trim()
    }

    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trim()
        val heading = headingRegex.find(trimmed)
        val bullet = bulletRegex.find(line)
        val ordered = orderedRegex.find(line)
        if (trimmed.startsWith("$$") || trimmed.startsWith("\\[")) {
            flushParagraph()
            val latex = readMathBlock()
            if (latex.isNotEmpty()) blocks += MarkdownBlock.Math(latex)
            continue
        }
        when {
            // Fenced code block: keep the raw lines until the closing fence.
            trimmed.startsWith("```") -> {
                flushParagraph()
                val language = trimmed.removePrefix("```").trim().ifEmpty { null }
                val code = StringBuilder()
                index++
                while (index < lines.size && !lines[index].trim().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[index])
                    index++
                }
                if (index < lines.size) index++ // closing fence
                blocks += MarkdownBlock.Code(code.toString(), language)
            }
            trimmed.isEmpty() -> {
                flushParagraph()
                index++
            }
            dividerRegex.matches(trimmed) -> {
                flushParagraph()
                blocks += MarkdownBlock.Divider
                index++
            }
            heading != null -> {
                flushParagraph()
                blocks += MarkdownBlock.Heading(
                    level = heading.groupValues[1].length,
                    text = heading.groupValues[2].trim()
                )
                index++
            }
            quoteRegex.matches(line) -> {
                flushParagraph()
                val parts = mutableListOf<String>()
                while (index < lines.size && quoteRegex.matches(lines[index])) {
                    parts += quoteRegex.find(lines[index])!!.groupValues[1].trim()
                    index++
                }
                blocks += MarkdownBlock.Quote(parts.joinToString(" ").trim())
            }
            bullet != null -> {
                flushParagraph()
                blocks += MarkdownBlock.Bullet(
                    text = bullet.groupValues[2].trim(),
                    depth = indentDepth(bullet.groupValues[1])
                )
                index++
            }
            ordered != null -> {
                flushParagraph()
                blocks += MarkdownBlock.Ordered(
                    marker = ordered.groupValues[2],
                    text = ordered.groupValues[3].trim(),
                    depth = indentDepth(ordered.groupValues[1])
                )
                index++
            }
            else -> {
                if (paragraph.isNotEmpty()) paragraph.append('\n')
                paragraph.append(trimmed)
                index++
            }
        }
    }
    flushParagraph()
    return blocks
}

@Composable
fun MarkdownReadView(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseMarkdown(text) }
    if (blocks.isEmpty()) {
        Text(
            text = "Nothing to preview yet.",
            fontSize = 15.sp,
            lineHeight = 24.sp,
            color = CharcoalTertiary,
            modifier = modifier.fillMaxWidth().padding(vertical = 12.dp)
        )
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> 22.sp
                        2 -> 19.sp
                        else -> 17.sp
                    }
                    Text(
                        text = inlineAnnotated(block.text),
                        fontSize = size,
                        lineHeight = size * 1.3f,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (block.level == 1) 12.dp else 8.dp, bottom = 2.dp)
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = inlineAnnotated(block.text),
                        fontSize = 16.sp,
                        lineHeight = 26.sp,
                        color = CharcoalPrimary,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    )
                }

                is MarkdownBlock.Bullet -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.depth * 12).dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            text = "•",
                            fontSize = 16.sp,
                            lineHeight = 26.sp,
                            color = AmberAccent,
                            modifier = Modifier.width(18.dp)
                        )
                        Text(
                            text = inlineAnnotated(block.text),
                            fontSize = 16.sp,
                            lineHeight = 26.sp,
                            color = CharcoalPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Ordered -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.depth * 12).dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            text = block.marker,
                            fontSize = 15.sp,
                            lineHeight = 26.sp,
                            color = CharcoalSecondary,
                            modifier = Modifier.width(26.dp)
                        )
                        Text(
                            text = inlineAnnotated(block.text),
                            fontSize = 16.sp,
                            lineHeight = 26.sp,
                            color = CharcoalPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(AmberAccent.copy(alpha = 0.55f))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = inlineAnnotated(block.text),
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                            color = CharcoalSecondary,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(AmberAccentLight.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                is MarkdownBlock.Code -> {
                    val horizontal = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CodeBlockBackground)
                    ) {
                        Text(
                            text = block.code,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            fontFamily = FontFamily.Monospace,
                            color = CharcoalPrimary,
                            softWrap = false,
                            modifier = Modifier
                                .horizontalScroll(horizontal)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                is MarkdownBlock.Math -> {
                    MathBlockView(
                        latex = block.latex,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    )
                }

                MarkdownBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        thickness = 0.8.dp,
                        color = DividerColor
                    )
                }
            }
        }
    }
}

private fun inlineAnnotated(text: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) {
            appendInline(plain.toString())
            plain.setLength(0)
        }
    }

    // Math runs are taken out before inline emphasis is applied, so `_`, `*`
    // and `^` inside a formula are never mistaken for Markdown markers.
    while (cursor < text.length) {
        val math = matchInlineMath(text, cursor)
        if (math != null) {
            flushPlain()
            append(mathAnnotated(math.first, 11.sp))
            cursor = math.second
        } else {
            plain.append(text[cursor])
            cursor++
        }
    }
    flushPlain()
}

/** Small recursive scanner for the inline markers; unknown markers stay literal. */
private fun AnnotatedString.Builder.appendInline(text: String) {
    var index = 0
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) {
            append(plain.toString())
            plain.setLength(0)
        }
    }

    while (index < text.length) {
        val marker = when {
            text.startsWith("**", index) -> "**"
            text.startsWith("~~", index) -> "~~"
            text.startsWith("`", index) -> "`"
            text.startsWith("*", index) -> "*"
            else -> null
        }
        if (marker == null) {
            plain.append(text[index])
            index++
            continue
        }
        val closing = text.indexOf(marker, index + marker.length)
        if (closing < 0 || closing == index + marker.length) {
            plain.append(marker)
            index += marker.length
            continue
        }
        flushPlain()
        val inner = text.substring(index + marker.length, closing)
        when (marker) {
            "**" -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(inner) }
            "~~" -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { appendInline(inner) }
            "`" -> withStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, background = InlineCodeBackground)
            ) { append(inner) }
            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendInline(inner) }
        }
        index = closing + marker.length
    }
    flushPlain()
}

/**
 * Decides whether a paste looks like Markdown instead of plain prose.
 *
 * Requires either a fenced code block, or at least two independent structural
 * markers, so a single `*` or `#` (a password, a footnote, `2 * 3`) never flips
 * the editor into reading mode.
 */
internal object MarkdownPasteDetector {
    private val heading = Regex("""(?m)^#{1,6}\s+\S""")
    private val bold = Regex("""\*\*[^*\n]+\*\*""")
    private val bulletList = Regex("""(?m)^\s*[-*+]\s+\S""")
    private val orderedList = Regex("""(?m)^\s*\d{1,3}[.)]\s+\S""")
    private val quote = Regex("""(?m)^>\s+\S""")
    private val link = Regex("""\[[^\]\n]+\]\([^)\n]+\)""")
    private val inlineCode = Regex("""`[^`\n]+`""")
    private val displayMath = Regex("""\$\$[\s\S]+?\$\$""")
    private val bracketMath = Regex("""\\\[[\s\S]+?\\\]""")
    private val parenMath = Regex("""\\\([\s\S]+?\\\)""")
    private val inlineMathCommand = Regex("""(?<!\\)\$[^$\n]*\\[A-Za-z]+[^$\n]*\$""")

    fun looksLikeMarkdownInsertion(previous: String, updated: String): Boolean {
        if (updated.length - previous.length < MIN_INSERTION) return false
        return looksLikeMarkdown(insertedText(previous, updated))
    }

    fun looksLikeMarkdown(text: String): Boolean {
        val candidate = text.trim()
        if (candidate.length < MIN_INSERTION) return false
        if (candidate.contains("```")) return true
        // Display math is unambiguous: a pasted $$...$$ or \[...\] block is enough.
        if (displayMath.containsMatchIn(candidate) || bracketMath.containsMatchIn(candidate)) return true
        var markers = 0
        if (heading.containsMatchIn(candidate)) markers++
        if (bold.containsMatchIn(candidate)) markers++
        if (bulletList.containsMatchIn(candidate) || orderedList.containsMatchIn(candidate)) markers++
        if (quote.containsMatchIn(candidate)) markers++
        if (link.containsMatchIn(candidate)) markers++
        if (inlineCode.containsMatchIn(candidate)) markers++
        if (parenMath.containsMatchIn(candidate) || inlineMathCommand.containsMatchIn(candidate)) markers++
        return markers >= 2
    }

    /** Text added by one edit: everything outside the common prefix / suffix. */
    private fun insertedText(previous: String, updated: String): String {
        var prefix = 0
        val maxPrefix = minOf(previous.length, updated.length)
        while (prefix < maxPrefix && previous[prefix] == updated[prefix]) prefix++
        var suffix = 0
        val maxSuffix = minOf(previous.length - prefix, updated.length - prefix)
        while (suffix < maxSuffix &&
            previous[previous.length - 1 - suffix] == updated[updated.length - 1 - suffix]
        ) {
            suffix++
        }
        val end = updated.length - suffix
        return if (end <= prefix) "" else updated.substring(prefix, end)
    }

    private const val MIN_INSERTION = 12
}
