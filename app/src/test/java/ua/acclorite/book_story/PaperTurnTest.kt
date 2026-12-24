// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.data.paging.PageSource
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.presentation.reader.*

class PaperTurnTest {
    private val saved = mutableListOf<PagePosition>()
    private val source = PageSource(listOf("a", "b").map {
        ReaderText.Chapter(title = it, nested = false)
    }, listOf(1L, 1L)) { emptyList() }
    private val session = PageSession(source, Book.default) { saved.add(it) }

    private fun commit(page: Int) {
        session.commit(session.target, listOf(0, 10), page, 20)
    }

    @Test fun previewAndCancelledSwipeKeepOriginalPosition() {
        commit(0)
        val start = session.target
        session.drag(false, .2f, .6f)
        assertNull(session.curl)
        session.drag(true, .8f, .28f)
        val turn = requireNotNull(session.curl)
        assertEquals(TurnPhase.DRAG, turn.phase)
        assertEquals(.28f, turn.fraction, .001f)
        session.drag(true, .8f, .03f)
        session.release(false)
        assertEquals(TurnPhase.RESTORE, turn.phase)
        session.settled(turn)
        assertEquals(start, session.target)
        assertEquals(1, saved.size)
        assertNull(session.curl)
    }

    @Test fun reversingDuringAnimationReusesCurrentFold() {
        commit(0)
        session.drag(true, .15f, .35f)
        session.release(true)
        val turn = requireNotNull(session.curl)
        commit(1)
        assertTrue(session.turn(false))
        val reverse = requireNotNull(session.curl)
        assertEquals(.65f, reverse.fraction, .001f)
        assertEquals(.15f, reverse.contact, .001f)
        session.settled(turn)
        assertSame(reverse, session.curl)
        commit(0)
        assertEquals(listOf(1, 2, 1), saved.map { it.number })
    }

    @Test fun pendingSectionCanBeReversedAndStaleLoadIgnored() {
        commit(1)
        val original = session.target
        assertTrue(session.turn(true))
        val pending = session.target
        assertEquals(1, pending.section)
        assertFalse(session.turn(true))
        assertTrue(session.turn(false))
        session.commit(pending, listOf(0), 0, 20)
        assertEquals(original, session.target)
        assertNull(session.curl)
        assertEquals(1, saved.size)
        commit(1)
        assertTrue(session.turn(true))
        commit(0)
        session.go(PageTarget(0, 3))
        assertNull(session.curl)
    }
}
