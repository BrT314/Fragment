package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CharcoalPrimary

/**
 * Native LaTeX rendering for the note reading mode.
 *
 * The app is a Compose app with a hand-written Markdown parser, so there is no
 * JavaScript runtime to host KaTeX. This file covers the subset AI answers
 * actually use - fractions, superscripts / subscripts, square roots, Greek
 * letters and the common operator/arrow symbols - and renders it with Compose
 * text, which keeps the warm paper look and needs no downloaded assets.
 */

private sealed interface MathNode {
    data class Text(val value: String, val upright: Boolean) : MathNode
    object Space : MathNode
    data class Row(val children: List<MathNode>) : MathNode
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode
    data class Superscript(val base: MathNode, val exponent: MathNode) : MathNode
    data class Subscript(val base: MathNode, val index: MathNode) : MathNode
    data class Sqrt(val content: MathNode) : MathNode
}

private val greekLetters = mapOf(
    "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "epsilon" to "ε",
    "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η", "theta" to "θ", "vartheta" to "ϑ",
    "iota" to "ι", "kappa" to "κ", "lambda" to "λ", "mu" to "μ", "nu" to "ν",
    "xi" to "ξ", "pi" to "π", "varpi" to "ϖ", "rho" to "ρ", "sigma" to "σ",
    "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ", "phi" to "φ", "varphi" to "φ",
    "chi" to "χ", "psi" to "ψ", "omega" to "ω", "Gamma" to "Γ", "Delta" to "Δ",
    "Theta" to "Θ", "Lambda" to "Λ", "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ",
    "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω"
)

private val mathSymbols = mapOf(
    "partial" to "∂", "nabla" to "∇", "infty" to "∞", "cdot" to "·", "times" to "×",
    "div" to "÷", "pm" to "±", "mp" to "∓", "leq" to "≤", "le" to "≤", "geq" to "≥",
    "ge" to "≥", "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
    "sim" to "∼", "propto" to "∝", "to" to "→", "rightarrow" to "→", "leftarrow" to "←",
    "Rightarrow" to "⇒", "Leftarrow" to "⇐", "leftrightarrow" to "↔", "Leftrightarrow" to "⇔",
    "mapsto" to "↦", "implies" to "⇒", "sum" to "∑", "prod" to "∏", "int" to "∫",
    "iint" to "∬", "oint" to "∮", "forall" to "∀", "exists" to "∃", "in" to "∈",
    "notin" to "∉", "subset" to "⊂", "subseteq" to "⊆", "cup" to "∪", "cap" to "∩",
    "emptyset" to "∅", "angle" to "∠", "perp" to "⊥", "parallel" to "∥", "degree" to "°",
    "prime" to "′", "ldots" to "…", "dots" to "…", "cdots" to "⋯"
)

private fun symbolFor(name: String): String =
    greekLetters[name] ?: mathSymbols[name] ?: name

private class LatexParser(private val source: String) {
    private var pos = 0

    fun parse(): MathNode = MathNode.Row(parseList())

    private fun parseList(): List<MathNode> {
        val items = mutableListOf<MathNode>()
        while (pos < source.length && source[pos] != '}') {
            when {
                source[pos] == '\\' -> items += parseCommand()
                source[pos] == '{' -> {
                    pos++
                    items += MathNode.Row(parseList())
                    if (pos < source.length && source[pos] == '}') pos++
                }
                source[pos] == '^' || source[pos] == '_' -> {
                    val script = source[pos]
                    pos++
                    val argument = parseArgument()
                    val base = if (items.isEmpty()) MathNode.Text("", true) else items.removeAt(items.lastIndex)
                    items += if (script == '^') {
                        MathNode.Superscript(base, argument)
                    } else {
                        MathNode.Subscript(base, argument)
                    }
                }
                source[pos] == '~' -> {
                    pos++
                    if (items.lastOrNull() !is MathNode.Space) items += MathNode.Space
                }
                source[pos].isWhitespace() -> {
                    pos++
                    if (items.isNotEmpty() && items.lastOrNull() !is MathNode.Space) items += MathNode.Space
                }
                else -> items += parseAtom()
            }
        }
        return items
    }

    private fun parseAtom(): MathNode {
        val c = source[pos]
        return when {
            c.isLetter() -> {
                val start = pos
                while (pos < source.length && source[pos].isLetter()) pos++
                MathNode.Text(source.substring(start, pos), false)
            }
            c.isDigit() -> {
                val start = pos
                while (pos < source.length && (source[pos].isDigit() || source[pos] == '.')) pos++
                MathNode.Text(source.substring(start, pos), true)
            }
            else -> {
                pos++
                MathNode.Text(if (c == '-') "−" else c.toString(), true)
            }
        }
    }

    private fun parseCommand(): MathNode {
        pos++ // the backslash
        if (pos >= source.length) return MathNode.Text("", true)
        if (!source[pos].isLetter()) {
            val escaped = source[pos]
            pos++
            val value = when (escaped) {
                '{' -> "{"
                '}' -> "}"
                '&' -> " "
                '\\' -> " "
                else -> escaped.toString()
            }
            return MathNode.Text(value, true)
        }
        val start = pos
        while (pos < source.length && source[pos].isLetter()) pos++
        val name = source.substring(start, pos)
        return when (name) {
            "frac", "dfrac", "tfrac" -> MathNode.Fraction(parseArgument(), parseArgument())
            "sqrt" -> MathNode.Sqrt(parseArgument())
            "text", "textrm", "mathrm", "mathbf", "operatorname", "mbox" ->
                MathNode.Text(readRawArgument(), true)
            "left", "right" -> MathNode.Text(readDelimiter(), true)
            "quad" -> MathNode.Text("\u2003", true)
            "qquad" -> MathNode.Text("\u2003\u2003", true)
            else -> MathNode.Text(symbolFor(name), true)
        }
    }

    private fun parseArgument(): MathNode {
        while (pos < source.length && source[pos] == ' ') pos++
        if (pos >= source.length) return MathNode.Text("", true)
        return when {
            source[pos] == '{' -> {
                pos++
                val inner = MathNode.Row(parseList())
                if (pos < source.length && source[pos] == '}') pos++
                inner
            }
            source[pos] == '\\' -> parseCommand()
            else -> {
                val c = source[pos]
                pos++
                MathNode.Text(if (c == '-') "−" else c.toString(), true)
            }
        }
    }

    private fun readRawArgument(): String {
        while (pos < source.length && source[pos] == ' ') pos++
        if (pos >= source.length) return ""
        if (source[pos] != '{') {
            val c = source[pos]
            pos++
            return c.toString()
        }
        pos++
        var depth = 1
        val out = StringBuilder()
        while (pos < source.length) {
            val c = source[pos]
            when {
                c == '\\' && pos + 1 < source.length -> {
                    out.append(source[pos + 1])
                    pos += 2
                }
                c == '{' -> { depth++; out.append(c); pos++ }
                c == '}' -> {
                    depth--
                    pos++
                    if (depth == 0) break
                    out.append(c)
                }
                else -> { out.append(c); pos++ }
            }
        }
        return out.toString()
    }

    private fun readDelimiter(): String {
        while (pos < source.length && source[pos] == ' ') pos++
        if (pos >= source.length) return ""
        if (source[pos] == '\\') {
            pos++
            if (pos >= source.length) return ""
            val c = source[pos]
            pos++
            return when (c) {
                '{' -> "{"
                '}' -> "}"
                '|' -> "‖"
                else -> c.toString()
            }
        }
        val c = source[pos]
        pos++
        return if (c == '.') "" else c.toString()
    }
}

private fun MathNode.plainText(): String = when (this) {
    is MathNode.Text -> value
    MathNode.Space -> " "
    is MathNode.Row -> children.joinToString("") { it.plainText() }
    is MathNode.Fraction -> "${numerator.plainText()}/${denominator.plainText()}"
    is MathNode.Superscript -> base.plainText() + exponent.plainText()
    is MathNode.Subscript -> base.plainText() + index.plainText()
    is MathNode.Sqrt -> "√${content.plainText()}"
}

/** Flattens a math tree into one line, used for inline formulas in prose. */
internal fun mathAnnotated(latex: String, scriptSize: TextUnit = 11.sp): AnnotatedString =
    buildAnnotatedString {
        appendMathNode(LatexParser(latex).parse(), scriptSize)
    }

private fun AnnotatedString.Builder.appendMathNode(node: MathNode, scriptSize: TextUnit) {
    when (node) {
        is MathNode.Text -> append(node.value)
        MathNode.Space -> append(" ")
        is MathNode.Row -> node.children.forEach { appendMathNode(it, scriptSize) }
        is MathNode.Fraction -> {
            val numerator = node.numerator.plainText()
            val denominator = node.denominator.plainText()
            if (numerator.length > 1 && (numerator.contains(' ') || numerator.contains('+'))) {
                append("($numerator)")
            } else {
                append(numerator)
            }
            append("/")
            if (denominator.length > 1 && (denominator.contains(' ') || denominator.contains('+'))) {
                append("($denominator)")
            } else {
                append(denominator)
            }
        }
        is MathNode.Superscript -> {
            appendMathNode(node.base, scriptSize)
            withStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = scriptSize)) {
                append(node.exponent.plainText())
            }
        }
        is MathNode.Subscript -> {
            appendMathNode(node.base, scriptSize)
            withStyle(SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = scriptSize)) {
                append(node.index.plainText())
            }
        }
        is MathNode.Sqrt -> {
            append("√(")
            appendMathNode(node.content, scriptSize)
            append(")")
        }
    }
}

/** Display formula: stacked fractions, scripts and roots, scrollable when wide. */
@Composable
fun MathBlockView(latex: String, modifier: Modifier = Modifier) {
    val node = remember(latex) { LatexParser(latex).parse() }
    val horizontal = rememberScrollState()
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .horizontalScroll(horizontal)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MathNodeView(node, 18.sp)
        }
    }
}

@Composable
private fun MathNodeView(node: MathNode, size: TextUnit) {
    when (node) {
        is MathNode.Text -> Text(
            text = node.value,
            fontSize = size,
            lineHeight = size * 1.15f,
            fontFamily = FontFamily.Serif,
            fontStyle = if (node.upright) FontStyle.Normal else FontStyle.Italic,
            color = CharcoalPrimary
        )
        MathNode.Space -> Spacer(modifier = Modifier.width((size.value * 0.28f).dp))
        is MathNode.Row -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            node.children.forEach { MathNodeView(it, size) }
        }
        is MathNode.Fraction -> MathFractionView(node, size)
        is MathNode.Superscript -> Row(verticalAlignment = Alignment.Top) {
            MathNodeView(node.base, size)
            Box(modifier = Modifier.offset(y = (size.value * -0.30f).dp)) {
                MathNodeView(node.exponent, size * 0.72f)
            }
        }
        is MathNode.Subscript -> Row(verticalAlignment = Alignment.Top) {
            MathNodeView(node.base, size)
            Box(modifier = Modifier.offset(y = (size.value * 0.35f).dp)) {
                MathNodeView(node.index, size * 0.72f)
            }
        }
        is MathNode.Sqrt -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "√",
                fontSize = size * 1.15f,
                fontFamily = FontFamily.Serif,
                color = CharcoalPrimary
            )
            MathNodeView(node.content, size)
        }
    }
}

@Composable
private fun MathFractionView(node: MathNode.Fraction, size: TextUnit) {
    Column(
        modifier = Modifier.width(IntrinsicSize.Max),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MathNodeView(node.numerator, size)
        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
            thickness = 0.9.dp,
            color = CharcoalPrimary
        )
        MathNodeView(node.denominator, size)
    }
}

/**
 * Inline formula source that a Markdown paragraph may contain, or null when the
 * dollar sign is currency rather than math ("$10", "$5 and $20").
 */
internal fun matchInlineMath(text: String, start: Int): Pair<String, Int>? {
    if (text.startsWith("\\(", start)) {
        val end = text.indexOf("\\)", start + 2)
        if (end > start + 2) return text.substring(start + 2, end) to end + 2
        return null
    }
    if (text.startsWith("$$", start)) {
        val end = text.indexOf("$$", start + 2)
        if (end > start + 2) return text.substring(start + 2, end) to end + 2
        return null
    }
    if (text[start] != '$') return null
    if (start > 0 && text[start - 1] == '\\') return null
    if (start + 1 >= text.length || text[start + 1].isWhitespace()) return null
    var cursor = start + 1
    while (cursor < text.length && text[cursor] != '$' && text[cursor] != '\n') {
        if (text[cursor] == '\\') cursor++
        cursor++
    }
    if (cursor >= text.length || text[cursor] != '$') return null
    if (cursor == start + 1 || text[cursor - 1].isWhitespace()) return null
    if (cursor + 1 < text.length && text[cursor + 1].isDigit()) return null
    val body = text.substring(start + 1, cursor)
    // Currency and prose guard: "$10", "$10, $20" and "$价格$" stay plain text.
    if (body.matches(Regex("""^[\d.,\s]+$"""))) return null
    val hasMathSignal = body.any { c ->
        c == '\\' || c == '^' || c == '_' || c == '{' || c == '}' || c == '=' ||
            c in "+-−*/()<>·×÷±≈≠≤≥→←∞∑∫∂∇√" ||
            c in 'a'..'z' || c in 'A'..'Z'
    }
    if (!hasMathSignal) return null
    return body to cursor + 1
}
