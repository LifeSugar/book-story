/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.library

import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.mutableStateOf
import androidx.hilt.navigation.compose.hiltViewModel
import ua.acclorite.book_story.presentation.settings.SettingsEvent
import ua.acclorite.book_story.presentation.settings.SettingsModel
import ua.acclorite.book_story.ui.settings.library.categories.components.LibraryCategoriesCreateDialog
import ua.acclorite.book_story.R
import ua.acclorite.book_story.domain.model.library.Category
import ua.acclorite.book_story.presentation.library.LibraryEvent
import ua.acclorite.book_story.presentation.library.model.SelectableBook
import ua.acclorite.book_story.ui.common.components.dialog.CheckboxDialogItem
import ua.acclorite.book_story.ui.common.components.dialog.Dialog

@Composable
fun LibraryMoveDialog(
    books: List<SelectableBook>,
    categories: List<Category>,
    actionMoveDialog: (LibraryEvent.OnActionMoveDialog) -> Unit,
    dismissDialog: (LibraryEvent.OnDismissDialog) -> Unit,
    navigateToLibrarySettings: (LibraryEvent.OnNavigateToLibrarySettings) -> Unit
) {
    val destinations = categories.filterNot { it.id == -1 }
    val firstCategory = remember { mutableStateOf<String?>(null) }
    if (destinations.isEmpty()) {
        val creating = remember { mutableStateOf(false) }
        val model = hiltViewModel<SettingsModel>()
        val close = { dismissDialog(LibraryEvent.OnDismissDialog) }
        if (creating.value) {
            LibraryCategoriesCreateDialog(
                onDismiss = { creating.value = false },
                onAction = { title ->
                    firstCategory.value = title
                    model.onEvent(SettingsEvent.OnCreateCategory(title = title))
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = close,
                title = { Text(stringResource(R.string.leaf_move)) },
                text = { Text(stringResource(R.string.leaf_create_destination)) },
                confirmButton = {
                    TextButton(onClick = { creating.value = true }, enabled = firstCategory.value == null) {
                        Text(stringResource(R.string.create_category))
                    }
                },
                dismissButton = {
                    TextButton(onClick = close) { Text(stringResource(R.string.cancel)) }
                }
            )
        }
        return
    }
    val selectedCategories = remember(destinations, books) {
        mutableStateListOf<Category>().apply {
            destinations.forEach { category ->
                if (category.title == firstCategory.value || books.all { category.id in it.data.categories }) {
                    add(category)
                }
            }
        }
    }

    Dialog(
        title = stringResource(id = R.string.move),
        description = null,
        actionEnabled = books.isNotEmpty(),
        onDismiss = {
            dismissDialog(LibraryEvent.OnDismissDialog)
        },
        onAction = {
            actionMoveDialog(
                LibraryEvent.OnActionMoveDialog(
                    selectedCategories = selectedCategories
                )
            )
        },
        secondaryAction = stringResource(id = R.string.edit),
        onSecondaryAction = {
            navigateToLibrarySettings(LibraryEvent.OnNavigateToLibrarySettings)
            dismissDialog(LibraryEvent.OnDismissDialog)
        },
        withContent = true,
        items = {
            items(destinations, key = { it.id }) { category ->
                val selected = remember(
                    category,
                    selectedCategories
                ) {
                    derivedStateOf {
                        selectedCategories.any { it == category }
                    }
                }

                CheckboxDialogItem(
                    selected = selected.value,
                    title = category.title
                ) {
                    if (selected.value) selectedCategories.remove(category)
                    else selectedCategories.add(category)
                }
            }
        }
    )
}
