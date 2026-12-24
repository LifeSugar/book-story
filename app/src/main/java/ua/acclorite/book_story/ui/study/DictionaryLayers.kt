// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.study

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt
import ua.acclorite.book_story.data.study.ReadingService

// Keep one live reader and one page layout. Only the paper on the far side of
// the selection moves. The dictionary is stationary underneath the moving edge.
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DictionaryLayers(
    study: Study?,
    define: suspend (ReadingService, WordQuery) -> Definition = ::lookup,
    content: @Composable () -> Unit
) {
    val active = study?.request?.takeIf { it.tool == Tool.WORD }
    var held by remember(study) { mutableStateOf<Request?>(null) }
    val reveal = remember(study) { Animatable(0f) }
    val request = active ?: held
    var rootY by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing.union(WindowInsets.displayCutout)
        .union(WindowInsets.statusBarsIgnoringVisibility)
    val protectedTop = (insets.getTop(density) - rootY).roundToInt().coerceAtLeast(0)
    val opening = request?.lines?.let { lines ->
        val guard = with(density) { 8.dp.roundToPx() }
        val top = protectedTop + guard
        val bottom = height - insets.getBottom(density) - guard
        val desired = with(density) { (height * .36f).roundToInt().coerceIn(232.dp.roundToPx(), 328.dp.roundToPx()) }
        remember(request, top, bottom, desired, rootY) {
            val base = openingFor(LineRange(lines.top - rootY, lines.bottom - rootY), top, bottom, desired)
            if (base.height < desired || study == null) base
            else base.fitLines(study.anchors.values, rootY, top, bottom, with(density) { 24.dp.roundToPx() })
        }
    }
    LaunchedEffect(study, active) {
        if (active != null) held = active
        reveal.animateTo(if (active == null) 0f else 1f, tween(if (active == null) 210 else 290))
        if (active == null) held = null
    }
    val close = { if (study?.request?.tool == Tool.WORD) study.request = null }
    Box(Modifier.fillMaxSize().clipToBounds().onGloballyPositioned {
        rootY = it.positionInRoot().y
        height = it.size.height
    }) {
        Box(Modifier.matchParentSize().drawWithContent {
            val delta = ((opening?.height ?: 0) * reveal.value).roundToInt().toFloat()
            if (opening == null || delta == 0f) {
                drawContent()
            } else {
                val seam = opening.seam.toFloat()
                val upper = if (opening.below) 0f else -delta
                val lower = if (opening.below) delta else 0f
                // Leave the original margin behind the camera and status bar intact.
                val fixed = if (opening.below) 0f else protectedTop.toFloat()
                if (fixed > 0f) clipRect(bottom = fixed) { this@drawWithContent.drawContent() }
                clipRect(top = fixed, bottom = seam + upper) {
                    translate(top = upper) { this@drawWithContent.drawContent() }
                }
                clipRect(top = seam + lower) {
                    translate(top = lower) { this@drawWithContent.drawContent() }
                }
            }
        }.graphicsLayer {}) { content() }

        BackHandler(enabled = active != null, onBack = close)
        if (study != null && request != null && opening != null) key(request) {
            if (opening.height < with(density) { 84.dp.roundToPx() }) {
                LaunchedEffect(Unit) {
                    study.message("选文占满了页面，请缩短选文后查词")
                    close()
                }
            } else {
                // Intercept touches on both halves so closing never turns a page.
                Box(Modifier.matchParentSize().pointerInput(request) {
                    detectTapGestures { close() }
                }.pointerInput(opening) {
                    var distance = 0f
                    detectVerticalDragGestures(
                        onDragStart = { distance = 0f },
                        onDragEnd = { if (distance > 36.dp.toPx()) close() }
                    ) { _, dy -> distance += if (opening.below) -dy else dy }
                })
                Box(Modifier.fillMaxWidth().offset { IntOffset(0, opening.top) }
                    .height(with(density) { opening.height.toDp() })
                    .drawWithContent {
                        val gap = (size.height * reveal.value).roundToInt().toFloat()
                        val y = if (opening.below) 0f else size.height - gap
                        val end = y + gap
                        clipRect(top = y, bottom = end) {
                            this@drawWithContent.drawContent()
                            val shade = 9.dp.toPx()
                            val ink = Color.Black.copy(alpha = .39f)
                            val fade = Color.Black.copy(alpha = 0f)
                            drawRect(Brush.verticalGradient(listOf(ink, fade), y, y + shade),
                                Offset(0f, y), Size(size.width, shade))
                            drawRect(Brush.verticalGradient(listOf(fade, ink), end - shade, end),
                                Offset(0f, end - shade), Size(size.width, shade))
                            drawLine(Color.White.copy(.42f), Offset(0f, y), Offset(size.width, y), 1.5f)
                            drawLine(Color.White.copy(.25f), Offset(0f, end - 1), Offset(size.width, end - 1), 1f)
                        }
                    }) {
                    DictionaryWindow(study, request, define)
                }
            }
        }
    }
}
