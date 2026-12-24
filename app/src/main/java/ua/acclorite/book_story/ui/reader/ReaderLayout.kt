/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.reader

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import ua.acclorite.book_story.presentation.reader.LocalPages
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import ua.acclorite.book_story.R
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.presentation.reader.ReaderEvent
import ua.acclorite.book_story.presentation.reader.model.ReaderFontThickness
import ua.acclorite.book_story.presentation.reader.model.ReaderHorizontalGesture
import ua.acclorite.book_story.presentation.reader.model.ReaderTextAlignment
import ua.acclorite.book_story.ui.common.components.common.AnimatedVisibility
import ua.acclorite.book_story.ui.common.components.common.LazyColumnWithScrollbar
import ua.acclorite.book_story.ui.common.components.common.SelectionContainer
import ua.acclorite.book_story.ui.common.components.common.SpacedItem
import ua.acclorite.book_story.ui.common.helpers.LocalActivity
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.runtime.rememberUpdatedState
import ua.acclorite.book_story.ui.common.helpers.showToast
import ua.acclorite.book_story.ui.reader.model.FontWithName
import ua.acclorite.book_story.ui.theme.model.HorizontalAlignment

@Composable
fun ReaderLayout(
    chapterTitle: String,
    text: List<ReaderText>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    verticalPadding: Dp,
    horizontalGesture: ReaderHorizontalGesture,
    horizontalGestureSensitivity: Dp,
    horizontalGestureAlphaAnim: Boolean,
    horizontalGesturePullAnim: Boolean,
    highlightedReading: Boolean,
    highlightedReadingThickness: FontWeight,
    progress: String,
    progressBar: Boolean,
    progressBarPadding: Dp,
    progressBarAlignment: HorizontalAlignment,
    progressBarFontSize: TextUnit,
    paragraphHeight: Dp,
    sidePadding: Dp,
    backgroundColor: Color,
    fontColor: Color,
    images: Boolean,
    imagesCaptions: Boolean,
    imagesCornersRoundness: Dp,
    imagesAlignment: HorizontalAlignment,
    imagesWidth: Float,
    imagesColorEffects: ColorFilter?,
    fontFamily: FontWithName,
    lineHeight: TextUnit,
    fontThickness: ReaderFontThickness,
    fontStyle: FontStyle,
    chapterTitleAlignment: ReaderTextAlignment,
    textAlignment: ReaderTextAlignment,
    horizontalAlignment: Alignment.Horizontal,
    fontSize: TextUnit,
    letterSpacing: TextUnit,
    paragraphIndentation: TextUnit,
    doubleClickTranslation: Boolean,
    isLoading: Boolean,
    showMenu: Boolean,
    menuVisibility: (ReaderEvent.OnMenuVisibility) -> Unit,
    openShareApp: (ReaderEvent.OnOpenShareApp) -> Unit,
    openWebBrowser: (ReaderEvent.OnOpenWebBrowser) -> Unit,
    openTranslator: (ReaderEvent.OnOpenTranslator) -> Unit,
    openDictionary: (ReaderEvent.OnOpenDictionary) -> Unit
) {
    val activity = LocalActivity.current
    val pages = LocalPages.current
    val toggleMenu = rememberUpdatedState<() -> Unit> {
        menuVisibility(ReaderEvent.OnMenuVisibility(show = !showMenu, saveCheckpoint = true))
    }
    SelectionContainer(
        selectionColors = androidx.compose.runtime.remember(backgroundColor) { paperSelection(backgroundColor) },
        onCopyRequested = {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                activity.getString(R.string.copied)
                    .showToast(context = activity, longToast = false)
            }
        },
        onShareRequested = { textToShare ->
            openShareApp(
                ReaderEvent.OnOpenShareApp(
                    textToShare = textToShare
                )
            )
        },
        onWebSearchRequested = { textToSearch ->
            openWebBrowser(
                ReaderEvent.OnOpenWebBrowser(
                    textToSearch = textToSearch
                )
            )
        },
        onTranslateRequested = { textToTranslate ->
            openTranslator(
                ReaderEvent.OnOpenTranslator(
                    textToTranslate = textToTranslate,
                    translateWholeParagraph = false
                )
            )
        },
        onDictionaryRequested = { textToDefine ->
            openDictionary(
                ReaderEvent.OnOpenDictionary(
                    textToDefine = textToDefine
                )
            )
        }
    ) { toolbarHidden ->
        Column(
            Modifier
                .fillMaxSize()
                .captureReadingPage(!isLoading && !showMenu && toolbarHidden && pages?.curl == null, listState)
                .background(backgroundColor)
                .then(
                    if (!isLoading && toolbarHidden) {
                        Modifier.semantics {
                            onClick { toggleMenu.value(); true }
                        }.pointerInput(listState, horizontalGesture, pages, lineHeight, showMenu) {
                            awaitEachGesture {
                                // Let selection, double-tap translation and scrolling claim their gestures first.
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                                if (up.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis ||
                                    (up.position - down.position).getDistance() > viewConfiguration.touchSlop
                                ) return@awaitEachGesture
                                val x = down.position.x / size.width
                                if (showMenu || horizontalGesture == ReaderHorizontalGesture.OFF ||
                                    x in 0.30f..0.60f || down.position.y < size.height * 0.12f
                                ) toggleMenu.value()
                                else if (pages != null) pages.turn(
                                    (x > 0.60f) != (horizontalGesture == ReaderHorizontalGesture.INVERSE),
                                    down.position.y / size.height.coerceAtLeast(1)
                                )
                            }
                        }
                    } else Modifier
                )
                .then(if (pages == null) Modifier.padding(contentPadding).padding(vertical = verticalPadding)
                    else Modifier)
                .readerHorizontalGesture(
                    horizontalGesture = horizontalGesture,
                    horizontalGestureSensitivity = horizontalGestureSensitivity,
                    isLoading = isLoading
                )
        ) {
            if (pages != null) {
                val body = TextStyle(
                    fontFamily = fontFamily.font, fontWeight = fontThickness.thickness,
                    textAlign = textAlignment.textAlignment, textDirection = TextDirection.Content,
                    textIndent = TextIndent(firstLine = paragraphIndentation),
                    fontStyle = fontStyle, letterSpacing = letterSpacing, fontSize = fontSize,
                    lineHeight = lineHeight, color = fontColor, lineBreak = LineBreak.Paragraph
                )
                // Insets protect the print and folio. The paper itself reaches every screen edge.
                val direction = LocalLayoutDirection.current
                val footerHeight = if (progressBar) with(LocalDensity.current) {
                    maxOf(24f, progressBarFontSize.value * 1.5f).sp.toDp() + progressBarPadding * 2
                } else 0.dp
                val bottom = contentPadding.calculateBottomPadding() + verticalPadding
                val start = contentPadding.calculateStartPadding(direction)
                val end = contentPadding.calculateEndPadding(direction)
                PagedLayout(
                    session = pages, paper = backgroundColor,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    margins = PaddingValues(
                        start = start + sidePadding, end = end + sidePadding,
                        top = contentPadding.calculateTopPadding() + verticalPadding + 12.dp,
                        bottom = bottom + footerHeight + 12.dp
                    ),
                    footer = if (!progressBar) null else { position ->
                        Box(Modifier.padding(start = start, end = end, bottom = bottom).height(footerHeight),
                            contentAlignment = Alignment.Center) {
                            ReaderProgressBar(
                                chapterTitle = pages.source.sections[position.anchor.index].title,
                                progress = position.label, progressBarPadding = progressBarPadding,
                                progressBarAlignment = progressBarAlignment,
                                progressBarFontSize = progressBarFontSize,
                                fontColor = fontColor, sidePadding = sidePadding
                            )
                        }
                    },
                    inverse = horizontalGesture == ReaderHorizontalGesture.INVERSE,
                    deepCurl = horizontalGesturePullAnim, translucent = horizontalGestureAlphaAnim,
                    body = body,
                    title = body.copy(
                        textIndent = null, fontSize = fontSize * 1.35f,
                        fontWeight = FontWeight.Medium, lineHeight = lineHeight * 1.35f,
                        textAlign = chapterTitleAlignment.textAlignment
                    ),
                    gap = paragraphHeight,
                    images = images, captions = imagesCaptions, imageWidth = imagesWidth,
                    imageAlignment = imagesAlignment.alignment, corners = imagesCornersRoundness,
                    effects = imagesColorEffects,
                    highlight = if (highlightedReading) highlightedReadingThickness else null,
                    translate = if (doubleClickTranslation && toolbarHidden) { line ->
                        openTranslator(ReaderEvent.OnOpenTranslator(
                            textToTranslate = line, translateWholeParagraph = true
                        ))
                    } else null,
                    toggle = toggleMenu.value
                )
            } else LazyColumnWithScrollbar(
                state = listState,
                enableScrollbar = false,
                parentModifier = Modifier.weight(1f),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = (WindowInsets.displayCutout.asPaddingValues()
                        .calculateTopPadding() - contentPadding.calculateTopPadding() + paragraphHeight)
                        .coerceAtLeast(18.dp),
                    bottom = (WindowInsets.displayCutout.asPaddingValues()
                        .calculateBottomPadding() + paragraphHeight)
                        .coerceAtLeast(18.dp),
                )
            ) {
                itemsIndexed(
                    text,
                    key = { index, _ -> index }
                ) { index, entry ->
                    val previousEntry = text.getOrNull(index - 1)

                    when {
                        !images && (entry is ReaderText.Image || previousEntry is ReaderText.Image) -> return@itemsIndexed
                        !imagesCaptions && previousEntry is ReaderText.Image -> return@itemsIndexed
                        else -> {
                            SpacedItem(
                                index = index,
                                spacing = paragraphHeight
                            ) {
                                val study = ua.acclorite.book_story.ui.study.LocalStudy.current
                                val marked = if (entry is ReaderText.Text && study != null)
                                    ReaderText.Text(study.decorate(entry.line, index, 0, backgroundColor)) else entry
                                ReaderLayoutText(
                                    index = index,
                                    showMenu = showMenu,
                                    entry = marked,
                                    imagesCornersRoundness = imagesCornersRoundness,
                                    imagesAlignment = imagesAlignment,
                                    imagesWidth = imagesWidth,
                                    imagesColorEffects = imagesColorEffects,
                                    fontFamily = fontFamily,
                                    fontColor = fontColor,
                                    lineHeight = lineHeight,
                                    fontThickness = fontThickness,
                                    fontStyle = fontStyle,
                                    chapterTitleAlignment = chapterTitleAlignment,
                                    textAlignment = textAlignment,
                                    horizontalAlignment = horizontalAlignment,
                                    fontSize = fontSize,
                                    letterSpacing = letterSpacing,
                                    sidePadding = sidePadding,
                                    paragraphIndentation = paragraphIndentation,
                                    doubleClickTranslation = doubleClickTranslation,
                                    highlightedReading = highlightedReading,
                                    highlightedReadingThickness = highlightedReadingThickness,
                                    toolbarHidden = toolbarHidden,
                                    openTranslator = openTranslator,
                                    menuVisibility = menuVisibility
                                )
                            }
                        }
                    }
                }
            }

            if (pages == null) AnimatedVisibility(
                visible = !showMenu && progressBar,
                enter = slideInVertically { it } + expandVertically(),
                exit = slideOutVertically { it } + shrinkVertically()
            ) {
                ReaderProgressBar(
                    chapterTitle = chapterTitle,
                    progress = progress,
                    progressBarPadding = progressBarPadding,
                    progressBarAlignment = progressBarAlignment,
                    progressBarFontSize = progressBarFontSize,
                    fontColor = fontColor,
                    sidePadding = sidePadding
                )
            }
        }
    }
}