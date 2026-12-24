// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.ui.study.*
import ua.acclorite.book_story.data.study.ReadingService

class StudyTest {
    @Test fun repeatedWordsUseTouchPosition() {
        val line = Piece(1, 20, "书中自有黄金屋，书中自有颜如玉。")
        assertEquals(listOf(Piece(1,28,"书中")), locate(listOf(line), "书中", 1 to 29))
        assertTrue(locate(listOf(line), "另一页", null).isEmpty())
    }
    @Test fun selectionAcrossParagraphs() {
        val items = listOf(Piece(4, 17, "海边正起风。"), Piece(4, 24, "风从东来。"))
        val actual = locate(items, "起风。\n风从东", null)
        assertEquals(listOf(Piece(4, 20, "起风。"), Piece(4, 24, "风从东")), actual)
    }
    @Test fun defaultsAndIsolation() {
        assertEquals("https://example.org/v1", ReadingService.normalize("https://example.org/v1/chat/completions/"))
        for (invalid in listOf("http://example.com", "https://name@example.com", "https://example.com/api?key=abc"))
            assertTrue(runCatching { ReadingService.normalize(invalid) }.isFailure)
        assertTrue(Tool.WORD.question("日本語").contains("日本語"))
        assertTrue(Tool.TRANSLATE.question("Français").contains("Français"))
    }
    @Test fun contextMarksOnlyThisOccurrence() {
        val blocks = listOf(Piece(7, 84, "I left the bank."), Piece(7, 120, "We sat on the river bank."))
        val mark = Mark(listOf(Piece(7, 140, "bank")), "", true, note = "private")
        assertEquals("I left the bank.\nWe sat on the river ⟦bank⟧.", wordContext(blocks, mark))
        assertEquals("⟦bank⟧", wordContext(blocks, mark.copy(pieces = listOf(Piece(7, 0, "bank")))))
    }
    @Test fun contextBoundedAcrossParagraphs() {
        val blocks = listOf(Piece(4, 0, "前".repeat(900) + "轻轻"), Piece(5, 0, "落下" + "后".repeat(900)))
        val mark = Mark(listOf(Piece(4, 900, "轻轻"), Piece(5, 0, "落下")), "", false)
        assertEquals("前".repeat(240) + "⟦轻轻\n落下⟧" + "后".repeat(240), wordContext(blocks, mark))
    }
}
