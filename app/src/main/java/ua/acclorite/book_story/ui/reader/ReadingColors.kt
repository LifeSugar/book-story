// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.reader

import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import ua.acclorite.book_story.domain.model.reader.ColorPreset

/** Resolve paper and print together. Never interpolate through an unreadable mid-gray. */
internal fun readingColors(
    saved: ColorPreset, followApp: Boolean, dark: Boolean, black: Boolean
): ColorPreset {
    if (!followApp) return saved
    if (!dark) return ColorPreset.default
    return ColorPreset.default.copy(
        backgroundColor = if (black) Color.Black else Color(0xFF161616),
        fontColor = Color(0xFFE0E0E0)
    )
}

// Selection belongs to the actual paper, even if a manual preset opposes the app theme.
internal fun paperSelection(paper: Color): TextSelectionColors {
    val dark = paper.luminance() < .18f
    return TextSelectionColors(
        handleColor = if (dark) Color(0xFFE6E6E6) else Color(0xFF262626),
        backgroundColor = if (dark) Color.White.copy(alpha = .31f) else Color.Black.copy(alpha = .29f)
    )
}

internal fun markOnPaper(paper: Color, shade: Int, focused: Boolean): Color {
    val dark = paper.luminance() < .18f
    val opacity = when {
        focused -> .29f
        shade == 1 -> .14f
        shade == 2 -> .245f
        else -> .19f
    }
    return (if (dark) Color.White else Color.Black).copy(alpha = opacity)
}
