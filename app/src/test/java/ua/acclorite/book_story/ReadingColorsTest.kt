// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.domain.model.reader.ColorPreset
import ua.acclorite.book_story.ui.reader.*

class ReadingColorsTest {
    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
    }

    @Test fun followThemeIsReversibleAndDoesNotChangeManualPreset() {
        val saved = ColorPreset.default.copy(id = 17, backgroundColor = Color.White)
        val night = readingColors(saved, true, true, false)
        assertTrue(night.fontColor.luminance() > night.backgroundColor.luminance())
        assertEquals(Color.Black, readingColors(saved, true, true, true).backgroundColor)
        assertEquals(ColorPreset.default, readingColors(night, true, false, true))
        assertSame(saved, readingColors(saved, false, true, true))
        assertSame(night, readingColors(night, false, false, false))
    }

    @Test fun handlesAndSelectedLettersStayVisibleAcrossThemes() {
        for (dark in listOf(false, true)) for (black in listOf(false, true)) {
            val colors = readingColors(ColorPreset.default, true, dark, black)
            val paper = colors.backgroundColor
            val selection = paperSelection(paper)
            val highlight = selection.backgroundColor.compositeOver(paper)
            assertTrue(contrast(highlight, paper) > 1.8f)
            assertTrue(contrast(selection.handleColor, paper) > 7f)
            assertTrue(contrast(colors.fontColor, highlight) > 4.5f)
            for (i in 0..2) {
                val mark = markOnPaper(paper, i, false).compositeOver(paper)
                assertTrue(contrast(mark, paper) > 1.23f)
                assertTrue(contrast(mark, colors.fontColor) > 4.5f)
            }
        }
    }
}
