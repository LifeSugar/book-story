// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package ua.acclorite.book_story.ui.study

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import ua.acclorite.book_story.data.study.ReadingService

@Composable
internal fun StudyActions() {
    val study = LocalStudy.current ?: return
    IconButton(onClick = { study.shelf = true }) {
        Icon(Icons.Outlined.Bookmarks, "本书划线")
    }
    IconButton(onClick = { study.request = Request(Tool.ASK, null) }) {
        ModelLogo(ReadingService(LocalContext.current).model, "问阅读助手")
    }
}

@Composable
internal fun StudyPanels(study: Study, closeMenu: () -> Unit) {
    val request = study.request
    if (request != null) key(request) {
        if (request.tool != Tool.WORD) AskSheet(study, request) { study.request = null }
    } else if (study.shelf) Shelf(study, closeMenu)
}

@Composable
private fun Shelf(study: Study, closeMenu: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<Mark?>(null) }
    var editing by remember { mutableStateOf<Mark?>(null) }
    val marks = remember(query, study.marks) {
        val text = query.trim()
        study.marks.filter { mark ->
            (mark.chapter + mark.quote + mark.note).contains(text, true) || mark.words.any { it.matches(text) }
        }
    }
    ModalBottomSheet(onDismissRequest = { study.shelf = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).imePadding()) {
            Text("本书划线  ·  " + study.marks.size, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            if (study.marks.isEmpty()) {
                Hint("长按正文，拖动选取文字后点「划线」。收藏会保留在这台设备上。")
                Spacer(Modifier.height(64.dp))
            } else {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("搜索原文、释义、章节或笔记") }, shape = corners,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) })
                if (marks.isEmpty()) Text("没有匹配的划线", Modifier.padding(vertical = 24.dp))
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(marks, key = { it.id }) { mark ->
                        Surface(shape = corners, color = MaterialTheme.colorScheme.surface) {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).background(inks[mark.color], CircleShape))
                                    Spacer(Modifier.width(8.dp))
                                    Text(mark.chapter, Modifier.weight(1f), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    IconButton({ removing = mark }, Modifier.size(36.dp)) {
                                        Icon(Icons.Outlined.DeleteOutline, "删除划线", Modifier.size(19.dp))
                                    }
                                }
                                SelectionContainer { Text(mark.quote, lineHeight = 25.sp) }
                                mark.words.forEach { word ->
                                    key(word.language) { LocalWord(word) }
                                }
                                if (mark.note.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(mark.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    TextButton({ scope.launch { if (study.jump(mark)) closeMenu() } }) { Text("回原文") }
                                    TextButton({ editing = mark }) { Text("笔记") }
                                    FilledTonalButton({ study.request = Request(Tool.ASK, mark, true) }) { Text("问助手") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    editing?.let { mark ->
        var note by remember { mutableStateOf(mark.note) }
        var color by remember { mutableIntStateOf(mark.color) }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("划线笔记") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(mark.quote, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Row {
                    inks.forEachIndexed { i, ink ->
                        IconButton({ color = i }) {
                            Box(Modifier.size(28.dp).background(ink, CircleShape), contentAlignment = Alignment.Center) {
                                if (color == i) Icon(Icons.Outlined.Check,"已选",Modifier.size(18.dp))
                            }
                        }
                    }
                }
                OutlinedTextField(note, { note = it }, label = { Text("写下想法") }, minLines = 3, maxLines = 6, shape = corners)
            }
        }, confirmButton = { TextButton({ study.save(mark.copy(note = note.trim(), color = color)); editing = null }) { Text("保存") } },
            dismissButton = { TextButton({ editing = null }) { Text("取消") } })
    }
    removing?.let { mark ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text(if (mark.words.isEmpty()) "删除划线和笔记？" else "删除划线、本地词条和笔记？") },
            text = { Text(mark.quote, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = { TextButton({ study.remove(mark); removing = null }) { Text("删除") } },
            dismissButton = { TextButton({ removing = null }) { Text("取消") } })
    }
}

@Composable
internal fun LocalWord(word: SavedWord) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(10.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainer)) {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            ModelLogo(word.model, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text("本地词典 · " + word.language, color = colors.primary, style = MaterialTheme.typography.labelMedium)
                if (!expanded) Text(word.definition.meaning, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                if (expanded) "收起词条" else "展开完整词条")
        }
        if (expanded) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 14.dp)) {
                WordBody(word.definition, colors.primary, colors.onSurfaceVariant)
                if (word.context.isNotBlank()) {
                    HorizontalDivider(Modifier.padding(vertical = 10.dp))
                    SelectionContainer {
                        Text(word.context, style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp,
                            color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun AskSheet(study: Study, request: Request, close: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ReadingService(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var tool by remember { mutableStateOf(request.tool) }
    val focus = request.focus
    val snap = remember { study.visible() }
    var range by remember { mutableStateOf(if (focus != null) Scope.QUOTE else Scope.PAGE) }
    var translation by remember { mutableStateOf(api.translationLanguage) }
    var question by remember { mutableStateOf("") }
    var passage by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var previous by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    val busy = job != null
    LaunchedEffect(range) {
        passage = ""
        problem = ""
        expanded = false
        try {
            passage = study.passage(range, focus, snap)
            if (passage.isBlank()) problem = "此处没有可用正文，请换一个范围。"
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { problem = "无法读取上下文，请重新打开书籍。" }
    }
    fun send() {
        val prompt = listOf(tool.question(translation),
            question.trim()).filter(String::isNotBlank).joinToString("\n")
        if (busy || passage.isBlank() || prompt.isBlank()) return
        val text = passage
        val history = previous
        problem = ""
        job = scope.launch {
            try {
                answer = api.ask(if (history.isEmpty()) prompt else "上次回答：\n$history\n追问：$prompt",
                    text, focus?.quote.orEmpty())
                scroll.scrollTo(0)
            } catch (e: CancellationException) { throw e }
            catch (e: ReadingService.Failure) { problem = e.reason }
            catch (_: java.net.SocketTimeoutException) { problem = "响应超时，请缩小范围后重试。" }
            catch (_: Exception) { problem = "连接失败或返回格式不符合预期，请检查网络、地址和模型。" }
            finally { if (job == coroutineContext[Job]) job = null }
        }
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 22.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ModelLogo(api.model)
                Spacer(Modifier.width(10.dp))
                Text(if (answer.isEmpty()) "阅读助手" else tool.title, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge)
                IconButton(close) { Icon(Icons.Outlined.Close, "关闭") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (answer.isNotEmpty()) {
                    Hint(range.label + if (tool == Tool.TRANSLATE) "  ·  $translation" else "")
                    SelectionContainer { Text(answer, lineHeight = 26.sp) }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tool.entries.filter { it != Tool.WORD }.forEach { t ->
                            val selected = tool == t
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                .clickable(enabled = !busy) { tool = t }
                                .padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text(t.title, style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    if (tool == Tool.TRANSLATE) LanguagePicker("翻译为", translation) { translation = it }
                    Row(Modifier.fillMaxWidth().clip(corners).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.dp)) {
                        Scope.entries.filter { r -> when (r) {
                            Scope.QUOTE -> focus != null
                            Scope.PAGE -> !request.fromShelf
                            else -> focus == null || focus.paged == study.paged
                        } }.forEach { r ->
                            val selected = range == r
                            Box(Modifier.weight(1f).clip(corners)
                                .background(if (selected) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable(enabled = !busy) { if (range != r) { passage = ""; range = r } }
                                .padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(if (r == Scope.PAGE && !study.paged) "可见段落" else r.label, style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Surface(color = MaterialTheme.colorScheme.surface, shape = corners, onClick = { expanded = !expanded }) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Hint("发送预览  ·  " + passage.length + " 字符  ·  " + if (expanded) "收起" else "展开")
                            if (focus != null && range != Scope.QUOTE) Text("重点选文  " + focus.quote, maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary)
                            Text(passage, maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
                        }
                    }
                    if (range == Scope.CHAPTER) Hint("只取本章，最长约 2.4 万字符。")
                    if (range == Scope.AROUND) Hint("最多 4.8 万字符，可能跨章并包含后续情节。")
                    if (previous.isNotBlank()) Hint("本次追问还会附上上一次回答。")
                    OutlinedTextField(question, { question = it }, Modifier.fillMaxWidth(), shape = corners,
                        enabled = !busy, minLines = 2, maxLines = 5, placeholder = {
                            Text(if (tool == Tool.ASK) "读到这里，你想了解什么？" else "补充要求（选填）")
                        })
                    Hint("仅在发送时提交预览内容和问题。")
                }
                if (problem.isNotBlank()) Text(problem, color = MaterialTheme.colorScheme.error)
            }
            when {
                answer.isNotEmpty() -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ answer = ""; previous = "" }, Modifier.weight(1f)) { Text("换个问题") }
                    Button({ previous = answer; answer = ""; tool = Tool.ASK; question = "" }, Modifier.weight(1f)) { Text("追问") }
                }
                busy -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("正在阅读…", Modifier.weight(1f).padding(start = 12.dp))
                    TextButton({ job?.cancel(); job = null }) { Text("停止") }
                }
                !api.configured() -> Hint("请在全局设置的「阅读助手」中配置 API。")
                else -> Button({ send() }, Modifier.fillMaxWidth().height(50.dp),
                    enabled = passage.isNotBlank() && (tool != Tool.ASK || question.isNotBlank()) &&
                        (tool != Tool.TRANSLATE || translation.isNotBlank())) {
                    Text(if (tool == Tool.ASK) "发送问题" else "开始" + tool.title)
                }
            }
        }
    }
}
