/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.theme

import android.app.Activity
import android.os.Build
import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import ua.acclorite.book_story.ui.theme.model.Theme
import ua.acclorite.book_story.ui.theme.model.ThemeContrast

@Composable
fun BookStoryTheme(
    theme: Theme,
    isDark: Boolean,
    isPureDark: Boolean,
    themeContrast: ThemeContrast,
    interfaceFont: FontFamily = FontFamily.Default,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window

            // Disabling Autofill
            window.decorView.importantForAutofill =
                View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS

            // Fix for nav bar being semi transparent in api 29+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }

            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
        }
    }

    val colorScheme = colorScheme(
        theme = Theme.GRAY,
        darkTheme = isDark,
        isPureDark = isPureDark,
        themeContrast = themeContrast
    )
    val animatedColorScheme = animateColorScheme(targetColorScheme = colorScheme)

    MaterialTheme(
        colorScheme = animatedColorScheme,
        shapes = Shapes(),
        typography = remember(interfaceFont) {
            val base = Typography()
            base.copy(
                displayLarge = base.displayLarge.copy(fontFamily = interfaceFont),
                displayMedium = base.displayMedium.copy(fontFamily = interfaceFont),
                displaySmall = base.displaySmall.copy(fontFamily = interfaceFont),
                headlineLarge = base.headlineLarge.copy(fontFamily = interfaceFont),
                headlineMedium = base.headlineMedium.copy(fontFamily = interfaceFont),
                headlineSmall = base.headlineSmall.copy(fontFamily = interfaceFont),
                titleLarge = base.titleLarge.copy(fontFamily = interfaceFont),
                titleMedium = base.titleMedium.copy(fontFamily = interfaceFont),
                titleSmall = base.titleSmall.copy(fontFamily = interfaceFont),
                bodyLarge = base.bodyLarge.copy(fontFamily = interfaceFont),
                bodyMedium = base.bodyMedium.copy(fontFamily = interfaceFont),
                bodySmall = base.bodySmall.copy(fontFamily = interfaceFont),
                labelLarge = base.labelLarge.copy(fontFamily = interfaceFont),
                labelMedium = base.labelMedium.copy(fontFamily = interfaceFont),
                labelSmall = base.labelSmall.copy(fontFamily = interfaceFont)
            )
        },
        content = content
    )
}