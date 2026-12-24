// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.library

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import ua.acclorite.book_story.R
import ua.acclorite.book_story.domain.model.library.Category
import ua.acclorite.book_story.presentation.library.model.SelectableBook

@Composable
internal fun CabinetName() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.leaf_mark), null, Modifier.size(30.dp))
        Spacer(Modifier.width(8.dp))
        Text("书柜", fontSize = 23.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, maxLines = 1)
    }
}

@Composable
internal fun ShelfButton(image: ImageVector, label: String, click: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val base = MaterialTheme.colorScheme.surface
    val dark = base.luminance() < .5f
    Box(Modifier.size(46.dp).clickable(source, null, role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center) {
        Box(Modifier.size(35.dp).drawBehind {
            val r = size.width * .5f
            val d = if (pressed) -1.dp.toPx() else 1.dp.toPx()
            drawCircle(Color.White.copy(if (dark) .08f else .85f), r, center - Offset(d, d))
            drawCircle(Color.Black.copy(if (dark) .42f else .095f), r, center + Offset(d, d))
            drawCircle(base, r)
        }, contentAlignment = Alignment.Center) {
            Icon(image, label, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun CabinetCategories(
    categories: List<Pair<Category, List<SelectableBook>>>, pager: PagerState,
    tabs: Boolean, count: Boolean, onFilter: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val current = pager.currentPage
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(current, categories.size) {
        if (tabs && current in categories.indices) state.animateScrollToItem(current)
    }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(Modifier.weight(1f), state = state, horizontalArrangement = Arrangement.spacedBy(21.dp)) {
            itemsIndexed(categories, key = { _, c -> c.first.id }) { i, category ->
                if (!tabs && i != current) return@itemsIndexed
                val selected = i == current
                val ink = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                Row(Modifier.height(46.dp).clickable(enabled = categories.size > 1) {
                    scope.launch { pager.animateScrollToPage(i) }
                }, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (categories.size == 1 && category.first.id == -1) "全部藏书" else category.first.title,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 14.sp, color = ink)
                    if (count) Text("  " + category.second.size, fontSize = 13.sp, color = ink.copy(.66f))
                }
            }
        }
        IconButton(onClick = onFilter) {
            Icon(Icons.Outlined.Tune, "排序与筛选", Modifier.size(20.dp))
        }
    }
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    HorizontalDivider(color = Color.Black.copy(if (dark) .55f else .1f))
    HorizontalDivider(color = Color.White.copy(if (dark) .055f else .75f))
}

// A fine highlight and a short shadow separate the rows.
@Composable
internal fun Ledge() {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    Box(Modifier.fillMaxWidth().padding(horizontal = 7.dp).height(10.dp).drawBehind {
        val face = 2.5.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(
            Color.Black.copy(if (dark) .32f else .105f), Color.Transparent
        ), face, size.height), topLeft = Offset(0f, face),
            size = size.copy(height = (size.height - face).coerceAtLeast(0f)))
        drawRect(if (dark) Color(0xFF262626) else Color(0xFFF5F5F5),
            size = size.copy(height = face))
        drawLine(Color.White.copy(if (dark) .12f else .9f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
        drawLine(Color.Black.copy(.08f), Offset(0f, face), Offset(size.width, face), 1f)
    })
}
