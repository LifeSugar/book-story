// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.presentation.reader

import androidx.compose.runtime.*
import ua.acclorite.book_story.core.helpers.calculateProgress
import ua.acclorite.book_story.data.paging.PageSource
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.presentation.reader.model.Checkpoint

val LocalPages = compositionLocalOf<PageSession?> { null }

data class PageTarget(val section: Int, val character: Int = 0, val fraction: Float? = null)
data class PagePosition(
    val anchor: Checkpoint, val progress: Float, val chapterProgress: Float,
    val number: Int, val count: Int
) {
    val label: String get() = "$number / $count   ·   ${progress.calculateProgress(1)}%"
}

internal enum class TurnPhase { DRAG, COMPLETE, RESTORE }

internal class PaperTurn(
    val from: PageTarget, val to: PageTarget, val forward: Boolean,
    val contact: Float, val initial: Float = 0f
) {
    // Only the draw pass observes the continuous position.
    var fraction by mutableFloatStateOf(initial)
    var phase by mutableStateOf(TurnPhase.DRAG)
}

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
    internal var curl by mutableStateOf<PaperTurn?>(null)
        private set

    fun go(to: PageTarget) {
        if (target != to) {
            ready = false
            curl = null
            target = to
        }
    }

    private fun createTurn(forward: Boolean, contact: Float): PaperTurn? {
        if (!ready) return null
        val to = (if (forward) next else previous) ?: return null
        val old = curl
        // Reversing a committed turn retraces exactly the same sheet.
        if (old != null && old.phase == TurnPhase.COMPLETE && old.forward != forward)
            return PaperTurn(target, to, forward, old.contact, 1f - old.fraction)
        if (old != null && old.phase == TurnPhase.RESTORE && old.forward == forward)
            return PaperTurn(target, to, forward, old.contact, old.fraction)
        return PaperTurn(target, to, forward, contact.coerceIn(0f, 1f))
    }

    internal fun drag(forward: Boolean, contact: Float, distance: Float) {
        if (!ready) return
        var current = curl
        if (current == null || current.phase != TurnPhase.DRAG || current.forward != forward) {
            current = createTurn(forward, contact)
            curl = current
        }
        if (current != null) current.fraction = (current.initial + distance).coerceIn(0f, 1f)
    }

    internal fun release(commit: Boolean) {
        val current = curl ?: return
        if (current.phase != TurnPhase.DRAG) return
        if (!commit) {
            current.phase = TurnPhase.RESTORE
            return
        }
        go(current.to)
        current.phase = TurnPhase.COMPLETE
        curl = current
    }

    internal fun settled(turn: PaperTurn) {
        if (curl === turn) curl = null
    }

    fun turn(forward: Boolean, contact: Float = .78f): Boolean {
        if (!ready) {
            // A reverse gesture can cancel a section load before its first frame.
            val pending = curl ?: return false
            if (pending.forward == forward) return false
            go(pending.from)
            return true
        }
        curl = createTurn(forward, contact) ?: return false
        release(true)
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
        val pos = positionAt(i, starts, page, length)
        if (position != pos) {
            position = pos
            save(pos)
        }
    }

    internal fun positionAt(i: Int, starts: List<Int>, page: Int, length: Int): PagePosition {
        val fraction = if (page == starts.lastIndex) 1f else starts[page].toFloat() / length.coerceAtLeast(1)
        return PagePosition(
            Checkpoint(i, starts[page]), source.progress(i, fraction),
            source.progress(i, fraction, true), page + 1, starts.size
        )
    }
}
