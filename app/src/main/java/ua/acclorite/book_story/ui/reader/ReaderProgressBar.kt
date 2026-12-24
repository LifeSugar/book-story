/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import ua.acclorite.book_story.ui.common.components.common.StyledText
import ua.acclorite.book_story.ui.theme.model.HorizontalAlignment

@Composable
fun ReaderProgressBar(
    chapterTitle: String,
    progress: String,
    progressBarPadding: Dp,
    progressBarAlignment: HorizontalAlignment,
    progressBarFontSize: TextUnit,
    fontColor: Color,
    sidePadding: Dp
) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(
                horizontal = sidePadding,
                vertical = progressBarPadding
            ),
        contentAlignment = progressBarAlignment.alignment
    ) {
        DisableSelection {
            val style = LocalTextStyle.current.copy(
                color = fontColor.copy(alpha = 0.68f),
                fontSize = progressBarFontSize
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (progressBarAlignment == HorizontalAlignment.END) {
                    Text(
                        text = chapterTitle,
                        modifier = Modifier.weight(1f).padding(end = 16.dp),
                        style = style,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StyledText(text = progress, style = style, maxLines = 1)
            }
        }
    }
}
