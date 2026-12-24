// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.reader

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import ua.acclorite.book_story.presentation.reader.LocalPages
import ua.acclorite.book_story.R
import ua.acclorite.book_story.data.paging.ReadingCache
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.presentation.reader.ReaderState
import ua.acclorite.book_story.ui.common.helpers.LocalSettings
import ua.acclorite.book_story.ui.study.LocalStudy

private data class Frame(val cache: ReadingCache, val book: Book, val layout: Int, val paged: Boolean)
private val LocalFrame = compositionLocalOf<Frame?> { null }

@Composable
internal fun ReadingPreview(
    bookId: Int, reader: ReaderState, cache: ReadingCache, paper: Color, ink: Color,
    content: @Composable () -> Unit
) {
    val config = LocalConfiguration.current
    val prefs = LocalSettings.current
    // Use durable values, never object identity, for compatibility across process restarts.
    val layout = with(prefs) {
        listOf(config.screenWidthDp, config.screenHeightDp, config.densityDpi, config.fontScale,
            fontFamily.value.id, fontSize.value, lineHeight.value, fontThickness.value.name, italic.value,
            paragraphHeight.value, paragraphIndentation.value, letterSpacing.value, textAlignment.value.name,
            chapterTitleAlignment.value.name, sidePadding.value, verticalPadding.value, highlightedReading.value,
            highlightedReadingThickness.value, perceptionExpander.value, perceptionExpanderPadding.value,
            horizontalGesture.value.name, progressBar.value, progressBarPadding.value, progressBarFontSize.value,
            progressBarAlignment.value.name, images.value, imagesCaptions.value, imagesWidth.value,
            imagesColorEffects.value.name, imagesAlignment.value.name, imagesCornersRoundness.value,
            fullscreen.value, cutoutPadding.value, paper.toArgb(), ink.toArgb()).hashCode()
    }
    val book = reader.book
    val hasPage by remember(reader.pages) {
        derivedStateOf { reader.pages == null || reader.pages.position != null }
    }
    val ready = book.id == bookId && !reader.isLoading && hasPage
    var opened by remember(bookId) { mutableStateOf(false) }
    LaunchedEffect(ready, reader.errorMessage) {
        if (ready || reader.errorMessage != null) opened = true
    }
    // A failed section must expose the retry button even when there is an old preview.
    LaunchedEffect(bookId) { delay(3200); opened = true }
    val frame = if (ready && !reader.lockMenu)
        Frame(cache, book, layout, reader.pages != null) else null
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalFrame provides frame) { content() }
        AnimatedVisibility(visible = !opened, enter = EnterTransition.None, exit = fadeOut(tween(130))) {
            val preview by produceState<Bitmap?>(null, book.id, layout) {
                if (book.id == bookId && !opened) {
                    value = cache.preview(book, layout)
                    if (value != null && ua.acclorite.book_story.BuildConfig.DEBUG)
                        android.util.Log.d("ReadingCache", "Restored matching preview")
                }
            }
            Box(Modifier.fillMaxSize().background(paper), contentAlignment = Alignment.Center) {
                val saved = preview
                if (saved != null) {
                    Image(saved.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                } else Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(36.dp)) {
                    Image(painterResource(R.drawable.leaf_mark), null, Modifier.size(42.dp))
                    Text(book.title.substringBefore(": "), color = ink, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** Record one frame of the reading surface, not the Android window or any overlaid UI. */
@Composable
internal fun Modifier.captureReadingPage(allowed: Boolean, list: LazyListState): Modifier {
    val layer = rememberGraphicsLayer()
    val frame = LocalFrame.current ?: return this
    val study = LocalStudy.current
    if (!allowed || study?.request != null || study?.shelf == true) return this
    if (!frame.paged && (list.isScrollInProgress || list.firstVisibleItemIndex != frame.book.scrollIndex ||
            list.firstVisibleItemScrollOffset != frame.book.scrollOffset)) return this
    var request by remember(frame, study?.marks) { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    val pages = LocalPages.current
    LaunchedEffect(frame, study?.marks, pages) {
        // A fold suspends capture without invalidating the whole reader on each pointer event.
        snapshotFlow {
            if (pages == null) true else {
                val anchor = pages.position?.anchor
                pages.ready && pages.curl == null && anchor != null &&
                    anchor.index == frame.book.scrollIndex && anchor.offset.inv() == frame.book.scrollOffset
            }
        }.collectLatest { idle ->
            if (!idle) return@collectLatest
            delay(580) // Skip bitmap capture during a run of rapid turns.
            try {
                val drawn = CompletableDeferred<Unit>()
                request = drawn
                drawn.await()
                withFrameNanos { }
                val bitmap = layer.toImageBitmap().asAndroidBitmap()
                request = null
                frame.cache.store(frame.book, frame.layout, bitmap)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                // Some software renderers cannot export a layer. The character anchor still works.
            } finally {
                request = null
            }
        }
    }
    return drawWithContent {
        val pending = request
        if (pending == null || pending.isCompleted) drawContent()
        else {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            pending.complete(Unit)
        }
    }
}
