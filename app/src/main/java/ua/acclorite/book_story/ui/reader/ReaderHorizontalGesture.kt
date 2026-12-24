/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.reader

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import ua.acclorite.book_story.presentation.reader.LocalPages
import ua.acclorite.book_story.presentation.reader.model.ReaderHorizontalGesture
import kotlin.math.abs

@Composable
fun Modifier.readerHorizontalGesture(
    horizontalGesture: ReaderHorizontalGesture,
    horizontalGestureSensitivity: Dp,
    isLoading: Boolean
): Modifier {
    val pages = LocalPages.current ?: return this
    if (horizontalGesture == ReaderHorizontalGesture.OFF || isLoading) return this
    val inverse = horizontalGesture == ReaderHorizontalGesture.INVERSE
    return pointerInput(pages, inverse, horizontalGestureSensitivity) {
        // Keep the previous sensitivity scale, in physical drag distance.
        val threshold = horizontalGestureSensitivity.toPx() / .26f
        var dx = 0f
        var contact = 0f
        try {
            detectHorizontalDragGestures(
                onDragStart = {
                    dx = 0f
                    contact = it.y / size.height.coerceAtLeast(1)
                },
                onHorizontalDrag = { change, delta ->
                    dx += delta
                    change.consume()
                    pages.drag((dx < 0) != inverse, contact, abs(dx) / size.width.coerceAtLeast(1))
                },
                onDragCancel = { pages.release(false) },
                onDragEnd = {
                    val commit = abs(dx) >= minOf(threshold, size.width * .42f)
                    if (!pages.ready && commit) pages.turn((dx < 0) != inverse, contact)
                    else pages.release(commit)
                }
            )
        } finally {
            pages.release(false)
        }
    }
}
