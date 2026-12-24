// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/** A narrow dark strip preserves contrast over both white and black artwork. */
@Composable
internal fun BoxScope.CoverProgress(progress: Float, thumbnail: Boolean = false) {
    val fraction = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    Canvas(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .height(if (thumbnail) 3.dp else 4.dp).progressSemantics(fraction)
    ) {
        drawRect(Color.Black.copy(alpha = .68f))
        val inset = (if (thumbnail) 3.dp else 4.dp).toPx().coerceAtMost(size.width / 3)
        val start = Offset(inset, size.height / 2)
        val width = size.width - inset * 2
        val stroke = size.height * .45f
        drawLine(Color.White.copy(.26f), start, start.copy(x = inset + width), stroke, StrokeCap.Round)
        if (fraction > 0f) {
            drawLine(Color.White, start, start.copy(x = inset + width * fraction), stroke, StrokeCap.Round)
        }
    }
}
