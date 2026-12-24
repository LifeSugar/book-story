/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("FunctionName")

package ua.acclorite.book_story.ui.settings.appearance.theme_preferences

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import ua.acclorite.book_story.R
import ua.acclorite.book_story.ui.settings.appearance.theme_preferences.components.AbsoluteDarkOption
import ua.acclorite.book_story.ui.common.components.settings.ChipsWithTitle
import ua.acclorite.book_story.ui.common.helpers.LocalSettings
import ua.acclorite.book_story.ui.common.model.ListItem
import ua.acclorite.book_story.ui.reader.data.ReaderData
import ua.acclorite.book_story.ui.settings.appearance.theme_preferences.components.DarkThemeOption
import ua.acclorite.book_story.ui.settings.appearance.theme_preferences.components.PureDarkOption
import ua.acclorite.book_story.ui.settings.appearance.theme_preferences.components.ThemeContrastOption
import ua.acclorite.book_story.ui.settings.components.SettingsSubcategory

fun LazyListScope.ThemePreferencesSubcategory(
    titleColor: @Composable () -> Color = { MaterialTheme.colorScheme.primary },
    title: @Composable () -> String = { stringResource(id = R.string.theme_appearance_settings) },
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
            val current = LocalSettings.current.interfaceFont
            ChipsWithTitle(
                title = "主界面字体",
                chips = ReaderData.fonts.map { family ->
                    ListItem(
                        item = family,
                        title = family.fontName.asString(),
                        textStyle = { MaterialTheme.typography.labelLarge.copy(fontFamily = family.font) },
                        selected = current.value == family
                    )
                },
                onClick = { current.update(it) }
            )
        }

        item {
            DarkThemeOption()
        }

        item {
            PureDarkOption()
        }

        item {
            AbsoluteDarkOption()
        }
    }
}