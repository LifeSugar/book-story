// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.reader

internal data class PageSlice(
    val item: Int, val start: Int, val end: Int,
    val y: Int, val clipTop: Int, val height: Int
)

// Every source line belongs to exactly one page. Only paragraph boundaries get spacing.
internal class PageBreaks(private val height: Int) {
    val pages = mutableListOf(mutableListOf<PageSlice>())
    private var y = 0

    fun add(
        item: Int, start: Int, end: Int, top: Int, bottom: Int,
        gap: Int, keep: Int = 0
    ) {
        val h = (bottom - top).coerceAtLeast(1)
        var page = pages.last()
        if (page.isNotEmpty() && y + gap + h + keep > height) {
            page = mutableListOf()
            pages.add(page)
            y = 0
        }
        if (y > 0) y += gap
        val last = page.lastOrNull()
        if (last != null && last.item == item) {
            page[page.lastIndex] = last.copy(end = end, height = bottom - last.clipTop)
        } else {
            page.add(PageSlice(item, start, end, y, top, h))
        }
        y += h
    }

    val starts get() = pages.map { it.first().start }
}
