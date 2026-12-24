// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.data.parser.txt

internal object TxtHeadings {
    private val heading = Regex(
        """(?:第\s*[0-9０-９零〇一二三四五六七八九十百千万萬两兩壹贰叁]+?\s*[章回节節卷部篇集]|序章|序言|楔子|尾声|尾聲|后记|後記|终章|終章|番外|(?:chapter|part|book)\s+(?:\d+|[ivxlcdm]+))(?:(?:[\s　:：、.．—\-]+).*)?""",
        RegexOption.IGNORE_CASE
    )
    private val compact = Regex("""第[0-9０-９零〇一二三四五六七八九十百千万萬两兩]+[章节節卷][\u3400-\u9fff]{1,16}""")
    private val markdown = Regex("""#{1,6}\s+(.+)""")

    fun title(line: String): String? {
        if (line.length !in 1..64) return null
        markdown.matchEntire(line)?.let { return it.groupValues[1].trim() }
        return line.takeIf { (heading.matches(it) || compact.matches(it)) && it.last() !in "，。！？；" }
    }
}
