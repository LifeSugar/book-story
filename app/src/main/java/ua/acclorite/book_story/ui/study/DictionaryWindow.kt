// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.study

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.CancellationException
import ua.acclorite.book_story.data.study.ReadingService

@Composable
internal fun DictionaryWindow(
    study: Study, request: Request, define: suspend (ReadingService, WordQuery) -> Definition
) {
    val focus = request.focus ?: return
    val ctx = LocalContext.current
    val api = remember { ReadingService(ctx.applicationContext) }
    val term = focus.quote.trim()
    val mark = study.marks.find { it.paged == focus.paged && it.pieces == focus.pieces }
    val words = mark?.words.orEmpty()
    var language by remember { mutableStateOf(words.firstOrNull()?.language ?: api.dictionaryLanguage) }
    val cached = words.firstOrNull { it.language == language }
    var open by remember { mutableStateOf(false) }
    var retry by remember(language) { mutableIntStateOf(0) }
    var result by remember(language, retry) { mutableStateOf(if (retry == 0) cached else null) }
    var error by remember(language, retry) { mutableStateOf("") }
    val saved = result != null && result == cached
    val scroll = rememberScrollState()
    LaunchedEffect(language, retry) {
        scroll.scrollTo(0)
        if (result != null) return@LaunchedEffect
        if (term.length > 120) {
            error = "选文较长，请选一个词或短语，或使用讲解。"
            return@LaunchedEffect
        }
        try {
            val query = WordQuery(term, language, study.excerpt(focus))
            val model = api.model
            result = SavedWord(language, model, query.context, define(api, query))
        }
        catch (e: CancellationException) { throw e }
        catch (e: ReadingService.Failure) { error = e.reason }
        catch (_: Exception) { error = "查询失败，请检查网络或全局设置中的服务配置。" }
    }
    val ink = Color(0xFFF6F6F6)
    val accent = Color(0xFFE0E0E0)
    val muted = Color(0xFFC6C6C6)
    CompositionLocalProvider(LocalContentColor provides ink) {
        Column(Modifier.fillMaxSize().background(Color(0xFF353535)).displayCutoutPaddingHorizontal()
            .verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(term, Modifier.weight(1f), fontFamily = FontFamily.Serif,
                    fontSize = if (term.length <= 10) 24.sp else 18.sp, fontWeight = FontWeight.SemiBold,
                    lineHeight = 29.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (saved) IconButton({ retry++ }) {
                    Icon(Icons.Outlined.Refresh, "重新查词", Modifier.size(20.dp), tint = muted)
                }
                IconButton({
                    result?.let {
                        study.saveWord(focus, it)
                        study.message("完整词条已保存到本书划线")
                    }
                }, enabled = result != null && !saved) {
                    Icon(if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        when {
                            saved -> "词条已保存在本机"
                            cached != null -> "更新本地词条"
                            else -> "收藏完整词条"
                        }, Modifier.size(22.dp), tint = if (result == null) muted.copy(.42f) else accent)
                }
                IconButton({ study.request = null }) {
                    Icon(Icons.Outlined.Close, "关闭查词", Modifier.size(21.dp))
                }
            }
            val d = result?.definition
            when {
                error.isNotEmpty() -> {
                    Text(error, color = Color(0xFFEEEEEE))
                    Row {
                        if (term.length <= 120) TextButton({ retry++ }) { Text("重试", color = accent) }
                        if (cached != null) TextButton({ retry = 0 }) { Text("查看本地词条", color = muted) }
                    }
                }
                d == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(15.dp), color = accent, strokeWidth = 1.5.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("正在查询释义…", color = muted, fontSize = 14.sp)
                }
                else -> WordBody(d, accent, muted)
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Color.Black.copy(.46f), thickness = 1.dp)
            HorizontalDivider(color = Color.White.copy(.14f), thickness = androidx.compose.ui.unit.Dp.Hairline)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ModelLogo(result?.model ?: api.model, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    TextButton({ open = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(language, maxLines = 1, color = muted, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false))
                        Icon(Icons.Outlined.ExpandMore, "释义语言", Modifier.size(18.dp), tint = muted)
                    }
                    DropdownMenu(open, { open = false }, modifier = Modifier.heightIn(max = 250.dp)) {
                        (words.map { it.language } + api.dictionaryLanguage + languages).distinct().forEach { lang ->
                            DropdownMenuItem(text = {
                                    val label = if (words.any { it.language == lang }) "$lang · 本地" else lang
                                    Text(label, color = MaterialTheme.colorScheme.onSurface)
                                },
                                onClick = { language = lang; open = false })
                        }
                    }
                }
                TextButton({ study.request = Request(Tool.EXPLAIN, focus, request.fromShelf) },
                    contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text("深入讲解", color = accent)
                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = accent)
                }
            }
        }
    }
}

@Composable
internal fun WordBody(d: Definition, accent: Color, muted: Color) {
    SelectionContainer {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(listOf(d.sound, d.part).filter { it.isNotBlank() }.joinToString("   ·   "),
                color = accent, fontSize = 14.sp)
            Text(d.meaning, fontSize = 16.sp, lineHeight = 24.sp)
            if (d.clue.isNotBlank()) Text(d.clue, color = muted, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(1.dp))
            Column(Modifier.drawWithCache {
                onDrawBehind {
                    drawLine(accent.copy(.62f), Offset.Zero, Offset(0f, size.height), 2.dp.toPx())
                }
            }.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(d.example, fontSize = 15.sp, lineHeight = 21.sp)
                if (d.translation.isNotBlank()) Text(d.translation, color = muted,
                    fontSize = 14.sp, lineHeight = 20.sp)
            }
            if (d.other.isNotBlank()) Text("另义 · " + d.other, color = muted, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun Modifier.displayCutoutPaddingHorizontal() =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
