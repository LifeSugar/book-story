// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.study

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.style.TextDecoration
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.presentation.reader.PageSession
import ua.acclorite.book_story.presentation.reader.PageTarget
import java.util.UUID
import ua.acclorite.book_story.ui.reader.markOnPaper
import ua.acclorite.book_story.widget.CardType
import ua.acclorite.book_story.widget.WidgetViews

internal val LocalStudy = compositionLocalOf<Study?> { null }
internal val inks = listOf(Color(0xFF777777), Color(0xFFABABAB), Color(0xFF484848))
internal data class Piece(val section: Int, val start: Int, val text: String)
internal data class Mark(
    val pieces: List<Piece>, val chapter: String, val paged: Boolean,
    val color: Int = 0, val note: String = "", val id: String = UUID.randomUUID().toString(),
    val words: List<SavedWord> = emptyList()
) {
    val quote get() = pieces.joinToString("\n") { it.text }
    fun json(): String = JSONObject().put("id",id).put("chapter",chapter).put("paged",paged)
        .put("color",color).put("note",note).put("parts",JSONArray().apply {
            pieces.forEach { put(JSONArray().put(it.section).put(it.start).put(it.text)) }
        }).put("words", JSONArray().apply { words.forEach { put(it.json()) } }).toString()
    companion object {
        fun parse(value: String): Mark = JSONObject(value).run {
            val a = getJSONArray("parts")
            val saved = optJSONArray("words")
            val words = if (saved == null) emptyList() else (0 until saved.length()).mapNotNull { i ->
                runCatching { SavedWord.parse(saved.getJSONObject(i)) }.getOrNull()
            }
            Mark(List(a.length()) { i -> a.getJSONArray(i).run { Piece(getInt(0),getInt(1),getString(2)) } },
                getString("chapter"),getBoolean("paged"),getInt("color"),getString("note"),getString("id"),words)
        }
    }
}

internal enum class Tool(val title: String) {
    WORD("查词"), TRANSLATE("翻译"), EXPLAIN("讲解"), SUMMARY("提炼"), QUIZ("自测"), ASK("提问");
    fun question(language: String) = when (this) {
        WORD -> "使用$language 给出词语在此处的含义、读音、词性和一个简短例句。优先解释重点选文。"
        TRANSLATE -> "将重点选文（若无则为书摘）准确自然地翻译为$language，保留段落。若原文已经是目标语言，改写成通顺白话。"
        EXPLAIN -> "用通俗中文解释重点选文（若无则为书摘）的意思、关键概念和推理，给一个具体例子。"
        SUMMARY -> "提炼书摘的核心观点和三条要点，区分作者的论断与证据。"
        QUIZ -> "基于书摘出三道有助于理解的自测题，先列问题，最后单独列出简短参考答案。"
        ASK -> ""
    }
}
internal enum class Scope(val label: String) { QUOTE("选文"), PAGE("本页"), CHAPTER("本章"), AROUND("前后文") }
internal data class Request(val tool: Tool, val focus: Mark?, val fromShelf: Boolean = false,
    val lines: LineRange? = null)

internal fun ReaderText.plain() = when (this) {
    is ReaderText.Text -> line.text
    is ReaderText.Chapter -> title
    else -> ""
}

// Compose may join adjacent selectable blocks without paragraph separators.
internal fun locate(visible: List<Piece>, selected: String, touch: Pair<Int, Int>?): List<Piece> {
    val needle = selected.filterNot(Char::isWhitespace)
    if (needle.isEmpty()) return emptyList()
    val haystack = StringBuilder()
    val map = ArrayList<Pair<Int, Int>>()
    var near = 0
    visible.forEachIndexed { i, p ->
        p.text.forEachIndexed { j, c ->
            if (touch != null && p.section == touch.first && p.start + j <= touch.second) near = map.size
            if (!c.isWhitespace()) {
                haystack.append(c)
                map.add(i to j)
            }
        }
    }
    var start = -1
    var best = Int.MAX_VALUE
    var from = 0
    while (from < map.size) {
        val hit = haystack.indexOf(needle, from)
        if (hit < 0) break
        val distance = kotlin.math.abs(near - near.coerceIn(hit, hit + needle.lastIndex))
        if (distance < best) { start = hit; best = distance }
        if (distance == 0) break
        from = hit + 1
    }
    if (start < 0) return emptyList()
    val (a, first) = map[start]
    val (b, last) = map[start + needle.lastIndex]
    return (a..b).map { i ->
        val p = visible[i]
        val lo = if (i == a) first else 0
        Piece(p.section, p.start + lo, p.text.substring(lo, if (i == b) last + 1 else p.text.length))
    }.filter { it.text.isNotBlank() }
}

internal fun markStorage(context: Context, path: String) = context.getSharedPreferences(
    "leaf-marks-" + UUID.nameUUIDFromBytes(path.toByteArray()), Context.MODE_PRIVATE
)

internal class Study(
    private val context: Context, path: String, val pages: PageSession?,
    val entries: List<ReaderText>, val list: LazyListState
) {
    private val prefs = markStorage(context, path)
    var marks by mutableStateOf(prefs.all.values.mapNotNull { runCatching { Mark.parse(it as String) }.getOrNull() }
        .sortedWith(compareBy({ it.pieces.first().section }, { it.pieces.first().start })))
    var shelf by mutableStateOf(false)
    var request by mutableStateOf<Request?>(null)
    var page by mutableStateOf(emptyList<Piece>())
    var sectionBlocks: List<Piece> = emptyList()
    fun excerpt(mark: Mark): String {
        val blocks = if (paged) sectionBlocks.ifEmpty { page } else {
            val start = maxOf(0, mark.pieces.first().section - 3)
            val end = minOf(entries.lastIndex, mark.pieces.last().section + 3)
            (start..end).map { Piece(it, 0, entries[it].plain()) }
        }
        return wordContext(blocks, mark)
    }
    fun saveWord(focus: Mark, word: SavedWord) {
        val mark = marks.firstOrNull { it.paged == focus.paged && it.pieces == focus.pieces } ?: focus
        save(mark.copy(words = listOf(word) + mark.words.filterNot { it.language == word.language }))
    }
    val anchors = mutableMapOf<Pair<Int, Int>, TextAnchor>()
    var touch: Pair<Int,Int>? = null
    var title = ""
    val paged get() = pages != null
    fun visible(): List<Piece> {
        if (paged) return page
        return list.layoutInfo.visibleItemsInfo.mapNotNull { info ->
            val text = entries.getOrNull(info.index)?.plain() ?: return@mapNotNull null
            val offset = touch?.takeIf { it.first == info.index }?.second ?: 0
            val start = (offset - 6000).coerceIn(0, (text.length - 12000).coerceAtLeast(0))
            Piece(info.index, start, text.substring(start, minOf(start + 12000, text.length)))
        }.filter { it.text.isNotBlank() }
    }
    fun message(value: String) = Toast.makeText(context, value, Toast.LENGTH_SHORT).show()
    fun select(action: String, selected: String, rect: androidx.compose.ui.geometry.Rect) {
        val parts = locate(visible(), selected, touch)
        if (parts.isEmpty()) { message("未定位到选文，请在当前页重新选择"); return }
        val saved = marks.firstOrNull { it.paged == paged && it.pieces == parts }
        val focus = saved ?: Mark(parts, title, paged)
        if (action == "划线") {
            if (saved == null) save(focus)
            message(if (saved == null) "已收藏到本书划线" else "这段文字已收藏")
        } else {
            val tool = Tool.entries.first { it.title == action }
            val lines = if (tool == Tool.WORD) selectedLines(parts, anchors, rect) else null
            request = Request(tool, focus, lines = lines)
        }
    }
    fun save(mark: Mark) {
        prefs.edit().putString(mark.id, mark.json()).apply()
        if (mark.words.isNotEmpty()) WidgetViews.invalidate(context, CardType.WORD)
        marks = (marks.filterNot { it.id == mark.id } + mark)
            .sortedWith(compareBy({ it.pieces.first().section }, { it.pieces.first().start }))
    }
    fun remove(mark: Mark) {
        prefs.edit().remove(mark.id).apply()
        if (mark.words.isNotEmpty()) WidgetViews.invalidate(context, CardType.WORD)
        marks = marks.filterNot { it.id == mark.id }
    }
    fun decorate(
        text: AnnotatedString, section: Int, origin: Int, paper: Color = Color.White,
        paragraph: AnnotatedString? = text, paragraphOrigin: Int = origin
    ): AnnotatedString {
        val pending = request?.takeIf { it.tool == Tool.WORD }?.focus
        val painted = if (pending != null && marks.none { it.id == pending.id }) marks + pending else marks
        if (painted.isEmpty()) return text
        return buildAnnotatedString {
            append(text)
            painted.forEach { mark ->
                if (mark.paged == paged) for (part in mark.pieces) {
                    val start = part.start - origin
                    val end = start + part.text.length
                    if (part.section != section || end <= 0 || start >= text.length ||
                        paragraph?.text?.startsWith(part.text, part.start - paragraphOrigin) != true) continue
                    addStyle(SpanStyle(background = markOnPaper(paper, mark.color, pending?.id == mark.id),
                        textDecoration = TextDecoration.Underline), maxOf(0, start), minOf(text.length, end))
                }
            }
        }
    }
    suspend fun jump(mark: Mark): Boolean {
        val at = mark.pieces.first()
        if (mark.paged != paged) {
            message(if (mark.paged) "请切换到分页模式再定位" else "请切换到滚动模式再定位")
            return false
        }
        if (pages != null && at.section in pages.source.sections.indices)
            pages.go(PageTarget(at.section, at.start))
        else if (pages == null && at.section in entries.indices) list.scrollToItem(at.section)
        else { message("原文位置已变化"); return false }
        shelf = false
        return true
    }

    suspend fun passage(range: Scope, focus: Mark?, snapshot: List<Piece>): String {
        if (range == Scope.QUOTE) return focus?.quote.orEmpty()
        if (range == Scope.PAGE) return snapshot.joinToString("\n") { it.text }.take(12000)
        val at = focus?.pieces?.firstOrNull() ?: snapshot.firstOrNull() ?: return ""
        return withContext(Dispatchers.Default) {
            val source = pages?.source
            val limit = if (range == Scope.CHAPTER) 24000 else 48000
            val count = source?.sections?.size ?: entries.size
            if (at.section !in 0 until count) return@withContext ""
            var left = at.section
            var right = at.section
            if (range == Scope.CHAPTER) {
                if (source != null) {
                    val chapter = source.sections[at.section]
                    left = source.start(chapter)
                    while (right + 1 < count && source.sections[right + 1] == chapter) right++
                } else {
                    while (left > 0 && entries[left] !is ReaderText.Chapter) left--
                    while (right + 1 < count && entries[right + 1] !is ReaderText.Chapter) right++
                }
            } else { left = 0; right = count - 1 }
            suspend fun read(i: Int): String =
                source?.load(i)?.joinToString("\n") { it.plain() } ?: entries[i].plain()
            val center = read(at.section)
            val cursor = at.start.coerceIn(0,center.length)
            val before = ArrayDeque<String>()
            val after = StringBuilder(center.substring(cursor, minOf(center.length, cursor + limit)))
            before.add(center.substring(maxOf(0, cursor - limit), cursor))
            var size = before.first().length
            var i = at.section - 1
            while (i >= left && size < limit / 2) {
                ensureActive()
                val part = read(i--).takeLast(limit) + "\n"
                before.addFirst(part)
                size += part.length
            }
            var j = at.section + 1
            while (j <= right && after.length < limit - minOf(limit / 2, size)) {
                ensureActive()
                after.append('\n').append(read(j++).take(limit))
            }
            val prefix = before.joinToString("").takeLast(maxOf(limit / 2, limit - after.length))
            prefix + after.take(limit - prefix.length)
        }
    }
}
