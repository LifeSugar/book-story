/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("FunctionName")

package ua.acclorite.book_story.ui.settings.library.display

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import ua.acclorite.book_story.R
import ua.acclorite.book_story.ui.common.components.settings.SwitchWithTitle
import ua.acclorite.book_story.ui.common.helpers.LocalSettings
import ua.acclorite.book_story.ui.settings.components.SettingsSubcategory
import ua.acclorite.book_story.ui.settings.library.display.components.LibraryGridSizeOption
import ua.acclorite.book_story.ui.settings.library.display.components.LibraryLayoutOption
import ua.acclorite.book_story.ui.settings.library.display.components.LibraryReadButtonOption
import ua.acclorite.book_story.ui.settings.library.display.components.LibraryShowProgressOption
import ua.acclorite.book_story.ui.settings.library.display.components.LibraryTitlePositionOption

fun LazyListScope.LibraryDisplaySubcategory(
    titleColor: @Composable () -> Color = { MaterialTheme.colorScheme.primary },
    title: @Composable () -> String = { stringResource(id = R.string.display_settings) },
    showTitle: Boolean = true,
    showDivider: Boolean = true
) {
    SettingsSubcategory(
        titleColor = titleColor,
        title = title,
        showTitle = showTitle,
        showDivider = showDivider
    ) {
        item {
            LibraryLayoutOption()
        }

        item {
            LibraryGridSizeOption()
        }

        item {
            val covers = LocalSettings.current.libraryGrayscaleCovers
            SwitchWithTitle(
                selected = covers.value,
                title = stringResource(R.string.library_grayscale_covers),
                description = stringResource(R.string.library_grayscale_covers_desc),
                onClick = { covers.update(!covers.lastValue) }
            )
        }

        item {
            LibraryTitlePositionOption()
        }

        item {
            LibraryReadButtonOption()
        }

        item {
            LibraryShowProgressOption()
        }
    }
}