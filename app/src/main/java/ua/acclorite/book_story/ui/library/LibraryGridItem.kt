/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.library

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import ua.acclorite.book_story.R
import ua.acclorite.book_story.ui.navigator.coverOrigin
import ua.acclorite.book_story.presentation.library.model.SelectableBook
import ua.acclorite.book_story.ui.common.components.common.AsyncCoverImage

@Composable
fun LibraryGridItem(
    book: SelectableBook,
    showProgress: Boolean,
    pressed: Boolean,
    shortcuts: Boolean
) {
    val lift by animateFloatAsState(
        targetValue = when { shortcuts -> 1.035f; pressed -> .956f; else -> 1f },
        animationSpec = spring(dampingRatio = .85f, stiffness = 540f),
        label = "book press"
    )
    val data = book.data
    val shape = RoundedCornerShape(3.dp)
    var ratio by rememberSaveable(data.coverImage) { mutableFloatStateOf(.685f) }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        val height = shelfCoverHeight(maxWidth)
        val width = minOf(height * ratio, maxWidth * .84f)
        // Keep one baseline even if a landscape cover needs less height.
        Spacer(Modifier.height(height))
        Box(Modifier.size(width, minOf(height, width / ratio)).coverOrigin(data.id)
            .graphicsLayer {
                transformOrigin = TransformOrigin(.5f, 1f)
                scaleX = lift
                scaleY = lift
            }
            .shadow(if (shortcuts) 7.dp else 3.dp, shape, clip = false).clip(shape)
            .background(if (data.id % 2 == 0) Color(0xFFE0E0E0) else Color(0xFF383838))
            .semantics { contentDescription = data.title }) {
            val ink = if (data.id % 2 == 0) Color(0xFF282828) else Color(0xFFF1F1F1)
            val coverTitle = data.title.substringBefore(":").substringBefore("：")
            Column(Modifier.fillMaxSize().padding(start = 15.dp, end = 10.dp, top = height * .11f,
                bottom = height * .075f), horizontalAlignment = Alignment.CenterHorizontally) {
                HorizontalDivider(Modifier.fillMaxWidth(.42f), color = ink.copy(.6f))
                Spacer(Modifier.height(height * .06f))
                Text(coverTitle, color = ink, fontSize = (height.value * .093f).coerceIn(12f, 25f).sp,
                    fontFamily = FontFamily(Font(R.font.leaf_literata)), textAlign = TextAlign.Center,
                    lineHeight = (height.value * .12f).coerceIn(15f, 32f).sp,
                    fontWeight = FontWeight.Medium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.weight(1f))
                Text(data.author.asString(), color = ink.copy(.83f), fontSize = 10.sp, lineHeight = 12.sp,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            data.coverImage?.let { uri ->
                AsyncCoverImage(uri = uri, modifier = Modifier.fillMaxSize()) { intrinsicRatio ->
                    if (intrinsicRatio.isFinite() && intrinsicRatio > 0f) ratio = intrinsicRatio
                }
            }
            if (book.selected) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(.5f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.CheckCircle, "已选中", Modifier.size(36.dp), tint = Color.White)
                }
            } else if (showProgress) {
                CoverProgress(data.progress)
            }
        }
    }
}
