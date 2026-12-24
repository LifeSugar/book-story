// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.widget

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import ua.acclorite.book_story.data.paging.PageSourceFactory
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.domain.repository.BookRepository
import ua.acclorite.book_story.ui.study.savedVocabulary
import javax.inject.Inject
import javax.inject.Singleton

internal enum class CardType { WORD, QUOTE }

internal data class ReadingCard(
    val type: CardType,
    val text: String,
    val source: String = "",
    val bookId: Int = -1,
    val pronunciation: String = "",
    val meaning: String = "",
    val detail: String = "",
    val author: String = "",
    val sample: Boolean = false
) {
    val empty get() = bookId < 0 && !sample
    fun encode() = JSONObject().put("type", type.name).put("text", text).put("source", source)
        .put("book", bookId).put("sound", pronunciation).put("meaning", meaning)
        .put("detail", detail).put("author", author).toString()

    companion object {
        fun decode(value: String) = JSONObject(value).run {
            ReadingCard(CardType.valueOf(getString("type")), getString("text"), Excerpt.title(getString("source")),
                getInt("book"), getString("sound"), getString("meaning"), getString("detail"), optString("author"))
        }

        val sampleWord = ReadingCard(CardType.WORD, "serendipity", "示例词条", pronunciation = "/ˌserənˈdɪpəti/",
            meaning = "n.  偶然发现美好事物的幸运", sample = true)
        val sampleQuote = ReadingCard(CardType.QUOTE, "行到水穷处，坐看云起时。", "终南别业", author = "王维", sample = true)
    }
}

@Singleton
internal class WidgetDeck @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: BookRepository,
    private val sources: PageSourceFactory
) {
    private val prefs = context.getSharedPreferences("leaf-widget-cards", Context.MODE_PRIVATE)
    private val serial = Mutex()
    suspend fun books() = withContext(Dispatchers.IO) {
        repository.searchBooks("").getOrThrow().sortedBy { it.title }
    }
    fun filter(id: Int) = prefs.getInt("filter-$id", -1)
    fun current(id: Int) = prefs.getString("card-$id", null)?.let {
        runCatching { ReadingCard.decode(it) }.getOrNull()
    }
    fun clear(id: Int) {
        prefs.edit().remove("card-$id").remove("filter-$id").apply()
    }

    suspend fun draw(
        type: CardType, id: Int = -1, source: Int = filter(id),
        previous: ReadingCard? = current(id)
    ): ReadingCard = withContext(Dispatchers.IO) {
        serial.withLock {
            val library = books()
            val card = when (type) {
                CardType.WORD -> word(library, previous) ?: ReadingCard(
                    type, "还没有收藏的生词", "长按单词查词，点书签收藏词条"
                )
                CardType.QUOTE -> {
                    val choices = if (source < 0) library else library.filter { it.id == source }
                    quote(choices, previous) ?: ReadingCard(type, when {
                        library.isEmpty() -> "从一本书开始"
                        choices.isEmpty() -> "这本书已移出书柜"
                        else -> "暂未找到合适的句子"
                    }, if (library.isEmpty()) "先向书柜添加一本书" else "轻点卡片选择其他书籍")
                }
            }
            ensureActive()
            if (id > 0) prefs.edit().putString("card-$id", card.encode()).putInt("filter-$id", source).apply()
            card
        }
    }

    internal suspend fun word(library: List<Book>, previous: ReadingCard?): ReadingCard? {
        // Reservoir sampling avoids retaining all definitions from all books at once.
        var selected: ReadingCard? = null
        var same: ReadingCard? = null
        var count = 0
        for (book in library) {
            currentCoroutineContext().ensureActive()
            for (mark in savedVocabulary(context, book.filePath)) {
                val entry = mark.words.first().definition
                val headword = mark.quote.trim()
                val card = ReadingCard(CardType.WORD, headword, Excerpt.title(book.title), book.id, entry.sound,
                    listOf(entry.part, entry.meaning).filter(String::isNotBlank).joinToString("  "),
                    listOf(entry.clue, entry.example, entry.translation, entry.other).filter(String::isNotBlank)
                        .joinToString("\n\n"))
                if (headword.equals(previous?.text, true)) same = card
                else if (kotlin.random.Random.nextInt(++count) == 0) selected = card
            }
        }
        return selected ?: same
    }

    private suspend fun quote(library: List<Book>, previous: ReadingCard?): ReadingCard? {
        // Never load an entire PDF or FB2 in a launcher update. Reuse the reader's bounded sources.
        val candidates = library.filter {
            it.filePath.substringAfterLast('.').lowercase() in setOf("epub", "txt")
        }.shuffled().sortedBy { it.id == previous?.bookId }
        var fallback: ReadingCard? = null
        for (book in candidates.take(4)) {
            currentCoroutineContext().ensureActive()
            try {
                val source = sources.open(book)
                val body = source.sections.indices.toList().shuffled()
                    .sortedBy { if (source.sections.size > 4 && (it == 0 || it == source.sections.lastIndex)) 1 else 0 }
                for (index in body.take(4)) {
                    currentCoroutineContext().ensureActive()
                    val lines = source.load(index).filterIsInstance<ReaderText.Text>()
                    val texts = lines.shuffled().asSequence().take(72)
                        .flatMap { Excerpt.sentences(it.line.text).asSequence() }.take(90).toList()
                    val sentence = texts.filterNot { it == previous?.text }.randomOrNull()
                        ?: texts.firstOrNull() ?: continue
                    val name = book.title.substringBefore(": ").substringBefore("：")
                    val author = book.author.getAsString()?.takeIf(String::isNotBlank)
                    val card = ReadingCard(CardType.QUOTE, sentence, Excerpt.title(name), book.id,
                        detail = source.sections[index].title, author = author ?: "佚名")
                    if (sentence != previous?.text) return card
                    fallback = card
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Missing files, unsupported content and corrupt ZIP entries should not blank other widgets.
                continue
            }
        }
        return fallback
    }
}
