/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ua.acclorite.book_story.R
import ua.acclorite.book_story.ui.navigator.coverOrigin
import ua.acclorite.book_story.presentation.library.model.SelectableBook
import ua.acclorite.book_story.ui.common.components.common.AsyncCoverImage

private val authorLatin = FontFamily(Font(R.font.leaf_tinos))
private val authorChinese = FontFamily(Font(R.font.leaf_zhuque))

@Composable
fun LibraryListItem(
    book: SelectableBook,
    showProgress: Boolean,
    active: Boolean
) {
    var ratio by rememberSaveable(book.data.coverImage) { mutableFloatStateOf(.685f) }
    val backgroundColor = when {
        book.selected -> MaterialTheme.colorScheme.secondaryContainer
        active -> MaterialTheme.colorScheme.onSurface.copy(alpha = .07f)
        else -> Color.Transparent
    }
    val fontColor = if (book.selected) MaterialTheme.colorScheme.onSecondaryContainer
    else MaterialTheme.colorScheme.onSurface

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(backgroundColor)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp, 50.dp), contentAlignment = Alignment.Center) {
            val width = minOf(50.dp * ratio, 44.dp)
            Box(Modifier.size(width, minOf(50.dp, width / ratio)).coverOrigin(book.data.id)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                if (book.data.coverImage != null) {
                    AsyncCoverImage(uri = book.data.coverImage, modifier = Modifier.fillMaxSize()) {
                        if (it.isFinite() && it > 0f) ratio = it
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = stringResource(id = R.string.cover_image_not_found_content_desc),
                        modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.7f).aspectRatio(1f),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showProgress) CoverProgress(book.data.progress, thumbnail = true)
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        val author = book.data.author.asString()
        val titleStyle = MaterialTheme.typography.bodyLarge
        val secondary = if (author.any { it in '\u3400'..'\u9fff' }) authorChinese else authorLatin
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = book.data.title,
                color = fontColor,
                style = titleStyle.copy(fontSize = 15.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
            )
            if (author.isNotBlank()) Text(
                text = author,
                fontFamily = if (titleStyle.fontFamily == secondary) FontFamily.SansSerif else secondary,
                fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal,
                color = if (book.selected) fontColor.copy(.80f) else MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
            )
        }
    }
}
