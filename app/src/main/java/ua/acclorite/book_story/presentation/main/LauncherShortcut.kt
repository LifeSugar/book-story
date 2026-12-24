// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.presentation.main

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.first
import ua.acclorite.book_story.R
import ua.acclorite.book_story.presentation.browse.BrowseScreen
import ua.acclorite.book_story.presentation.history.HistoryScreen
import ua.acclorite.book_story.presentation.library.LibraryEvent
import ua.acclorite.book_story.presentation.library.LibraryModel
import ua.acclorite.book_story.presentation.library.LibraryScreen
import ua.acclorite.book_story.presentation.reader.ReaderScreen
import ua.acclorite.book_story.ui.navigator.LocalNavigator
import ua.acclorite.book_story.ui.study.VocabularyScreen

internal enum class LauncherShortcut {
    RESUME, SEARCH, WORDS, IMPORT;

    companion object {
        fun from(action: String?) = entries.firstOrNull {
            action == "ua.acclorite.book_story.leaf.${it.name}"
        }
    }
}

// Static Android shortcuts create a new task. Wait for the shelf (including first-run setup)
// and consume the action once, so Back and activity recreation never repeat it.
@Composable
internal fun OpenShortcut(shortcut: LauncherShortcut, library: LibraryModel, consumed: () -> Unit) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    LaunchedEffect(shortcut) {
        if (navigator.lastItem.value != LibraryScreen) return@LaunchedEffect
        when (shortcut) {
            LauncherShortcut.IMPORT -> navigator.push(BrowseScreen, saveInBackStack = false)
            LauncherShortcut.WORDS -> navigator.push(VocabularyScreen)
            LauncherShortcut.SEARCH -> {
                library.state.first { !it.isLoading }
                library.onEvent(LibraryEvent.OnSearchVisibility(true))
            }
            LauncherShortcut.RESUME -> {
                val books = library.state.first { !it.isLoading }.books
                val book = books.maxByOrNull { it.data.lastOpened ?: Long.MIN_VALUE }?.data
                if (book?.lastOpened != null) {
                    // Let the shelf place visible covers before choosing the transition origin.
                    withFrameNanos { }
                    HistoryScreen.insertHistoryChannel.trySend(book.id)
                    navigator.push(ReaderScreen(book.id))
                } else {
                    Toast.makeText(context, R.string.shortcut_no_history, Toast.LENGTH_SHORT).show()
                }
            }
        }
        consumed()
    }
}
