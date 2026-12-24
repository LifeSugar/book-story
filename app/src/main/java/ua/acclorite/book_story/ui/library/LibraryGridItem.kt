/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.library

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import ua.acclorite.book_story.R
import ua.acclorite.book_story.core.helpers.calculateProgress
import ua.acclorite.book_story.presentation.library.model.LibraryTitlePosition
import ua.acclorite.book_story.presentation.library.model.SelectableBook
import ua.acclorite.book_story.ui.common.components.common.AsyncCoverImage

@Composable
fun LibraryGridItem(
    book: SelectableBook,
    hasSelectedItems: Boolean,
    titlePosition: LibraryTitlePosition,
    readButton: Boolean,
    showProgress: Boolean,
    selectBook: (select: Boolean?) -> Unit,
    navigateToBookInfo: () -> Unit,
    navigateToReader: () -> Unit
) {
    val data = book.data
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 6.dp, bottomEnd = 4.dp)
    val progress = data.progress.coerceIn(0f, 1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val height = shelfCoverHeight(maxWidth)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(height).aspectRatio(.685f)
                .shadow(3.dp, shape, clip = false).clip(shape)
                .background(if (data.id % 2 == 0) Color(0xFFE0E0E0) else Color(0xFF383838))
                .combinedClickable(
                    onClick = { if (hasSelectedItems) selectBook(null) else if (readButton) navigateToReader() else navigateToBookInfo() },
                    onLongClick = { selectBook(if (hasSelectedItems) null else true) }
                ).semantics {
                    contentDescription = data.title
                    onClick(label = if (readButton) "继续阅读" else "查看详情", action = null)
                }) {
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
                data.coverImage?.let { AsyncCoverImage(uri = it, modifier = Modifier.fillMaxSize()) }
                // Spine channel, raised edge and a fine paper edge.
                Box(Modifier.matchParentSize().drawBehind {
                    val fold = 10.dp.toPx().coerceAtMost(size.width / 8f)
                    drawRect(Brush.horizontalGradient(0f to Color.Black.copy(.26f),
                        .28f to Color.White.copy(.21f), .64f to Color.Transparent,
                        .78f to Color.Black.copy(.2f), .9f to Color.White.copy(.16f),
                        1f to Color.Transparent, endX = fold))
                    drawLine(Color.White.copy(.44f), Offset(size.width - 3, 0f),
                        Offset(size.width - 3, size.height), 2f)
                    drawLine(Color.Black.copy(.28f), Offset(0f, size.height), Offset(size.width, size.height), 3f)
                })
                if (book.selected) {
                    Box(Modifier.matchParentSize().background(Color.Black.copy(.5f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.CheckCircle, "已选中", Modifier.size(36.dp), tint = Color.White)
                    }
                } else if (titlePosition == LibraryTitlePosition.INSIDE && data.coverImage != null) {
                    Text(data.title, Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(.7f))
                        .padding(6.dp), color = Color.White, fontSize = 12.sp, lineHeight = 16.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Ledge()
            Column(Modifier.fillMaxWidth().clickable {
                if (hasSelectedItems) selectBook(null) else navigateToBookInfo()
            }.padding(horizontal = 12.dp).heightIn(min = 50.dp)) {
                if (titlePosition == LibraryTitlePosition.BELOW) {
                    Text(data.title.substringBefore(": ").substringBefore("："), maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp,
                        fontWeight = FontWeight.Medium, lineHeight = 21.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showProgress) {
                        Text("${progress.calculateProgress(1)}%", color = colors.onSurfaceVariant,
                            fontSize = 12.sp, lineHeight = 18.sp)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f).height(2.dp).background(colors.onSurface.copy(.11f))) {
                            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(colors.onSurface))
                        }
                    } else Spacer(Modifier.weight(1f))
                    Icon(Icons.Outlined.MoreHoriz, "书籍详情", Modifier.padding(start = 9.dp).size(20.dp),
                        tint = colors.onSurfaceVariant)
                }
            }
        }
    }
}
