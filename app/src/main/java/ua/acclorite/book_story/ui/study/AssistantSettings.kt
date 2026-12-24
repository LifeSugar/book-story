// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package ua.acclorite.book_story.ui.study

import androidx.compose.foundation.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import ua.acclorite.book_story.data.study.ReadingService

internal val languages = listOf("简体中文", "繁體中文", "English", "日本語", "한국어", "Français", "Deutsch", "Español", "Italiano", "Português", "Русский", "العربية")
internal val corners = RoundedCornerShape(16.dp)

@Composable
internal fun Hint(value: String) {
    Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
}

@Composable
internal fun LanguagePicker(label: String, value: String, change: (String) -> Unit) {
    var opened by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(value, { change(it.take(36)) }, label = { Text(label) },
            singleLine = true, shape = corners, modifier = Modifier.fillMaxWidth(),
            trailingIcon = {
                IconButton(onClick = { opened = true }) { Icon(Icons.Outlined.ExpandMore, "选择语言") }
            })
        DropdownMenu(expanded = opened, onDismissRequest = { opened = false },
            modifier = Modifier.heightIn(max = 300.dp)) {
            languages.forEach { lang ->
                DropdownMenuItem(text = { Text(lang) }, onClick = { change(lang); opened = false })
            }
        }
    }
}

@Composable
fun AssistantSettings(close: () -> Unit) {
    val ctx = LocalContext.current
    val api = remember { ReadingService(ctx.applicationContext) }
    val scope = rememberCoroutineScope()
    var base by remember { mutableStateOf(api.endpoint) }
    var model by remember { mutableStateOf(api.model) }
    var key by remember { mutableStateOf("") }
    var dictionary by remember { mutableStateOf(api.dictionaryLanguage) }
    var target by remember { mutableStateOf(api.translationLanguage) }
    var picking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var erase by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val normalized = remember(base) { runCatching { ReadingService.normalize(base) }.getOrNull() }
    val configured = remember(normalized, revision) { normalized != null && api.configured(normalized) }
    fun save(test: Boolean) {
        if (busy) return
        busy = true
        status = ""
        scope.launch {
            try {
                withContext(Dispatchers.IO) { api.save(base, model, key, dictionary, target) }
                revision++
                key = ""
                if (test) {
                    status = "已保存，正在测试连接…"
                    api.ask("只回复 OK", "OK", "")
                    status = "连接成功  ·  " + api.model
                } else close()
            } catch (e: CancellationException) { throw e }
            catch (e: ReadingService.Failure) { status = e.reason }
            catch (_: IllegalArgumentException) { status = "请检查 HTTPS 地址、模型名称、密钥和语言。" }
            catch (_: Exception) { status = "操作失败，请检查地址、网络和密钥。" }
            finally { busy = false }
        }
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("阅读助手", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                if (ReadingService.DEFAULT.isNotBlank()) TextButton(onClick = { base = ReadingService.DEFAULT; model = "deepseek-v4-flash"; key = ""; status = "" }) {
                    Text("默认服务")
                }
            }
            Hint("支持 OpenAI 兼容的 Chat Completions 接口。密钥只保存在这台设备，按服务地址分别管理。")
            OutlinedTextField(base, { base = it; key = ""; status = "" }, Modifier.fillMaxWidth(),
                label = { Text("API 基础地址") }, isError = base.isNotEmpty() && normalized == null, shape = corners,
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("模型 · 可直接输入") }, shape = corners,
                leadingIcon = { ModelLogo(model) },
                trailingIcon = { TextButton({ picking = true }, enabled = normalized != null && !busy) { Text("选择") } })
            OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(if (configured) "API 密钥 · 已配置，留空保留" else "API 密钥") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    if (configured && normalized == api.endpoint)
                        IconButton(onClick = { erase = true }) { Icon(Icons.Outlined.DeleteOutline, "移除密钥") }
                }, shape = corners)
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("语言偏好", style = MaterialTheme.typography.titleMedium)
            LanguagePicker("查词释义语言", dictionary) { dictionary = it }
            LanguagePicker("翻译目标语言", target) { target = it }
            Hint("可点右侧箭头选择，也可直接输入语言。阅读时可临时更改。")
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (status.isNotEmpty()) Text(status, color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ save(true) }, enabled = !busy && normalized != null,
                    modifier = Modifier.weight(1f)) { Text("保存并测试") }
                Button({ save(false) }, enabled = !busy && normalized != null,
                    modifier = Modifier.weight(1f)) { Text("保存") }
            }
        }
    }
    if (picking) {
        var models by remember { mutableStateOf<List<String>?>(null) }
        var search by remember { mutableStateOf("") }
        LaunchedEffect(base) {
            models = try { api.models(base, key) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { emptyList() }
        }
        AlertDialog(onDismissRequest = { picking = false },
            title = { Text("选择模型") },
            text = {
                Column {
                    OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                        shape = corners, placeholder = { Text("按名称搜索") })
                    Spacer(Modifier.height(12.dp))
                    val results = models?.filter { it.contains(search.trim(), true) }
                    when {
                        results == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        models.isNullOrEmpty() -> Hint("未读取到对话模型，可返回手动填写模型名称。")
                        results.isEmpty() -> Hint("没有匹配结果")
                        else -> LazyColumn(Modifier.heightIn(max = 365.dp)) {
                            items(results, key = { it }) { name ->
                                Row(Modifier.fillMaxWidth().clickable { model = name; picking = false; status = "" }
                                    .padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ModelLogo(name, modifier = Modifier.size(21.dp))
                                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    if (name == model) Icon(Icons.Outlined.Check, "当前选择", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ picking = false }) { Text("返回") } })
    }
    if (erase) AlertDialog(onDismissRequest = { erase = false }, title = { Text("移除当前服务的密钥？") },
        text = { Text("本机划线和笔记会保留。") },
        confirmButton = { TextButton({ api.clear(); revision++; key = ""; erase = false; status = "已移除" }) { Text("移除") } },
        dismissButton = { TextButton({ erase = false }) { Text("取消") } })
}
