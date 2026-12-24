/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import ua.acclorite.book_story.presentation.reader.model.ReaderHorizontalGesture
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun Modifier.readerHorizontalGesture(
    horizontalGesture: ReaderHorizontalGesture,
    horizontalGestureSensitivity: Dp,
    horizontalGestureAlphaAnim: Boolean,
    horizontalGesturePullAnim: Boolean,
    isLoading: Boolean
): Modifier {
    if (horizontalGesture == ReaderHorizontalGesture.OFF || isLoading) return this
    val inverted = rememberUpdatedState(horizontalGesture == ReaderHorizontalGesture.INVERSE)
    val sensitivity = rememberUpdatedState(horizontalGestureSensitivity)
    val alphaAnim = rememberUpdatedState(horizontalGestureAlphaAnim)
    val pullAnim = rememberUpdatedState(horizontalGesturePullAnim)

    val pages = ua.acclorite.book_story.presentation.reader.LocalPages.current ?: return this
    val density = LocalDensity.current

    fun turn(forward: Boolean) {
        pages.turn(forward != inverted.value)
    }

    val horizontalOffset = remember {
        mutableFloatStateOf(0f)
    }
    val animatedHorizontalOffset = animateFloatAsState(
        horizontalOffset.floatValue,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1100f)
    )

    @Composable
    fun calculateAlpha(): Float {
        return animateFloatAsState(
            if (!alphaAnim.value) 1f
            else 1f - .12f * abs(with(density) { horizontalOffset.floatValue.toDp() }.value)
                .div(sensitivity.value.value).coerceIn(0f, 1f)
        ).value
    }

    return this
        .alpha(calculateAlpha())
        .offset {
            IntOffset(
                x = if (pullAnim.value) animatedHorizontalOffset.value.roundToInt()
                else 0,
                y = 0
            )
        }
        .pointerInput(pages) {
            detectHorizontalDragGestures(
                onDragStart = {
                    horizontalOffset.floatValue = 0f
                },
                onHorizontalDrag = { _, dragAmount ->
                    horizontalOffset.floatValue += dragAmount * .26f
                },
                onDragCancel = {
                    horizontalOffset.floatValue = 0f
                },
                onDragEnd = {
                    val horizontalOffsetDp = with(density) { horizontalOffset.floatValue.toDp() }

                    when {
                        horizontalOffsetDp > sensitivity.value -> {
                            turn(false)
                        }

                        horizontalOffsetDp < -sensitivity.value -> {
                            turn(true)
                        }
                    }
                    horizontalOffset.floatValue = 0f
                }
            )
        }
}