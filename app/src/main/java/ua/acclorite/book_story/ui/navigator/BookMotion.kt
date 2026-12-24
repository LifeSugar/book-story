// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.navigator

import androidx.compose.animation.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.acclorite.book_story.presentation.library.LibraryModel
import ua.acclorite.book_story.ui.common.components.common.AsyncCoverImage

internal class ShelfCovers {
    private val visible = mutableStateMapOf<Int, Rect>()
    operator fun get(id: Int): Rect? = visible[id]
    fun update(id: Int, rect: Rect?) {
        if (rect == null || rect.width < 4 || rect.height < 4) visible.remove(id)
        else visible[id] = rect
    }
}
internal val LocalShelfCovers = staticCompositionLocalOf<ShelfCovers?> { null }

@Composable
internal fun Modifier.coverOrigin(id: Int): Modifier {
    val covers = LocalShelfCovers.current ?: return this
    DisposableEffect(id) { onDispose { covers.update(id, null) } }
    return onGloballyPositioned { covers.update(id, it.boundsInRoot()) }
}

private val openEase = CubicBezierEasing(.23f, .55f, .23f, 1f)
private val closeEase = CubicBezierEasing(.33f, .02f, .23f, 1f)

internal fun AnimatedContentTransitionScope<*>.enterBook() =
    (EnterTransition.None togetherWith (fadeOut(tween(350), .58f) +
        scaleOut(tween(350, easing = openEase), .978f))).using(null)

internal fun AnimatedContentTransitionScope<*>.leaveBook() =
    ((fadeIn(tween(300), .58f) + scaleIn(tween(300, easing = closeEase), .978f))
        togetherWith ExitTransition.None).apply { targetContentZIndex = -1f }.using(null)

/** One reversible transition, independent of pagination. Animate the layer, never the text width. */
@Composable
internal fun AnimatedContentScope.BookMotion(id: Int, content: @Composable () -> Unit) {
    val covers = LocalShelfCovers.current
    val source = remember(id) { covers?.get(id) }
    val opening = transition.targetState == EnterExitState.Visible
    val amount = transition.animateFloat(
        transitionSpec = {
            if (targetState == EnterExitState.Visible) tween(395, easing = openEase)
            else tween(310, easing = closeEase)
        }, label = "Book expansion"
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    val shape = remember { RoundedCornerShape(12.dp) }
    Box(Modifier.fillMaxSize().graphicsLayer {
        val t = amount.value.coerceIn(0f, 1f)
        // On return the shelf may have re-sorted. Follow the new cover, if visible.
        val origin = if (opening) source else covers?.get(id) ?: source
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val startX = origin?.center?.x ?: w * .5f
        val startY = origin?.center?.y ?: h * .53f
        val sx = origin?.width?.div(w)?.coerceIn(.06f, .84f) ?: .52f
        val sy = origin?.height?.div(h)?.coerceIn(.04f, .84f) ?: .4f
        translationX = (startX - w * .5f) * (1f - t)
        translationY = (startY - h * .5f) * (1f - t)
        scaleX = sx + (1f - sx) * t
        scaleY = sy + (1f - sy) * t
        alpha = (t * 7f).coerceAtMost(1f)
        this.shape = shape
        clip = t < .999f
        shadowElevation = 36.dp.toPx() * (1f - t) * t
    }) {
        content()
        if (transition.currentState != EnterExitState.Visible || !opening) {
            val library by hiltViewModel<LibraryModel>().state.collectAsStateWithLifecycle()
            val cover = library.books.firstOrNull { it.data.id == id }?.data?.coverImage
            if (cover != null) {
                AsyncCoverImage(uri = cover, contentDescription = null, animationDurationMillis = 0,
                    scale = ContentScale.FillBounds,
                    modifier = Modifier.matchParentSize().graphicsLayer {
                        val turn = ((amount.value - .08f) / .72f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0f, .5f)
                        cameraDistance = size.width * 6f
                        rotationY = -90f * turn
                        // Keep the cover opaque until its edge turns away from the reader.
                        alpha = ((1f - turn) * 24f).coerceIn(0f, 1f)
                    })
            }
        }
    }
}
