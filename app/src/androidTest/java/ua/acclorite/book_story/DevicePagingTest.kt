// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import android.net.Uri
import android.util.Log
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.commonmark.parser.Parser
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.data.model.file.*
import ua.acclorite.book_story.data.paging.*
import ua.acclorite.book_story.data.parser.*
import ua.acclorite.book_story.data.parser.epub.EpubTextParser
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.presentation.reader.*
import ua.acclorite.book_story.ui.reader.*
import java.io.File
import java.nio.file.Files
import kotlin.system.measureTimeMillis

class DevicePagingTest {
    private val instrument = InstrumentationRegistry.getInstrumentation()
    private val context = instrument.targetContext
    private val markdown = MarkdownParser(Parser.builder().build())

    @Test fun actualAndroidLineBreaksAndReflow() = runBlocking<Unit> {
        val density = Density(3f)
        val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr)
        val data = (1..24).map { i ->
            ReaderText.Text(AnnotatedString("第$i 段。" + "山风从港口过来，船帆上落着一只鸟。".repeat(i)))
        }
        suspend fun compose(size: Int): Sheets {
            val style = TextStyle(fontSize = size.sp, lineHeight = (size + 10).sp,
                textAlign = TextAlign.Justify, textIndent = TextIndent((size * 2).sp),
                lineBreak = LineBreak.Paragraph)
            return composeSheets(data, Metrics(936, 1950, density, style, style, 18,
                true, true, 1f, null), measurer)
        }
        val book = compose(18)
        val enlarged = compose(26)
        assertTrue(enlarged.starts.size > book.starts.size)
        for (layout in listOf(book, enlarged)) {
            val combined = StringBuilder()
            for (page in layout.breaks.pages) {
                for (slice in page) {
                    assertTrue(slice.height + slice.y <= 1950)
                    val item = layout.items[slice.item]
                    combined.append(item.text!!.text.substring(slice.start - item.origin, slice.end - item.origin))
                }
            }
            assertEquals(data.joinToString("") { it.line.text }, combined.toString())
        }
        val source = PageSource(listOf("A","B").map { ReaderText.Chapter(title = it, nested = false) },
            listOf(1L, 1L)) { data }
        val session = PageSession(source, Book.default) {}
        fun commit(layout: Sheets) {
            session.commit(session.target, layout.starts, layout.page(session.target), layout.length)
        }
        for (i in book.starts.indices) {
            commit(book)
            assertEquals(i, book.page(session.target))
            assertTrue(session.turn(true))
        }
        assertEquals(1, session.target.section)
        commit(book)
        assertTrue(session.turn(false))
        commit(book)
        assertEquals(book.starts.lastIndex, book.page(session.target))
        session.go(PageTarget(0, book.starts[2]))
        commit(book)
        val anchor = session.position!!.anchor
        val restored = PageSession(source, Book.default.copy(
            scrollIndex = anchor.index, scrollOffset = anchor.offset.inv())) {}
        val page = enlarged.page(restored.target)
        assertTrue(enlarged.starts[page] <= anchor.offset)
        assertTrue(enlarged.starts[page + 1] > anchor.offset)
        Log.i("LeafCheck", "reflow pages=" + book.starts.size + "/" + enlarged.starts.size)
    }

    @Test fun longJustifiedParagraphUsesBoundedRunsWithoutDroppingCharacters() = runBlocking<Unit> {
        val density = Density(3f)
        val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr, 0)
        val source = AnnotatedString(
            "The boat moved slowly along the river. We watched the lanterns pass under the old bridge. ".repeat(128)
        )
        val style = TextStyle(fontSize = 18.sp, lineHeight = 28.sp, textAlign = TextAlign.Justify,
            textIndent = TextIndent(36.sp), lineBreak = LineBreak.Paragraph)
        val book = composeSheets(listOf(ReaderText.Text(source)), Metrics(936, 1950, density,
            style, style, 18, true, true, 1f, null), measurer)
        assertTrue(book.starts.size > 10)
        val actual = StringBuilder()
        for (page in book.breaks.pages) {
            val slice = page.single()
            val run = book.runs.getValue(slice)
            val fragment = run.layout.layoutInput.text.text
            assertTrue("Whole paragraph measured for a single page", fragment.length < 1800)
            actual.append(fragment.substring(slice.start - run.origin, slice.end - run.origin))
            val first = run.layout.getLineForOffset(slice.start - run.origin)
            assertEquals(slice.start, run.layout.getLineStart(first) + run.origin)
            assertEquals(run.clipTop.toFloat(), run.layout.getLineTop(first), 1f)
        }
        assertEquals(source.text, actual.toString())
    }

    @Test fun largeFileAndReopen() = runBlocking<Unit> {
        val temp = Files.createTempDirectory(context.cacheDir.toPath(), "leaf-check").toFile()
        try {
            val file = File(temp, "book.txt")
            file.bufferedWriter().use { out ->
                for (i in 1..1500) {
                    out.appendLine("第" + i + "章 远行笔记")
                    for (j in 1..64) out.appendLine("$i-$j " + "山风从港口过来，船帆上落着一只鸟。".repeat(5))
                }
            }
            var opens = 0
            suspend fun open() = TxtIndex.open(temp, 42, "test", file.name, file.length(),
                file.lastModified(), markdown) { opens++; file.inputStream() }
            val start = System.currentTimeMillis()
            val source = open()
            val first = System.currentTimeMillis() - start
            assertEquals(1500, source.chapters.size)
            val load = measureTimeMillis {
                for (i in listOf(0, 1499, 749, 1)) {
                    val entries = source.load(i)
                    assertEquals(65, entries.size)
                    assertTrue((entries[1] as ReaderText.Text).line.text.startsWith((i + 1).toString() + "-1 "))
                }
            }
            val again = measureTimeMillis { assertEquals(1500, open().sections.size) }
            assertEquals(1, opens)
            Log.i("LeafCheck", "bytes=" + file.length() + " indexMs=$first reopenMs=$again fourReadsMs=$load")
        } finally {
            temp.deleteRecursively()
        }
    }

    @Test fun epubLoadsChaptersOutOfOrder() = runBlocking<Unit> {
        val f = File.createTempFile("spine", ".epub", context.cacheDir)
        try {
            instrument.context.assets.open("Leaf-Spine.epub").use { input ->
                f.outputStream().use { input.copyTo(it) }
            }
            val file = CachedFile(context, Uri.fromFile(f),
                CachedFileBuilder(f.name, f.path, f.length(), f.lastModified(), false))
            val source = EpubTextParser(DocumentParser(markdown)).openPages(file)
            assertEquals(4, source.chapters.size)
            for (i in listOf(3, 0, 2)) {
                val entries = source.load(i)
                assertEquals(18, entries.size)
                assertTrue((entries[1] as ReaderText.Text).line.text.startsWith("第" + (i + 1) + "章的第1段"))
            }
        } finally { f.delete() }
    }
}
