// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import androidx.compose.ui.unit.dp
import ua.acclorite.book_story.ui.library.shelfColumns
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.presentation.library.LibraryState
import ua.acclorite.book_story.presentation.library.model.SelectableBook
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking
import ua.acclorite.book_story.data.parser.MarkdownParser
import ua.acclorite.book_story.data.parser.txt.TxtTextParser
import org.commonmark.parser.Parser
import ua.acclorite.book_story.data.parser.txt.TxtHeadings
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.domain.use_case.book.GetChapterProgressUseCase

class LeafTest {
    @Test fun bookShortcutTargetsOnlyThePressedBook() {
        val shelf = LibraryState(books = (1..3).map {
            SelectableBook(Book.default.copy(id = it), selected = it != 2)
        })
        fun ids(state: LibraryState) = state.dialogTargets().map { it.data.id }
        assertEquals(listOf(1, 3), ids(shelf))
        assertEquals(listOf(2), ids(shelf.copy(dialogBookId = 2)))
        assertTrue(ids(shelf.copy(dialogBookId = 4)).isEmpty())
    }

    @Test fun automaticPhoneShelvesAndManualOverrides() {
        for (width in listOf(320, 360, 393, 411, 480, 599)) {
            assertEquals(3, shelfColumns(width.dp, true, 0))
        }
        assertEquals(4, shelfColumns(600.dp, true, 0))
        assertEquals(5, shelfColumns(800.dp, true, 0))
        assertEquals(3, shelfColumns(360.dp, false, 0))
        assertEquals(2, shelfColumns(360.dp, false, 2))
        assertEquals(4, shelfColumns(360.dp, false, 4))
    }

    @Test fun encodingsAndSingleLine() = runBlocking {
        val parser = TxtTextParser(MarkdownParser(Parser.builder().build()))
        for (charset in listOf("UTF-8", "UTF-16LE", "UTF-16BE", "GB18030")) {
            val bom = if (charset == "GB18030") "" else "\uFEFF"
            val bytes = (bom + "第一章 风\n远处的船。\r\n第二章 雨\n窗外").toByteArray(charset(charset))
            val entries = parser.parseStream("书.txt") { bytes.inputStream() }
            assertEquals(4, entries.size)
            assertEquals("第二章 雨", (entries[2] as ReaderText.Chapter).title)
            assertEquals("远处的船。", (entries[1] as ReaderText.Text).line.text)
        }
        val single = parser.parseStream("书.txt") { "一行正文".byteInputStream() }
        assertEquals("一行正文", (single[1] as ReaderText.Text).line.text)
    }

    @Test fun chapterSyntax() {
        for (text in listOf("第一章　海风", "第１２回：故人", "第 20 节", "第三章归航", "序章", "尾聲", "Chapter IV: Tide")) {
            assertEquals(text, TxtHeadings.title(text))
        }
        assertEquals("雨", TxtHeadings.title("## 雨"))
        for (text in listOf("第一章讲的是童年。", "第一天", "第十回合", "正文", "Chapter One day")) {
            assertNull(TxtHeadings.title(text))
        }
    }

    @Test fun chapterBoundariesAndNewBook() {
        val progress = GetChapterProgressUseCase()
        val a = ReaderText.Chapter(title = "A", nested = false)
        val b = ReaderText.Chapter(title = "A", nested = false)
        val gap = ReaderText.Separator
        val text = listOf(a, gap, gap, b, gap)
        assertEquals(a to 0f, progress(0, text))
        assertEquals(a to 0.5f, progress(1, text))
        assertEquals(a to 1f, progress(2, text))
        assertEquals(b to 0f, progress(3, text))
        assertEquals(b to 1f, progress(4, text))
        assertEquals(null to 0f, progress(5, text))
        assertEquals(0 to 1, progress.position(0, listOf(b, a)))
        assertEquals(null to 0f, progress(0, emptyList()))
    }
}
