// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.reader

import androidx.compose.animation.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import ua.acclorite.book_story.ui.study.selectionAnchor
import ua.acclorite.book_story.ui.study.LocalStudy
import ua.acclorite.book_story.ui.study.Piece
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import ua.acclorite.book_story.ui.study.rememberTextAnchor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import ua.acclorite.book_story.R
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.presentation.reader.*
import ua.acclorite.book_story.ui.common.helpers.noRippleClickable
import kotlin.math.roundToInt

internal data class SheetItem(
    val origin: Int, val text: AnnotatedString?, val style: TextStyle,
    val image: ReaderText.Image? = null, val paragraph: String? = null
)

internal class Sheets(
    val items: List<SheetItem>, val breaks: PageBreaks, val length: Int
) {
    val starts = breaks.starts
    fun page(target: PageTarget): Int {
        val offset = target.fraction?.let { (length * it).toInt() } ?: target.character
        val found = starts.binarySearch(offset)
        return (if (found < 0) -found - 2 else found).coerceIn(starts.indices)
    }
}

internal data class Metrics(
    val width: Int, val height: Int, val density: Density,
    val body: TextStyle, val title: TextStyle, val gap: Int,
    val images: Boolean, val captions: Boolean, val imageWidth: Float,
    val highlight: FontWeight?
)

internal suspend fun composeSheets(
    entries: List<ReaderText>, m: Metrics, measurer: TextMeasurer
): Sheets {
    val items = ArrayList<SheetItem>()
    val breaks = PageBreaks(m.height)
    var offset = 0
    var tick = System.nanoTime()
    val titleGap = with(m.density) { 24.dp.roundToPx() }
    val lineHeight = with(m.density) { m.body.lineHeight.roundToPx() }
    for ((index, entry) in entries.withIndex()) {
        if (System.nanoTime() - tick > 5_000_000L) {
            yield()
            tick = System.nanoTime()
        }
        val origin = offset
        offset += if (entry is ReaderText.Text) entry.line.length + 1 else 1
        val item = items.size
        if (entry is ReaderText.Image) {
            if (!m.images) continue
            val h = (m.width * m.imageWidth * entry.imageBitmap.height /
                entry.imageBitmap.width).roundToInt().coerceIn(1, m.height)
            items.add(SheetItem(origin, null, m.body, entry))
            breaks.add(item, origin, offset, 0, h, m.gap)
            continue
        }
        if (entry is ReaderText.Text && (!m.images || !m.captions) &&
            entries.getOrNull(index - 1) is ReaderText.Image) continue
        val title = entry is ReaderText.Chapter
        val style = when (entry) {
            is ReaderText.Chapter -> m.title
            is ReaderText.Separator -> m.body.copy(textAlign = TextAlign.Center, textIndent = null)
            else -> m.body
        }
        val text = when (entry) {
            is ReaderText.Text -> entry.line.readingEmphasis(m.highlight)
            is ReaderText.Chapter -> AnnotatedString(entry.title)
            else -> AnnotatedString("·   ·   ·")
        }
        if (entry !is ReaderText.Text) offset += text.length
        val result = measurer.readerLayout(text, style, m.width)
        items.add(SheetItem(origin, result.layoutInput.text, result.layoutInput.style,
            paragraph = (entry as? ReaderText.Text)?.line?.text))
        for (line in 0 until result.lineCount) {
            val gap = when {
                line > 0 -> 0
                title || entries.getOrNull(index - 1) is ReaderText.Chapter -> titleGap
                else -> m.gap
            }
            breaks.add(item, origin + result.getLineStart(line), origin + result.getLineEnd(line),
                result.getLineTop(line).roundToInt(), result.getLineBottom(line).roundToInt(),
                gap, if (title && line == result.lineCount - 1) lineHeight + titleGap else 0)
        }
    }
    if (items.isEmpty()) return composeSheets(listOf(ReaderText.Separator), m, measurer)
    return Sheets(items, breaks, offset)
}

private data class VisiblePage(val section: Int, val index: Int, val sheets: Sheets)

@Composable
internal fun PagedLayout(
    session: PageSession, modifier: Modifier, body: TextStyle, title: TextStyle,
    gap: Dp, images: Boolean, captions: Boolean, imageWidth: Float, imageAlignment: Alignment,
    corners: Dp, effects: ColorFilter?, highlight: FontWeight?,
    translate: ((String) -> Unit)?, toggle: () -> Unit, paper: Color = Color.White
) {
    val request = session.target
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        if (constraints.maxWidth <= 0 || constraints.maxHeight <= 0) return@BoxWithConstraints
        val metrics = Metrics(constraints.maxWidth, constraints.maxHeight, density, body, title,
            with(density) { gap.roundToPx() }, images, captions, imageWidth, highlight)
        val cache = remember(session, metrics, measurer) { LinkedHashMap<Int, Sheets>() }
        var retry by remember { mutableIntStateOf(0) }
        var failed by remember(session, request, retry) { mutableStateOf(false) }
        var sheets by remember(session, metrics, measurer, request.section) {
            mutableStateOf(cache[request.section])
        }
        LaunchedEffect(session, metrics, measurer, request.section, retry) {
            val section = request.section
            suspend fun get(i: Int): Sheets {
                cache.remove(i)?.let { cache[i] = it; return it }
                val result = composeSheets(session.source.load(i), metrics, measurer)
                ensureActive()
                cache[i] = result
                while (cache.size > 3) cache.remove(cache.keys.first())
                return result
            }
            try {
                sheets = get(section)
            } catch (e: Exception) {
                ensureActive()
                android.util.Log.e("Leaf", "Section read failed", e)
                failed = true
                return@LaunchedEffect
            }
            // Only warm the next section; never walk through the rest of the book.
            delay(250)
            if (section < session.source.sections.lastIndex) {
                try { get(section + 1) } catch (e: Exception) { ensureActive() }
            }
        }
        val book = sheets
        if (book == null) {
            if (failed) TextButton(onClick = { retry++ }) {
                Text(stringResource(R.string.error_could_not_get_text) + " ↻", color = body.color)
            } else CircularProgressIndicator(color = body.color)
            return@BoxWithConstraints
        }
        val page = book.page(request)
        val study = LocalStudy.current
        val pieces = remember(book, page) {
            book.breaks.pages[page].mapNotNull { slice ->
                val item = book.items[slice.item]
                val line = item.text?.text ?: return@mapNotNull null
                Piece(request.section, slice.start,
                    line.substring(slice.start - item.origin, slice.end - item.origin))
            }
        }
        // Reuse the rendered section's exact offsets, including separators and hidden images.
        val blocks = remember(book, request.section) {
            book.items.mapNotNull { item ->
                item.text?.let { Piece(request.section, item.origin, it.text) }
            }
        }
        SideEffect {
            study?.page = pieces
            study?.sectionBlocks = blocks
        }
        LaunchedEffect(book, request, page) {
            session.commit(request, book.starts, page, book.length)
        }
        val visible = VisiblePage(request.section, page, book)
        val motion = session.motion
        // State commits independently of the transition. A new tap or reverse turn
        // immediately retargets the current animation, with no input lock or queue.
        key(session, metrics) {
            AnimatedContent(
                targetState = visible, modifier = Modifier.fillMaxSize().clipToBounds().semantics {
                    pageLeft { session.turn(false) }
                    pageRight { session.turn(true) }
                },
                transitionSpec = {
                    if (motion == 0) EnterTransition.None togetherWith ExitTransition.None
                    else {
                        val easing = CubicBezierEasing(.22f, .65f, .23f, 1f)
                        val enter = slideInHorizontally(tween(218, easing = easing)) { it * motion }
                        val leave = slideOutHorizontally(tween(218, easing = easing)) { -it * motion }
                        (enter togetherWith leave).using(null)
                    }
                }, label = "Turn page"
            ) { shown ->
                val active = shown == visible
                val render: @Composable () -> Unit = {
                    Box(Modifier.fillMaxSize().clipToBounds().background(paper)) {
                        for (slice in shown.sheets.breaks.pages[shown.index]) {
                            val item = shown.sheets.items[slice.item]
                            val position = Modifier.offset { IntOffset(0, slice.y) }.fillMaxWidth()
                            if (item.image != null) {
                                Box(position.height(with(density) { slice.height.toDp() }), contentAlignment = imageAlignment) {
                                    Image(item.image.imageBitmap, null,
                                        Modifier.fillMaxWidth(imageWidth).fillMaxHeight().clip(RoundedCornerShape(corners)),
                                        colorFilter = effects, contentScale = ContentScale.Fit)
                                }
                            } else {
                                val value = requireNotNull(item.text)
                                // Lay out the original paragraph so justification and indentation never restart.
                                val window = position.clipToBounds().layout { measurable, constraints ->
                                    val child = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                                    layout(child.width, slice.height) { child.place(0, -slice.clipTop) }
                                }.clearAndSetSemantics {
                                    text = value.subSequence(slice.start - item.origin, slice.end - item.origin)
                                }
                                val modifier = if (active && translate != null && item.paragraph != null)
                                    window.noRippleClickable(onClick = toggle, onDoubleClick = { translate(item.paragraph) })
                                else window
                                val anchor = rememberTextAnchor(shown.section, item.origin)
                                val marked = study?.decorate(value, shown.section, item.origin) ?: value
                                BasicText(text = marked, style = item.style,
                                    onTextLayout = { anchor.layout = it },
                                    modifier = modifier.selectionAnchor(anchor))
                            }
                        }
                    }
                }
                if (active) render() else {
                    CompositionLocalProvider(LocalStudy provides null) {
                        DisableSelection { Box(Modifier.clearAndSetSemantics {}) { render() } }
                    }
                }
            }
        }
    }
}
