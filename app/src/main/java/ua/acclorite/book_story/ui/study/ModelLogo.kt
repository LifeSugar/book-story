// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.study

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ua.acclorite.book_story.R

@Composable
internal fun ModelLogo(name: String, label: String? = null, modifier: Modifier = Modifier.size(24.dp)) {
    val id = name.substringAfterLast('/').lowercase()
    val icon = when {
        id.startsWith("deepseek") -> R.drawable.leaf_deepseek
        id.startsWith("claude") -> R.drawable.leaf_claude
        id.startsWith("gemini") -> R.drawable.leaf_gemini
        id.startsWith("gpt") || id.startsWith("o1") || id.startsWith("o3") || id.startsWith("o4") -> R.drawable.leaf_openai
        id.startsWith("grok") -> R.drawable.leaf_grok
        id.startsWith("kimi") || id.startsWith("moonshot") -> R.drawable.leaf_kimi
        id.startsWith("minimax") -> R.drawable.leaf_minimax
        id.startsWith("qwen") -> R.drawable.leaf_qwen
        id.startsWith("glm") -> R.drawable.leaf_zhipu
        else -> null
    }
    if (icon == null) Icon(Icons.Outlined.AutoAwesome, label, modifier)
    else Image(painterResource(icon), label, modifier,
        colorFilter = if (icon == R.drawable.leaf_openai || icon == R.drawable.leaf_grok)
            ColorFilter.tint(LocalContentColor.current) else null)
}
