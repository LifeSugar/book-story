// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.reader

import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.Constraints
import kotlin.math.floor

private val words = Regex("""\p{L}+""")

internal fun AnnotatedString.readingEmphasis(weight: FontWeight?): AnnotatedString {
    if (weight == null) return this
    // Keep all whitespace and the original character offsets for selection.
    return buildAnnotatedString {
        append(this@readingEmphasis)
        words.findAll(this@readingEmphasis.text).forEach { word ->
            addStyle(SpanStyle(fontWeight = weight), word.range.first,
                word.range.first + (word.value.length + 1) / 2)
        }
    }
}

// On some Android builds the native justified drawing includes expanded spaces
// but the selection path and the handle positions use the natural advances.
// Make the extra width part of each space's metrics, so a single layout serves
// drawing, hit testing, highlighting and handles without adding characters.
internal fun TextMeasurer.readerLayout(
    text: AnnotatedString, style: TextStyle, width: Int
): TextLayoutResult {
    val constraints = Constraints.fixedWidth(width)
    if (style.textAlign != TextAlign.Justify || ' ' !in text.text)
        return measure(text, style, constraints = constraints)
    val plain = style.copy(textAlign = TextAlign.Start, lineBreak = LineBreak.Simple)
    val native = measure(text, style, constraints = constraints)
    return spaceLines(text, width, plain, native) ?: run {
        val simple = measure(text, plain, constraints = constraints)
        spaceLines(text, width, plain, simple) ?: simple
    }
}

private fun TextMeasurer.spaceLines(
    text: AnnotatedString, width: Int, plain: TextStyle, natural: TextLayoutResult
): TextLayoutResult? {
    val constraints = Constraints.fixedWidth(width)
    if (natural.lineCount < 2) return natural
    val out = AnnotatedString.Builder(text)
    var changed = false
    for (line in 0 until natural.lineCount - 1) {
        val start = natural.getLineStart(line)
        val end = natural.getLineEnd(line, visibleEnd = true)
        val next = natural.getLineStart(line + 1)
        if (end <= start || text[next - 1] == '\n' || natural.getParagraphDirection(start) != ResolvedTextDirection.Ltr)
            continue
        val remaining = width - natural.getHorizontalPosition(end, usePrimaryDirection = true)
        if (kotlin.math.abs(remaining) < .1f) continue
        var firstSpace = -1
        var spaces = 0
        for (i in start until end) if (text[i] == ' ') {
            if (spaces == 0) firstSpace = i
            spaces++
        }
        if (spaces == 0) continue
        val gap = floor(remaining / spaces)
        if (gap == 0f) continue
        val spaceWidth = natural.getBoundingBox(firstSpace).width
        if (spaceWidth < 1f) continue
        // Paragraph breaking can also fit a line by tightening its spaces.
        // Allow a pixel of rounding in the direction that keeps the line inside the page.
        val divisor = if (gap > 0) spaceWidth + 1f else spaceWidth
        val scale = (1f + gap / divisor).coerceAtLeast(.1f)
        val stretch = SpanStyle(textGeometricTransform = TextGeometricTransform(scaleX = scale))
        for (i in firstSpace until end) if (text[i] == ' ') out.addStyle(stretch, i, i + 1)
        changed = true
    }
    if (!changed) return natural
    val expanded = measure(out.toAnnotatedString(), plain, constraints = constraints)

    // Mixed fonts can change rounded advances. Never let added spacing rewrap a paragraph.
    if (expanded.lineCount != natural.lineCount ||
        (1 until natural.lineCount).any { expanded.getLineStart(it) != natural.getLineStart(it) }) return null
    return expanded
}
