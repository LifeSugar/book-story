// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.study

import android.content.Context
import android.os.Parcelable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import ua.acclorite.book_story.R
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.presentation.library.LibraryModel
import ua.acclorite.book_story.presentation.navigator.Screen
import ua.acclorite.book_story.ui.navigator.LocalNavigator

// The widget and vocabulary screen use exactly the same book-local entries. No second index.
internal fun savedVocabulary(context: Context, path: String): Sequence<Mark> =
    markStorage(context, path).all.values.asSequence().filterIsInstance<String>()
        .filter { it.contains("\"words\"") }
        .mapNotNull { runCatching { Mark.parse(it) }.getOrNull() }
        .filter { it.words.isNotEmpty() && it.quote.isNotBlank() }

private data class VocabularyItem(val book: Book, val mark: Mark) {
    fun matches(query: String) = mark.quote.contains(query, true) || book.title.contains(query, true) ||
        mark.chapter.contains(query, true) || mark.words.any { it.matches(query) }
}

@Parcelize
internal object VocabularyScreen : Screen, Parcelable {
    @Composable
    override fun Content() {
        val context = LocalContext.current.applicationContext
        val nav = LocalNavigator.current
        val library = hiltViewModel<LibraryModel>()
        val entries by produceState<List<VocabularyItem>?>(null, library) {
            val books = library.state.first { !it.isLoading }.books
            value = withContext(Dispatchers.IO) {
                books.flatMap { book ->
                    ensureActive()
                    savedVocabulary(context, book.data.filePath).map { VocabularyItem(book.data, it) }
                }.sortedBy { it.mark.quote.lowercase() }
            }
        }
        var query by rememberSaveable { mutableStateOf("") }
        val results = remember(entries, query) {
            val search = query.trim()
            entries.orEmpty().filter { search.isEmpty() || it.matches(search) }
        }
        val colors = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton({ nav.pop() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") }
                Text(stringResource(R.string.shortcut_words), style = MaterialTheme.typography.titleLarge)
            }
            when {
                entries == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
                entries.isNullOrEmpty() -> Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.Bookmarks, null, Modifier.size(36.dp), tint = colors.onSurfaceVariant)
                    Spacer(Modifier.height(18.dp))
                    Text("还没有收藏的生词", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("长按单词查词，点书签收藏。\n释义和原文都保存在本机。", textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(18.dp))
                    FilledTonalButton(onClick = { nav.pop() }) { Text("回到书柜") }
                    Spacer(Modifier.height(76.dp))
                }
                else -> {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        singleLine = true, shape = MaterialTheme.shapes.large,
                        placeholder = { Text("搜索单词、释义、原文或书名") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) })
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        if (results.isEmpty()) item { Text("没有匹配的词条", color = colors.onSurfaceVariant) }
                        items(results, key = { "${it.book.id}:${it.mark.id}" }) { (book, mark) ->
                            Column {
                                Text(mark.quote, style = MaterialTheme.typography.titleLarge)
                                Text(listOf(book.title, mark.chapter).filter(String::isNotBlank).joinToString("  ·  "),
                                    Modifier.padding(top = 4.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                mark.words.forEach { word -> key(word.language) { LocalWord(word) } }
                            }
                        }
                    }
                }
            }
        }
    }
}
