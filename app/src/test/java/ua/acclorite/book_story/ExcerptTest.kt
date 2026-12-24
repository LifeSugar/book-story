// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.widget.Excerpt

class ExcerptTest {
    @Test fun sentencesRemainInTheirOriginalLanguage() {
        val text = "The last ray of sun slipped beneath the sea. The lamps lit up along the narrow lane."
        assertEquals(listOf("The last ray of sun slipped beneath the sea.", "The lamps lit up along the narrow lane."),
            Excerpt.sentences(text))
        assertEquals(listOf("行到水穷处，坐看云起时。", "偶然值林叟，谈笑无还期。"),
            Excerpt.sentences("行到水穷处，坐看云起时。偶然值林叟，谈笑无还期。"))
    }
    @Test fun unwrapOnlyCjkLineBreaks() {
        assertEquals(listOf("行到水穷处，坐看云起时。"), Excerpt.sentences("行到水\n穷处，坐看云 起时。"))
        val mixed = "图书馆里这本 The Time Machine 一直放在书架上。"
        assertEquals(listOf(mixed), Excerpt.sentences(mixed))
    }

    @Test fun noDecorativeBracketsInCredits() {
        assertEquals("红楼梦", Excerpt.title("《红楼梦》"))
        assertEquals("The Time Machine", Excerpt.title("The Time Machine"))
        val line = "我最喜欢的两本书是《西游记》和《红楼梦》。"
        assertEquals(listOf(line), Excerpt.sentences(line))
    }

    @Test fun filterFrontMatterAndTruncation() {
        assertTrue(Excerpt.sentences("This is a Project Gutenberg book prepared for the reader.").isEmpty())
        assertTrue(Excerpt.sentences("The missing final punctuation should never be guessed").isEmpty())
        assertTrue(Excerpt.sentences("This is far too long to fit on a small card ".repeat(20) + ".").isEmpty())
        assertTrue(Excerpt.sentences("Chapter 13.").isEmpty())
        assertTrue(Excerpt.sentences("He had kept the road in sight the entire way.”").isEmpty())
        val speech = "“He had kept the road in sight the entire way.”"
        assertEquals(listOf(speech), Excerpt.sentences(speech))
    }
}
