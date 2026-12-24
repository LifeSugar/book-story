// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import ua.acclorite.book_story.R
import ua.acclorite.book_story.data.settings.SettingsManager
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.ui.theme.BookStoryTheme
import ua.acclorite.book_story.ui.theme.model.Theme
import ua.acclorite.book_story.ui.theme.model.ThemeContrast
import javax.inject.Inject

@AndroidEntryPoint
class WidgetActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsManager
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getIntExtra(WIDGET_ID, -1)
        val type = CardType.entries.firstOrNull { it.name == intent.getStringExtra(KIND) }
        val deck = widgetDeck()
        setContent {
            BookStoryTheme(Theme.GRAY, isSystemInDarkTheme(), false, ThemeContrast.STANDARD,
                interfaceFont = settings.interfaceFont.value.font) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回")
                            }
                            Text(when (type) {
                                CardType.WORD -> "生词复习"
                                CardType.QUOTE -> "书中摘句"
                                null -> "桌面小组件"
                            }, style = MaterialTheme.typography.titleLarge)
                        }
                        if (type == null) {
                            WidgetPanel(CardType.WORD, -1, deck)
                            WidgetPanel(CardType.QUOTE, -1, deck)
                            Text("也可以长按桌面空白处，在小组件中找到 ${getString(R.string.app_name)}。卡片仅使用本机内容，添加后在桌面可见。",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 16.dp, bottom = 24.dp))
                        } else WidgetPanel(type, id, deck)
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPanel(kind: CardType, id: Int, deck: WidgetDeck) {
    val ctx = LocalContext.current
    val preview = id < 0
    var source by androidx.compose.runtime.saveable.rememberSaveable(id, kind) { mutableIntStateOf(deck.filter(id)) }
    var card by remember(id, kind) { mutableStateOf<ReadingCard?>(if (preview) null else deck.current(id)) }
    var change by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var books by remember { mutableStateOf(emptyList<Book>()) }
    LaunchedEffect(kind) {
        if (kind == CardType.QUOTE) books = runCatching {
            deck.books().filter { it.filePath.substringAfterLast('.').lowercase() in setOf("txt", "epub") }
        }.getOrDefault(emptyList())
    }
    LaunchedEffect(source, change) {
        if (card != null && change == 0 && deck.filter(id) == source) return@LaunchedEffect
        busy = true
        try {
            val next = withTimeout(10000L) { deck.draw(kind, id, source, card) }
            card = next
            if (!preview) WidgetViews.update(ctx, id, next)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            if (card == null) card = ReadingCard(kind, "暂时无法读取", "点右上角再试一次")
        } finally {
            busy = false
        }
    }
    val actual = card
    val display = when {
        preview && actual?.empty == true && kind == CardType.WORD -> ReadingCard.sampleWord
        preview && actual?.empty == true && books.isEmpty() && kind == CardType.QUOTE -> ReadingCard.sampleQuote
        else -> actual
    }
    Spacer(Modifier.height(if (kind == CardType.QUOTE && preview) 22.dp else 14.dp))
    BoxWithConstraints(Modifier.fillMaxWidth().height(154.dp)) {
        if (display != null) {
            val width = maxWidth.value
            val views = remember(display, width) {
                WidgetViews.build(ctx, id, display, SizeF(width, 154f))
            }
            AndroidView(
                factory = { LayoutInflater.from(it).inflate(R.layout.leaf_widget, null, false) },
                update = { view ->
                    views.reapply(ctx, view)
                    val next = android.view.View.OnClickListener { if (!busy) change++ }
                    view.findViewById<android.view.View>(R.id.leaf_widget_body).setOnClickListener(next)
                    view.findViewById<android.view.View>(R.id.leaf_widget_refresh).setOnClickListener(next)
                },
                modifier = Modifier.fillMaxSize()
            )
        } else CircularProgressIndicator(Modifier.align(Alignment.Center).size(22.dp), strokeWidth = 2.dp)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        if (kind == CardType.QUOTE) {
            TextButton(onClick = { choosing = true }, modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(horizontal = 2.dp)) {
                Icon(Icons.Outlined.CollectionsBookmark, null, Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text(if (source < 0) "全部书籍" else books.firstOrNull { it.id == source }?.title?.let(Excerpt::title) ?: "选择书籍",
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.Outlined.KeyboardArrowDown, null)
            }
        } else if (preview) {
            Text("本地收藏", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (preview) {
            Spacer(Modifier.width(6.dp))
            FilledTonalButton(enabled = display != null && !busy,
                onClick = { display?.let { requestPin(ctx, it, source) } },
                contentPadding = PaddingValues(horizontal = 13.dp)) {
                Icon(Icons.Outlined.Add, null, Modifier.size(17.dp))
                Text("添加到桌面", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    Text(
        when (kind) {
            CardType.WORD -> if (actual?.empty == true)
                "长按单词查词，点书签收藏后即可在这里复习。"
                else "从收藏的词典里随机复习，约每两小时更换。"
            CardType.QUOTE -> "从 EPUB 和 TXT 正文摘录原句，约每三小时更换。"
        },
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
    )
    if (!preview && actual != null && !actual.empty) {
        Spacer(Modifier.height(22.dp))
        HorizontalDivider()
        Spacer(Modifier.height(18.dp))
        Text(actual.text, style = MaterialTheme.typography.titleLarge)
        for (line in listOf(actual.pronunciation, actual.meaning, actual.detail, actual.source, actual.author).filter(String::isNotBlank)) {
            Text(line, modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (choosing) {
        var query by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("摘句来源") },
            text = {
                Column {
                    OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text("搜索书名") })
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        val matches = books.filter { it.title.contains(query.trim(), true) }
                        items(listOf(Book.default.copy(title = "全部书籍")) + matches, key = { it.id }) { book ->
                            Row(Modifier.fillMaxWidth().clickable {
                                source = book.id
                                choosing = false
                                change++
                            }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(Excerpt.title(book.title), Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (book.id == source) Icon(Icons.Outlined.Check, null)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text("取消") } }
        )
    }
}

private fun requestPin(ctx: android.content.Context, card: ReadingCard, bookId: Int) {
    val manager = AppWidgetManager.getInstance(ctx)
    val ok = runCatching {
        if (!manager.isRequestPinAppWidgetSupported) return@runCatching false
        val provider = card.type.provider(ctx)
        val preview = WidgetViews.build(ctx, -1, card, SizeF(304f, 146f))
        val extras = Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview) }
        // The launcher supplies EXTRA_APPWIDGET_ID after the user confirms this exact pin request.
        val callback = if (card.type == CardType.QUOTE && bookId > 0) {
            val intent = Intent(PINNED).setComponent(provider)
                .setData(Uri.parse("leaf://quote/source/$bookId")).putExtra("source", bookId)
            val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            PendingIntent.getBroadcast(ctx, bookId, intent, flags or PendingIntent.FLAG_UPDATE_CURRENT)
        } else null
        manager.requestPinAppWidget(provider, extras, callback)
    }.getOrDefault(false)
    if (!ok) Toast.makeText(ctx, "请长按桌面空白处，从小组件列表添加 ${ctx.getString(R.string.app_name)}", Toast.LENGTH_LONG).show()
}
