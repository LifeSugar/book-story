// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.study

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class LineRange(val top: Float, val bottom: Float)

internal class TextAnchor(val section: Int, val origin: Int) {
    var layout: TextLayoutResult? = null
    var coords: LayoutCoordinates? = null

    fun range(piece: Piece, origin: Int): LineRange? {
        val y = coords?.takeIf { it.isAttached }?.positionInRoot()?.y ?: return null
        val text = layout ?: return null
        val start = piece.start - origin
        if (piece.text.isEmpty() || !text.layoutInput.text.text.startsWith(piece.text, start)) return null
        return LineRange(
            y + text.getLineTop(text.getLineForOffset(start)),
            y + text.getLineBottom(text.getLineForOffset(start + piece.text.lastIndex))
        )
    }
}

@Composable
internal fun rememberTextAnchor(section: Int, origin: Int): TextAnchor {
    val study = LocalStudy.current
    val anchor = remember(section, origin) { TextAnchor(section, origin) }
    DisposableEffect(study, anchor) {
        val key = section to origin
        study?.anchors?.put(key, anchor)
        onDispose { if (study?.anchors?.get(key) === anchor) study.anchors.remove(key) }
    }
    return anchor
}

// Use the touched occurrence in both continuous and paged reading.
@Composable
internal fun Modifier.selectionAnchor(anchor: TextAnchor): Modifier {
    val study = LocalStudy.current
    return onGloballyPositioned { anchor.coords = it }.pointerInput(anchor, study) {
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            val offset = anchor.layout?.getOffsetForPosition(down.position) ?: 0
            study?.touch = anchor.section to (anchor.origin + offset)
        }
    }
}

internal fun selectedLines(
    parts: List<Piece>, anchors: Map<Pair<Int, Int>, TextAnchor>, rect: Rect
): LineRange {
    val lines = parts.map { part ->
        anchors.firstNotNullOfOrNull { (key, anchor) ->
            if (key.first == part.section) anchor.range(part, key.second) else null
        } ?: return LineRange(rect.top, rect.bottom)
    }
    return LineRange(lines.minOf { it.top }, lines.maxOf { it.bottom })
}

internal data class Opening(val below: Boolean, val seam: Int, val height: Int) {
    val top get() = if (below) seam else seam - height
}

internal fun openingFor(lines: LineRange, safeTop: Int, safeBottom: Int, desired: Int): Opening {
    val first = kotlin.math.floor(lines.top).toInt().coerceAtMost(safeBottom)
    val last = kotlin.math.ceil(lines.bottom).toInt().coerceAtLeast(safeTop)
    val above = first - safeTop
    val below = safeBottom - last
    return if (below >= above) Opening(true, last, minOf(desired, below).coerceAtLeast(0))
    else Opening(false, first, minOf(desired, above).coerceAtLeast(0))
}

// Nudge the far paper edge to a line boundary instead of leaving half a line
// next to the camera cutout or the navigation bar. Never change the seam.
internal fun Opening.fitLines(
    anchors: Collection<TextAnchor>, rootY: Float, top: Int, bottom: Int, tolerance: Int
): Opening {
    val edge = if (below) bottom else top
    val target = if (below) edge - height else edge + height
    var best = height
    var distance = tolerance + 1
    for (anchor in anchors) {
        val text = anchor.layout ?: continue
        val y = (anchor.coords?.takeIf { it.isAttached }?.positionInRoot()?.y ?: continue) - rootY
        if (y > target + tolerance || y + text.size.height < target - tolerance) continue
        val line = text.getLineForVerticalPosition(target - y)
        for (i in maxOf(0, line - 1)..minOf(line + 1, text.lineCount - 1)) {
            val boundary = y + if (below) text.getLineBottom(i) else text.getLineTop(i)
            val gap = if (below) edge - boundary else boundary - edge
            val candidate = gap.roundToInt()
            val diff = abs(candidate - height)
            if (candidate > 0 && diff < distance && candidate <= abs(seam - edge)) {
                best = candidate
                distance = diff
            }
        }
    }
    return copy(height = best)
}
