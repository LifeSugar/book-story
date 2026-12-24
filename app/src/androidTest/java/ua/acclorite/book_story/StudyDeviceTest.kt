// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.data.paging.PageSource
import ua.acclorite.book_story.data.study.ReadingService
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.presentation.reader.PageSession
import ua.acclorite.book_story.ui.study.*
import java.util.UUID

class StudyDeviceTest {
    @Test fun shelfAndContext() = runBlocking<Unit> {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val path = "test-" + UUID.randomUUID()
        val entries = listOf("第一章","第二章","第三章").map { ReaderText.Chapter(title = it, nested = false) }
        val source = PageSource(entries, listOf(1,1,1).map { it.toLong() }) { i ->
            listOf(entries[i], ReaderText.Text(AnnotatedString("正文" + i)))
        }
        val session = PageSession(source, Book.default) {}
        fun study() = Study(ctx, path, session, entries, LazyListState())
        val first = study()
        val selected = Mark(listOf(Piece(1,4,"正文")), "第二章", true, color = 1, note = "个人想法")
        first.save(selected)
        val second = study()
        assertEquals(selected, second.marks.single())
        assertEquals(1, second.decorate(AnnotatedString("正文1"),1,4).spanStyles.size)
        assertEquals(0, second.decorate(AnnotatedString("正文1"),0,4).spanStyles.size)
        assertTrue(second.jump(selected))
        assertEquals(1, session.target.section)
        assertEquals(4, session.target.character)
        val snapshot = listOf(Piece(1,4,"正文1"))
        assertEquals("正文", second.passage(Scope.QUOTE,selected,snapshot))
        assertEquals("正文1", second.passage(Scope.PAGE,selected,snapshot))
        assertEquals("第二章\n正文1", second.passage(Scope.CHAPTER,selected,snapshot))
        val around = second.passage(Scope.AROUND,selected,snapshot)
        assertTrue(around.contains("第一章") && around.contains("第三章"))
        assertFalse(around.contains(selected.note))
        second.remove(selected)
        assertTrue(study().marks.isEmpty())
        ctx.deleteSharedPreferences("leaf-marks-" + UUID.nameUUIDFromBytes(path.toByteArray()))
    }

    @Test fun apiAddressSeparatesKeys() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val api = ReadingService(ctx)
        assertFalse(api.configured("https://" + UUID.randomUUID() + ".invalid/v1"))
    }
    @Test fun fullDictionarySurvivesReopenAndNoteEdits() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val path = "words-" + UUID.randomUUID()
        val text = "She sat on the bank of the river."
        fun book() = Study(ctx, path, null, listOf(ReaderText.Text(AnnotatedString(text))), LazyListState())
        val original = Mark(listOf(Piece(0, text.indexOf("bank"), "bank")), "一", false, 2, "private")
        val definition = Definition("/bæŋk/", "名词", "河岸", "We sat on the bank.", "我们坐在岸上。",
            "river 表明是河畔。", "银行")
        try {
            val legacy = org.json.JSONObject(original.json()).apply { remove("words") }
            assertEquals(original, Mark.parse(legacy.toString()))
            val study = book()
            val excerpt = study.excerpt(original)
            assertEquals("She sat on the ⟦bank⟧ of the river.", excerpt)
            val word = SavedWord("简体中文", "demo", excerpt, definition)
            val second = word.copy(language = "日本語", definition = definition.copy(meaning = "川岸"))
            study.save(original)
            study.saveWord(original, word)
            study.saveWord(original, second)
            val reopened = book()
            val mark = reopened.marks.single()
            assertEquals(original.copy(words = listOf(second, word)), mark)
            assertTrue(word.matches("河畔"))
            reopened.save(mark.copy(note = "kept"))
            val updated = word.copy(definition = definition.copy(meaning = "河边"))
            reopened.saveWord(original, updated)
            val saved = book().marks.single()
            assertEquals("kept", saved.note)
            assertEquals(listOf(updated, second), saved.words)
            assertTrue(runCatching { Definition.parse("{\"definition\":\"短\"}") }.isFailure)
            assertTrue(runCatching { Definition.parse(definition.json().put("example", 123).toString()) }.isFailure)
            reopened.remove(saved)
            assertTrue(book().marks.isEmpty())
        } finally {
            ctx.deleteSharedPreferences("leaf-marks-" + UUID.nameUUIDFromBytes(path.toByteArray()))
        }
    }
}
