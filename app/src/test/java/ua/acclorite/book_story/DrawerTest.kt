// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.ui.study.*

class DrawerTest {
    // Phone in portrait, including 91 px camera inset plus spacing.
    @Test fun lowerSelectionOpensUp() {
        val drawer = openingFor(LineRange(1367.9f, 1450f), 115, 2260, 840)
        assertFalse(drawer.below)
        assertEquals(1367, drawer.top + drawer.height)
        assertEquals(840, drawer.height)
    }

    @Test fun multilineSelectionOpensAfterLastLine() {
        val drawer = openingFor(LineRange(160f, 549.3f), 115, 2260, 840)
        assertTrue(drawer.below)
        assertEquals(550, drawer.top)
    }

    @Test fun cutoutReducesRoomEvenWhenBarsAreHidden() {
        val drawer = openingFor(LineRange(800f, 1740f), 115, 2260, 840)
        assertFalse(drawer.below)
        assertEquals(115, drawer.top)
        assertEquals(685, drawer.height)
        assertTrue(openingFor(LineRange(1100f, 1250f), 115, 2260, 840).below)
    }

    @Test fun neverOverlapsSelectedLinesOrSystemAreas() {
        for (height in listOf(680, 1080, 2340)) {
            for (start in 0..height step 13) for (last in start..height step 37) {
                val d = openingFor(LineRange(start.toFloat(), last.toFloat()), 115, height - 80, 840)
                assertTrue(d.height in 0..840)
                if (d.height == 0) continue
                assertTrue(d.top >= 115 && d.top + d.height <= height - 80)
                assertTrue(d.top >= last || d.top + d.height <= start)
            }
        }
    }
}
