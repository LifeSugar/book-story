/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.remember
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ua.acclorite.book_story.ui.study.selectionAnchor
import ua.acclorite.book_story.ui.study.rememberTextAnchor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import ua.acclorite.book_story.domain.model.reader.ReaderText.Text
import ua.acclorite.book_story.presentation.reader.ReaderEvent
import ua.acclorite.book_story.presentation.reader.model.ReaderFontThickness
import ua.acclorite.book_story.presentation.reader.model.ReaderTextAlignment
import ua.acclorite.book_story.ui.common.helpers.noRippleClickable
import ua.acclorite.book_story.ui.reader.model.FontWithName

@Composable
fun LazyItemScope.ReaderLayoutTextParagraph(
    index: Int,
    paragraph: Text,
    showMenu: Boolean,
    fontFamily: FontWithName,
    fontColor: Color,
    lineHeight: TextUnit,
    fontThickness: ReaderFontThickness,
    fontStyle: FontStyle,
    textAlignment: ReaderTextAlignment,
    horizontalAlignment: Alignment.Horizontal,
    fontSize: TextUnit,
    letterSpacing: TextUnit,
    sidePadding: Dp,
    paragraphIndentation: TextUnit,
    doubleClickTranslation: Boolean,
    highlightedReading: Boolean,
    highlightedReadingThickness: FontWeight,
    toolbarHidden: Boolean,
    openTranslator: (ReaderEvent.OnOpenTranslator) -> Unit,
    menuVisibility: (ReaderEvent.OnMenuVisibility) -> Unit
) {
    Column(
        modifier = Modifier
            .animateItem(fadeInSpec = null, fadeOutSpec = null)
            .fillMaxWidth()
            .padding(horizontal = sidePadding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = horizontalAlignment
    ) {
        val anchor = rememberTextAnchor(index, 0)
        val style = TextStyle(
            fontFamily = fontFamily.font,
            fontWeight = fontThickness.thickness,
            textAlign = textAlignment.textAlignment,
            textIndent = TextIndent(firstLine = paragraphIndentation),
            fontStyle = fontStyle,
            letterSpacing = letterSpacing,
            fontSize = fontSize,
            lineHeight = lineHeight,
            color = fontColor,
            lineBreak = LineBreak.Paragraph,
            textDirection = TextDirection.Content
        )
        val measurer = rememberTextMeasurer(cacheSize = 2)
        BoxWithConstraints {
            val width = constraints.maxWidth
            val layout = remember(paragraph.line, style, width, measurer, highlightedReading, highlightedReadingThickness) {
                val value = paragraph.line.readingEmphasis(if (highlightedReading) highlightedReadingThickness else null)
                measurer.readerLayout(value, style, width)
            }
            BasicText(
                text = layout.layoutInput.text,
                style = layout.layoutInput.style,
                onTextLayout = { anchor.layout = it },
                modifier = Modifier.selectionAnchor(anchor).then(
                    if (doubleClickTranslation && toolbarHidden) {
                        Modifier.noRippleClickable(
                            onDoubleClick = {
                                openTranslator(
                                    ReaderEvent.OnOpenTranslator(
                                        textToTranslate = paragraph.line.text,
                                        translateWholeParagraph = true
                                    )
                                )
                            },
                            onClick = {
                                menuVisibility(
                                    ReaderEvent.OnMenuVisibility(
                                        show = !showMenu,
                                        saveCheckpoint = true
                                    )
                                )
                            }
                        )
                    } else Modifier
                )
            )
        }
    }
}
