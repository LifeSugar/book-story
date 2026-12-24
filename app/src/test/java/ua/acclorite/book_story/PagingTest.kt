// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import kotlinx.coroutines.runBlocking
import org.commonmark.parser.Parser
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.data.paging.*
import ua.acclorite.book_story.data.parser.MarkdownParser
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.ui.reader.PageBreaks
import java.nio.file.Files

class PagingTest {
    @Test fun wholeLinesHaveNoGapsOrOverlap() {
        for (height in 45..200 step 7) {
            val layout = PageBreaks(height)
            repeat(90) { line ->
                val h = 17
                layout.add(0, line * 11, (line + 1) * 11, line * h, (line + 1) * h, 0)
            }
            assertEquals(0, layout.starts.first())
            assertEquals(990, layout.pages.last().last().end)
            layout.pages.flatten().zipWithNext().forEach { (a, b) ->
                assertEquals(a.end, b.start)
                assertEquals(a.clipTop + a.height, b.clipTop)
            }
            layout.pages.flatten().forEach { assertTrue(it.y + it.height <= height) }
        }
    }

    @Test fun paragraphSpacingAndExactFits() {
        val layout = PageBreaks(100)
        layout.add(0, 0, 4, 0, 40, 9)
        layout.add(1, 5, 8, 0, 50, 10)
        layout.add(2, 9, 12, 0, 60, 10)
        assertEquals(listOf(0, 9), layout.starts)
        assertEquals(50, layout.pages.first()[1].y)
        assertEquals(0, layout.pages.last().first().y)
    }

    @Test fun lazyBlocksAndPersistentDirectory() = runBlocking {
        val dir = Files.createTempDirectory("leaf").toFile()
        try {
            val md = MarkdownParser(Parser.builder().build())
            val long = "秋日".repeat(40000)
            val bytes = "第一章 风\n$long\n第二章 雨\n甲乙丙\n第三章 雪\n终".toByteArray(charset("GB18030"))
            var opened = 0
            suspend fun source(time: Long) = TxtIndex.open(
                dir, 1, "test", "book.txt", bytes.size.toLong(), time, md
            ) { opened++; bytes.inputStream() }
            val first = source(1)
            assertEquals(3, first.chapters.size)
            assertTrue(first.sections.size > 6)
            val count = opened
            val second = source(1)
            assertEquals(count, opened)
            val rain = second.start(second.chapters[1])
            assertEquals("甲乙丙", (second.load(rain)[1] as ReaderText.Text).line.text)
            val actual = buildString {
                for (i in 0 until rain) {
                    val block = second.load(i).filterIsInstance<ReaderText.Text>()
                    assertTrue(block.sumOf { it.line.length } <= 12288)
                    block.forEach { append(it.line.text) }
                }
            }
            assertEquals(long, actual)
            assertEquals(0, second.sectionAt(0f))
            assertEquals(second.sections.lastIndex, second.sectionAt(1f))
            assertEquals(1f, second.progress(rain - 1, 1f, true))
            assertEquals(count, opened)
            source(2)
            assertTrue(opened > count)
        } finally {
            dir.deleteRecursively()
        }
    }
}
