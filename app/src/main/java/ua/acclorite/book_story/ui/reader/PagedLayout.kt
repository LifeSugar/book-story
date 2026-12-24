// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.reader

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
    translate: ((String) -> Unit)?, toggle: () -> Unit, paper: Color = Color.White,
    margins: PaddingValues = PaddingValues(0.dp), inverse: Boolean = false,
    deepCurl: Boolean = false, translucent: Boolean = false,
    footer: (@Composable (PagePosition) -> Unit)? = null
) {
    val request = session.target
    val density = LocalDensity.current
    // Each paragraph is measured once per typeset section. The three-section cache below
    // owns those results, so avoid an additional, mutable paragraph cache on this worker.
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val typesetter = remember { Dispatchers.Default.limitedParallelism(1) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        val width = constraints.maxWidth - with(density) {
            margins.calculateLeftPadding(direction).roundToPx() + margins.calculateRightPadding(direction).roundToPx()
        }
        val height = constraints.maxHeight - with(density) {
            margins.calculateTopPadding().roundToPx() + margins.calculateBottomPadding().roundToPx()
        }
        if (width <= 0 || height <= 0) return@BoxWithConstraints
        val metrics = Metrics(width, height, density, body, title,
            with(density) { gap.roundToPx() }, images, captions, imageWidth, highlight)
        val cache = remember(session, metrics, measurer) { mutableStateMapOf<Int, Sheets>() }
        var retry by remember { mutableIntStateOf(0) }
        var failed by remember(session, request, retry) { mutableStateOf(false) }
        LaunchedEffect(session, metrics, measurer, request.section, retry) {
            val section = request.section
            suspend fun load(i: Int) {
                if (i in cache || i !in session.source.sections.indices) return
                val entries = session.source.load(i)
                val result = withContext(typesetter) { composeSheets(entries, metrics, measurer) }
                ensureActive()
                cache[i] = result
            }
            cache.keys.retainAll(setOf(section - 1, section, section + 1))
            try {
                load(section)
            } catch (e: Exception) {
                ensureActive()
                android.util.Log.e("Leaf", "Section read failed", e)
                failed = true
                return@LaunchedEffect
            }
            // The two neighbours are enough for a live preview in either direction.
            delay(420)
            for (i in listOf(section + 1, section - 1)) {
                try { load(i) } catch (e: Exception) { ensureActive() }
            }
        }
        val turn = session.curl
        val waiting = request.section !in cache
        // Keep the existing page on screen until the next section is typeset.
        val current = if (waiting && !failed && turn != null) turn.from else request
        val book = cache[current.section]
        if (book == null) {
            if (failed) TextButton(onClick = { retry++ }) {
                Text(stringResource(R.string.error_could_not_get_text) + " ↻", color = body.color)
            } else CircularProgressIndicator(color = body.color)
            return@BoxWithConstraints
        }
        val page = book.page(current)
        val study = LocalStudy.current
        val pieces = remember(book, page) {
            book.breaks.pages[page].mapNotNull { slice ->
                val item = book.items[slice.item]
                val line = item.text?.text ?: return@mapNotNull null
                Piece(current.section, slice.start,
                    line.substring(slice.start - item.origin, slice.end - item.origin))
            }
        }
        // Reuse the rendered section's exact offsets, including separators and hidden images.
        val blocks = remember(book, current.section) {
            book.items.mapNotNull { item ->
                item.text?.let { Piece(current.section, item.origin, it.text) }
            }
        }
        SideEffect {
            study?.page = pieces
            study?.sectionBlocks = blocks
        }
        LaunchedEffect(book, request, page, waiting) {
            if (!waiting) session.commit(request, book.starts, page, book.length)
        }
        val visible = VisiblePage(current.section, page, book)
        fun lookup(target: PageTarget): VisiblePage? = cache[target.section]?.let {
            VisiblePage(target.section, it.page(target), it)
        }
        val from = turn?.let { lookup(it.from) }
        val to = turn?.let { lookup(it.to) }
        val peeling = turn?.forward != inverse
        val stack = when {
            from == null || to == null || from == to -> listOf(visible)
            peeling -> listOf(to, from)
            else -> listOf(from, to)
        }
        if (!waiting && turn != null) AnimatePaperTurn(session, turn)
        Box(Modifier.fillMaxSize().clipToBounds().semantics {
            pageLeft { session.turn(inverse) }
            pageRight { session.turn(!inverse) }
        }) {
            // The lower page remains stationary. Only the moving sheet gets a layer.
            for (shown in stack) key(shown) {
                val active = shown == visible
                val sheet = if (stack.size == 2 && shown == stack.last())
                    Modifier.paperFold(requireNotNull(turn), peeling, paper, deepCurl, translucent)
                else Modifier
                val render: @Composable () -> Unit = {
                    Box(Modifier.fillMaxSize().then(sheet).background(paper)) {
                        Box(Modifier.fillMaxSize().padding(margins).clipToBounds()) {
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
                                    val marked = study?.decorate(value, shown.section, item.origin, paper) ?: value
                                    if (active) {
                                        val anchor = rememberTextAnchor(shown.section, item.origin)
                                        BasicText(text = marked, style = item.style,
                                            onTextLayout = { anchor.layout = it },
                                            modifier = modifier.selectionAnchor(anchor))
                                    } else {
                                        // An outgoing page must never intercept the next long press.
                                        BasicText(text = marked, style = item.style, modifier = modifier)
                                    }
                                }
                            }
                        }
                        if (footer != null) Box(Modifier.align(Alignment.BottomCenter)) {
                            footer(session.positionAt(shown.section, shown.sheets.starts, shown.index, shown.sheets.length))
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
