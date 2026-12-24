// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.data.paging

import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.acclorite.book_story.data.parser.MarkdownParser
import ua.acclorite.book_story.data.parser.epub.EpubTextParser
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.domain.model.reader.ReaderText.Chapter
import ua.acclorite.book_story.domain.service.FileProvider
import ua.acclorite.book_story.domain.use_case.book.GetTextUseCase
import java.io.File
import javax.inject.Inject

// A large chapter may have several bounded sections, sharing one TOC entry.
class PageSource(
    val sections: List<Chapter>,
    weights: List<Long>,
    val load: suspend (Int) -> List<ReaderText>
) {
    val chapters = sections.distinctBy { it.id }
    private val starts = LongArray(weights.size + 1)
    private val first = HashMap<Chapter, Int>()

    init {
        require(weights.isNotEmpty() && sections.size == weights.size)
        for (i in weights.indices) {
            starts[i + 1] = starts[i] + weights[i].coerceAtLeast(1)
            first.putIfAbsent(sections[i], i)
        }
    }

    fun start(chapter: Chapter) = first[chapter] ?: 0
    fun sectionAt(progress: Float): Int {
        val pos = (progress.toDouble() * starts.last()).toLong()
        val hit = starts.binarySearch(pos)
        return (if (hit < 0) -hit - 2 else hit).coerceIn(sections.indices)
    }

    fun within(index: Int, progress: Float): Float =
        ((progress.toDouble() * starts.last() - starts[index]) /
            (starts[index + 1] - starts[index])).toFloat().coerceIn(0f, 1f)

    fun progress(index: Int, fraction: Float, chapterOnly: Boolean = false): Float {
        val chapter = sections[index]
        val begin = if (chapterOnly) start(chapter) else 0
        var end = if (chapterOnly) index + 1 else sections.size
        while (end < sections.size && sections[end] == chapter) end++
        return ((starts[index] - starts[begin] +
            (starts[index + 1] - starts[index]) * fraction.toDouble()) /
            (starts[end] - starts[begin])).toFloat().coerceIn(0f, 1f)
    }
}

class PageSourceFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val files: FileProvider,
    private val markdown: MarkdownParser,
    private val epub: EpubTextParser,
    private val getText: GetTextUseCase
) {
    suspend fun open(book: Book): PageSource = withContext(Dispatchers.IO) {
        val file = files.getFileFromBook(book).getOrThrow()
        when (file.name.substringAfterLast('.').lowercase()) {
            "txt" -> TxtIndex.open(
                File(context.cacheDir, "leaf-pages"), book.id,
                file.uri.toString(), file.name, file.size, file.lastModified,
                markdown, file::openInputStream
            )
            "epub" -> epub.openPages(file)
            else -> {
                val text = getText(book.id)
                require(text.isNotEmpty())
                val starts = text.indices.filter { it == 0 || text[it] is Chapter }
                val chapters = starts.map { text[it] as? Chapter ?: Chapter(title = book.title, nested = false) }
                val ends = starts.drop(1) + text.size
                PageSource(chapters, starts.indices.map { (ends[it] - starts[it]).toLong() }) {
                    text.subList(starts[it], ends[it])
                }
            }
        }
    }
}
