/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.navigator

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.receiveAsFlow
import ua.acclorite.book_story.presentation.navigator.Screen

@Composable
fun NavigatorTabs(
    currentTab: Screen,
    transitionSpec: AnimatedContentTransitionScope<Screen>.() -> ContentTransform,
    content: @Composable (Screen) -> Unit
) {
    val sheet = androidx.compose.runtime.remember { navigatorBottomSheetChannel.receiveAsFlow() }
    if (sheet.collectAsStateWithLifecycle(false).value) NavigatorBottomSheet()
    AnimatedContent(
        targetState = currentTab,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(
            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
        transitionSpec = transitionSpec
    ) { content(it) }
}
