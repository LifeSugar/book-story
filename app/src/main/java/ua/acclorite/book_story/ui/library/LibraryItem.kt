/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import ua.acclorite.book_story.R
import ua.acclorite.book_story.presentation.library.model.LibraryLayout
import ua.acclorite.book_story.presentation.library.model.SelectableBook

@Composable
fun LibraryItem(
    book: SelectableBook,
    layout: LibraryLayout,
    hasSelectedItems: Boolean,
    readButton: Boolean,
    showProgress: Boolean,
    selectBook: (select: Boolean?) -> Unit,
    moveBook: () -> Unit,
    deleteBook: () -> Unit,
    navigateToBookInfo: () -> Unit,
    navigateToReader: () -> Unit
) {
    var shortcuts by remember(book.data.id) { mutableStateOf(false) }
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val label = when {
        hasSelectedItems -> R.string.leaf_select
        readButton -> R.string.continue_reading_content_desc
        else -> R.string.leaf_book_info
    }
    Box(Modifier.fillMaxWidth().semantics {
        if (hasSelectedItems) selected = book.selected
    }.combinedClickable(
        interactionSource = interactions,
        indication = null,
        role = Role.Button,
        onClickLabel = stringResource(label),
        onLongClickLabel = stringResource(if (hasSelectedItems) R.string.leaf_select else R.string.leaf_shortcuts),
        onClick = {
            when {
                hasSelectedItems -> selectBook(null)
                readButton -> navigateToReader()
                else -> navigateToBookInfo()
            }
        },
        onLongClick = {
            if (hasSelectedItems) selectBook(null) else shortcuts = true
        }
    )) {
        when (layout) {
            LibraryLayout.LIST -> LibraryListItem(book, showProgress, pressed || shortcuts)
            LibraryLayout.GRID -> LibraryGridItem(book, showProgress, pressed, shortcuts)
        }

        val colors = MaterialTheme.colorScheme
        DropdownMenu(
            expanded = shortcuts && !hasSelectedItems,
            onDismissRequest = { shortcuts = false },
            modifier = Modifier.width(190.dp),
            offset = DpOffset(5.dp, (-4).dp),
            shape = RoundedCornerShape(18.dp),
            containerColor = colors.surfaceContainerLow,
            shadowElevation = 9.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(.5.dp, colors.onSurface.copy(alpha = .10f))
        ) {
            fun runAction(action: () -> Unit) {
                shortcuts = false
                action()
            }
            Text(
                text = book.data.title.substringBefore(": ").substringBefore("："),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            HorizontalDivider(color = colors.onSurface.copy(.09f))
            BookShortcut(R.string.continue_reading_content_desc, Icons.AutoMirrored.Outlined.MenuBook) {
                runAction(navigateToReader)
            }
            BookShortcut(R.string.leaf_book_info, Icons.Outlined.Info) { runAction(navigateToBookInfo) }
            BookShortcut(R.string.leaf_move, Icons.Outlined.FolderOpen) { runAction(moveBook) }
            BookShortcut(R.string.leaf_multiselect, Icons.AutoMirrored.Outlined.List) {
                runAction { selectBook(true) }
            }
            HorizontalDivider(color = colors.onSurface.copy(.09f))
            BookShortcut(R.string.delete, Icons.Outlined.DeleteOutline) { runAction(deleteBook) }
        }
    }
}

@Composable
private fun BookShortcut(@StringRes label: Int, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label), fontSize = 14.sp) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
        onClick = onClick
    )
}
