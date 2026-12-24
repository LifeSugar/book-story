// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.widget

import java.text.BreakIterator
import java.util.Locale

/** Look for intact sentences in a bounded section, excluding front matter and navigation. */
internal object Excerpt {
    private val boilerplate = Regex(
        """(?i)project\s+gutenberg|copyright|e-?book\s*(no\.?|#|of)|https?://|www\.|@|all rights reserved|licen[cs]e|table of contents|版权所有|版權所有|电子书|電子書|[.·_]{4}|\d{5}"""
    )
    private val space = Regex("""\s+""")
    private val ends = ".!?。！？"
    private val quotes = "”’」』\"'）)]》"
    private val abbreviations = Regex("""(?i)\b(mr|mrs|dr|ms|st|prof|sr|jr|etc|vol|fig|no|[a-z])\.$""")
    fun title(raw: String) = raw.replace("《", "").replace("》", "").trim()

    fun isCjk(ch: Char) = ch in '\u3400'..'\u9fff' || ch in '\u3000'..'\u30ff' ||
        ch in '\uff01'..'\uff60' || ch in '\uf900'..'\ufaff'

    // A sentence from the middle or end of a longer speech can have only one quote mark.
    // Prefer a different sentence so the widget keeps the exact source punctuation.
    private fun balanced(line: String): Boolean {
        if (line.count { it == '"' } % 2 != 0) return false
        for ((left, right) in listOf('“' to '”', '「' to '」', '『' to '』', '(' to ')', '（' to '）')) {
            var depth = 0
            for (ch in line) {
                if (ch == left) depth++
                if (ch == right && --depth < 0) return false
            }
            if (depth != 0) return false
        }
        return true
    }

    fun sentences(paragraph: String): List<String> {
        val normalized = paragraph.take(6000).replace(space, " ").trim()
        // Wrapped CJK lines in older EPUBs can leave a gap in the middle of a word.
        val text = normalized.filterIndexed { i, ch ->
            ch != ' ' || i == 0 || i == normalized.lastIndex ||
                !isCjk(normalized[i - 1]) || !isCjk(normalized[i + 1])
        }
        if (text.length < 10) return emptyList()
        val boundaries = BreakIterator.getSentenceInstance(Locale.US)
        boundaries.setText(text)
        val result = ArrayList<String>()
        var start = boundaries.first()
        var stop = boundaries.next()
        while (stop != BreakIterator.DONE) {
            val sentence = text.substring(start, stop).trim()
            if (!abbreviations.containsMatchIn(sentence)) {
                start = stop
                val core = sentence.trimEnd { it in quotes }
                val cjk = sentence.count(::isCjk)
                val valid = if (cjk >= 5) sentence.length in 11..55 && cjk >= 9
                    else sentence.length in 26..136 && sentence.count { it == ' ' } >= 4
                if (valid && balanced(sentence) && core.lastOrNull()?.let { it in ends } == true &&
                    !boilerplate.containsMatchIn(sentence) && sentence.count(Char::isDigit) <= 5 &&
                    sentence.count(Char::isLetter) * 2 >= sentence.length &&
                    !sentence.startsWith("Chapter ", true) && !sentence.startsWith("Contents", true)
                ) result.add(sentence)
            }
            stop = boundaries.next()
        }
        return result
    }
}
