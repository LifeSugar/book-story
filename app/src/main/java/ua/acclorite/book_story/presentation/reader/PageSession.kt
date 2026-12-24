// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.presentation.reader

import androidx.compose.runtime.*
import ua.acclorite.book_story.data.paging.PageSource
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.presentation.reader.model.Checkpoint

val LocalPages = compositionLocalOf<PageSession?> { null }

data class PageTarget(val section: Int, val character: Int = 0, val fraction: Float? = null)
data class PagePosition(
    val anchor: Checkpoint, val progress: Float, val chapterProgress: Float,
    val number: Int, val count: Int
)

class PageSession(
    val source: PageSource, book: Book,
    private val save: (PagePosition) -> Unit
) {
    // Negative scrollOffset identifies a character anchor; older builds stored pixels.
    var target by mutableStateOf(
        if (book.scrollOffset < 0 && book.scrollIndex in source.sections.indices)
            PageTarget(book.scrollIndex, book.scrollOffset.inv())
        else seekTarget(book.progress)
    )
        private set
    var position by mutableStateOf<PagePosition?>(null)
        private set
    private var previous: PageTarget? = null
    private var next: PageTarget? = null
    internal var ready by mutableStateOf(false)
        private set
    internal var motion = 0
        private set
    private var returnTo: PageTarget? = null
    fun go(to: PageTarget) {
        if (target != to) {
            ready = false
            motion = 0
            returnTo = null
            target = to
        }
    }
    fun turn(forward: Boolean): Boolean {
        val direction = if (forward) 1 else -1
        if (!ready) {
            // A reverse gesture can cancel a section load before its first frame.
            val origin = returnTo ?: return false
            if (motion == direction) return false
            go(origin)
            return true
        }
        val to = (if (forward) next else previous) ?: return false
        val origin = target
        go(to)
        motion = direction
        returnTo = origin
        return true
    }
    private fun seekTarget(progress: Float): PageTarget {
        val i = source.sectionAt(progress)
        return PageTarget(i, fraction = source.within(i, progress))
    }
    fun seek(progress: Float) = go(seekTarget(progress))
    fun commit(request: PageTarget, starts: List<Int>, page: Int, length: Int) {
        if (request != target) return
        val i = request.section
        previous = when {
            page > 0 -> PageTarget(i, starts[page - 1])
            i > 0 -> PageTarget(i - 1, Int.MAX_VALUE)
            else -> null
        }
        next = when {
            page < starts.lastIndex -> PageTarget(i, starts[page + 1])
            i < source.sections.lastIndex -> PageTarget(i + 1)
            else -> null
        }
        ready = true
        returnTo = null
        val fraction = if (page == starts.lastIndex) 1f else starts[page].toFloat() / length.coerceAtLeast(1)
        val pos = PagePosition(
            Checkpoint(i, starts[page]), source.progress(i, fraction),
            source.progress(i, fraction, true), page + 1, starts.size
        )
        if (position != pos) {
            position = pos
            save(pos)
        }
    }
}
