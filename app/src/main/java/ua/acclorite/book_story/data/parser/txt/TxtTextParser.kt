/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.data.parser.txt

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.AnnotatedString
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import ua.acclorite.book_story.data.model.file.CachedFile
import ua.acclorite.book_story.data.parser.MarkdownParser
import ua.acclorite.book_story.data.parser.TextParser
import ua.acclorite.book_story.domain.model.reader.ReaderText
import javax.inject.Inject

private const val TXT_TAG = "TXT Parser"

class TxtTextParser @Inject constructor(
    private val markdownParser: MarkdownParser
) : TextParser {

    override suspend fun parse(cachedFile: CachedFile): List<ReaderText> =
        parseStream(cachedFile.name, cachedFile::openInputStream)

    internal suspend fun parseStream(
        name: String, open: () -> java.io.InputStream?
    ): List<ReaderText> =
        withContext(Dispatchers.IO) {
            fun readBook(legacy: Boolean): List<ReaderText> {
                val result = mutableListOf<ReaderText>()
                val stream = open() ?: return emptyList()
                stream.buffered().use { input ->
                    input.mark(4)
                    val a = input.read()
                    val b = input.read()
                    input.reset()
                    val encoding = when {
                        a == 0xff && b == 0xfe -> Charsets.UTF_16LE
                        a == 0xfe && b == 0xff -> Charsets.UTF_16BE
                        legacy -> Charset.forName("GB18030")
                        else -> Charsets.UTF_8
                    }
                    // Strict UTF-8 avoids silently replacing Chinese text with U+FFFD.
                    val reader = if (encoding == Charsets.UTF_8)
                        java.io.InputStreamReader(input, encoding.newDecoder()).buffered()
                    else input.bufferedReader(encoding)
                    reader.forEachLine { raw ->
                        ensureActive()
                        val line = raw.removePrefix("\uFEFF").trim()
                        if (line.isEmpty()) return@forEachLine
                        val heading = TxtHeadings.title(line)
                        if (result.isEmpty() && heading == null) {
                            result.add(ReaderText.Chapter(
                                title = name.substringBeforeLast("."),
                                nested = false
                            ))
                        }
                        result.add(when {
                            heading != null -> ReaderText.Chapter(title = heading, nested = false)
                            line == "***" || line == "---" -> ReaderText.Separator
                            else -> ReaderText.Text(
                                if (line.any { it in "*_[]<>\u0060\\&~" } || line.startsWith("#"))
                                    markdownParser.parse(line)
                                else AnnotatedString(line)
                            )
                        })
                    }
                }
                if (result.size == 1 && result.first() is ReaderText.Chapter) {
                    val title = (result.first() as ReaderText.Chapter).title
                    result[0] = ReaderText.Chapter(
                        title = name.substringBeforeLast("."), nested = false
                    )
                    result.add(ReaderText.Text(AnnotatedString(title)))
                }
                return result
            }
            try {
                try {
                    readBook(legacy = false)
                } catch (_: CharacterCodingException) {
                    readBook(legacy = true)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TXT_TAG, "TXT read failed", error)
                emptyList()
            }
        }
}
