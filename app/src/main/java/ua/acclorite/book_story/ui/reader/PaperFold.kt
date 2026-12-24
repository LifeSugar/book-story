// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.reader

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import ua.acclorite.book_story.presentation.reader.PageSession
import ua.acclorite.book_story.presentation.reader.PaperTurn
import ua.acclorite.book_story.presentation.reader.TurnPhase
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.roundToInt

@Composable
internal fun AnimatePaperTurn(session: PageSession, turn: PaperTurn) {
    val phase = turn.phase
    LaunchedEffect(turn, phase) {
        if (phase == TurnPhase.DRAG) return@LaunchedEffect
        val finish = phase == TurnPhase.COMPLETE
        val end = if (finish) 1f else 0f
        val remaining = abs(end - turn.fraction)
        // Give the eased tail of a flick time to meet the next gesture. This keeps
        // the cached face live during a burst instead of rebuilding text between swipes.
        val duration = if (finish) (210 + 31 * remaining).roundToInt()
            else (70 + 115 * remaining).roundToInt()
        val easing = if (turn.initial == 0f && turn.fraction == 0f)
            CubicBezierEasing(.21f, .13f, .21f, 1f) else CubicBezierEasing(.14f, .78f, .29f, 1f)
        if (remaining > .001f) {
            animate(turn.fraction, end, animationSpec = tween(duration, easing = easing)) { f, _ ->
                turn.fraction = f
            }
        }
        session.settled(turn)
    }
}

// Brushes have a fixed width. Scaling the canvas keeps gradient shaders reusable during a drag.
private fun DrawScope.band(brush: Brush, x: Float, span: Float, extent: Float) {
    translate(x, 0f) {
        scale(span / size.width, 1f, Offset.Zero) {
            drawRect(brush, Offset(0f, -extent), Size(size.width, size.height + 2 * extent))
        }
    }
}

/**
 * The moving sheet and the print showing through its back share one display list.
 * Work in coordinates aligned with the fold. An oblique reflection shortens the
 * lifted leaf along the fold normal, so the far corner leaves the page first.
 */
internal fun Modifier.paperFold(
    turn: PaperTurn, peeling: Boolean, paper: Color, deepCurl: Boolean, translucent: Boolean
): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val dark = paper.luminance() < .23f
    val shadow = Color.Black.copy(alpha = if (dark) .42f else .24f)
    val clear = Color.Transparent
    val cast = Brush.horizontalGradient(0f to shadow, .27f to shadow.copy(alpha = shadow.alpha * .48f),
        1f to clear, endX = w)
    val edge = Brush.horizontalGradient(
        0f to shadow.copy(alpha = if (dark) .28f else .16f), .35f to Color.Black.copy(alpha = .054f),
        1f to clear, endX = w
    )
    val roll = Brush.horizontalGradient(
        0f to Color.Black.copy(alpha = if (dark) .34f else .23f),
        .08f to Color.Black.copy(alpha = .10f),
        .28f to Color.White.copy(alpha = if (dark) .12f else .39f),
        .58f to clear, 1f to clear, endX = w
    )
    val underside = paper.copy(alpha = if (translucent) .86f else .945f)
    val extent = w + h
    val tilt = (turn.contact * 2f - 1f) * (if (deepCurl) .23f else .175f)
    onDrawWithContent {
        val p = if (peeling) turn.fraction else 1f - turn.fraction
        if (p <= .0001f) {
            drawContent()
            return@onDrawWithContent
        }
        if (p >= .9999f) return@onDrawWithContent
        val lift = 4f * p * (1f - p)
        val x = w * (1f - p)
        val pivot = Offset(x, h / 2f)
        val degrees = atan(2f * tilt * w * lift / h) * (180f / Math.PI.toFloat())
        val compression = .91f - (if (deepCurl) .31f else .21f) * lift
        val radius = w * lift * (if (deepCurl) .16f else .12f)
        val shadowWidth = radius * .42f
        rotate(degrees, pivot) {
            band(cast, x, radius * .86f, extent)
            clipRect(-extent, -extent, x, extent) {
                // The printed side is stationary right up to the fold.
                rotate(-degrees, pivot) { this@onDrawWithContent.drawContent() }
                scale(-compression, 1f, pivot) {
                    rotate(-degrees, pivot) {
                        // Shadow along the free edge and the lifted top or bottom corner.
                        clipRect(w, 0f, w + shadowWidth, h) { band(edge, w, shadowWidth, 0f) }
                        val bottom = if (degrees >= 0f) h else 0f
                        val corner = Offset(w, bottom)
                        val angle = if (bottom > 0f) 90f else -90f
                        clipRect(0f, bottom - shadowWidth, w, bottom + shadowWidth) {
                            rotate(angle, corner) { band(edge, w, shadowWidth, extent) }
                        }
                        clipRect {
                            this@onDrawWithContent.drawContent()
                            drawRect(underside)
                            drawRect(Color.Black.copy(alpha = .045f))
                            rotate(degrees, pivot) {
                                band(roll, x, radius / compression, extent)
                            }
                            drawLine(Color.White.copy(alpha = if (dark) .14f else .64f),
                                Offset(w, 0f), Offset(w, h), 1.2f)
                        }
                    }
                }
            }
        }
    }
}.graphicsLayer()
