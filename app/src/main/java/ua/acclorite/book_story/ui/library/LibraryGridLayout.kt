// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.library

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.*
import ua.acclorite.book_story.presentation.browse.BrowseScreen
import ua.acclorite.book_story.presentation.library.model.SelectableBook
import ua.acclorite.book_story.ui.navigator.LocalNavigator

// Keep covers at the same scale as books are added, filtered or moved to a category.
internal fun shelfColumns(width: Dp, automatic: Boolean, requested: Int): Int = when {
    !automatic && requested > 0 -> requested.coerceAtMost(10)
    width < 600.dp -> 3
    else -> (width / 150.dp).toInt().coerceIn(4, 10)
}

internal fun shelfCoverHeight(column: Dp) = (column * .92f).coerceAtMost(215.dp)

@Composable
fun LibraryGridLayout(
    books: List<SelectableBook>,
    gridSize: Int,
    autoGridSize: Boolean,
    itemContent: @Composable (book: SelectableBook) -> Unit
) {
    if (books.isEmpty()) return
    val nav = LocalNavigator.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = shelfColumns(maxWidth, autoGridSize, gridSize)
        val height = shelfCoverHeight(maxWidth / columns)
        val rows = (books.size + columns - 1) / columns
        // Only add empty shelves that fit the viewport. Extra shelves should never force scrolling.
        val shelves = maxOf(rows, ((maxHeight - 20.dp) / (height + 39.dp)).toInt())
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(shelves, key = { books.getOrNull(it * columns)?.data?.id?.toLong() ?: -1L - it }) { row ->
                Row(Modifier.fillMaxWidth().padding(top = 29.dp), verticalAlignment = Alignment.Top) {
                    repeat(columns) { col ->
                        val index = row * columns + col
                        val book = books.getOrNull(index)
                        Box(Modifier.weight(1f)) {
                            if (book != null) {
                                key(book.data.id) { itemContent(book) }
                            } else {
                                Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
                                    if (index == books.size && row < rows && books.none { it.selected }) {
                                        Column(
                                            Modifier.clickable(role = Role.Button) {
                                                nav.push(BrowseScreen, saveInBackStack = false)
                                            }.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(Icons.Outlined.Add, null, Modifier.size(26.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(.8f))
                                            Text("添加书籍", fontSize = 11.5.sp, maxLines = 1,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // A continuous ledge sits directly below the covers, even in an incomplete row.
                Ledge()
            }
        }
    }
}
