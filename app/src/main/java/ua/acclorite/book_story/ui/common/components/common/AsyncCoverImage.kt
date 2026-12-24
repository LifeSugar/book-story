/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.ui.common.components.common

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import ua.acclorite.book_story.R
import ua.acclorite.book_story.ui.common.helpers.LocalSettings

// A draw-time filter keeps the source image and Coil's cache in full color.
private val coverGrayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * Custom Cover Image. Has smooth appearing.
 */
@Composable
fun AsyncCoverImage(
    uri: Uri,
    animationDurationMillis: Int = 100,
    contentDescription: String? = stringResource(id = R.string.cover_image_content_desc),
    modifier: Modifier,
    alpha: Float = 1f,
    grayscale: Boolean = LocalSettings.current.libraryGrayscaleCovers.value,
    scale: ContentScale? = null,
    onAspectRatio: ((Float) -> Unit)? = null
) {
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(uri)
            .crossfade(animationDurationMillis)
            .build(),
        contentDescription = contentDescription,
        modifier = modifier,
        alpha = alpha,
        colorFilter = if (grayscale) coverGrayscale else null,
        contentScale = scale ?: if (onAspectRatio == null) ContentScale.Crop else ContentScale.Fit,
        onSuccess = { state ->
            val image = state.result.drawable
            if (image.intrinsicWidth > 0 && image.intrinsicHeight > 0) {
                onAspectRatio?.invoke(image.intrinsicWidth.toFloat() / image.intrinsicHeight)
            }
        }
    )
}