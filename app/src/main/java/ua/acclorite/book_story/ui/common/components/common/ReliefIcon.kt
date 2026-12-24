// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.common.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun ReliefIcon(
    image: ImageVector, label: String?, pressed: Boolean,
    diameter: Dp = 35.dp, iconSize: Dp = 21.dp
) {
    val base = MaterialTheme.colorScheme.surface
    val dark = base.luminance() < .5f
    Box(Modifier.size(diameter).drawBehind {
        val r = size.minDimension / 2f
        val d = if (pressed) -1.dp.toPx() else 1.dp.toPx()
        val light = Color.White.copy(alpha = if (dark) .04f else .55f)
        val shade = Color.Black.copy(alpha = if (dark) .20f else .045f)
        for (step in 1..3) {
            val shift = Offset(d, d) * (step * .44f)
            drawCircle(light, r, center - shift)
            drawCircle(shade, r, center + shift)
        }
        drawCircle(base, r)
    }, contentAlignment = Alignment.Center) {
        Icon(image, label, Modifier.size(iconSize), tint = MaterialTheme.colorScheme.onSurface)
    }
}
