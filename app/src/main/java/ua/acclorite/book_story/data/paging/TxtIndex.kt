// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.data.paging

import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.*
import ua.acclorite.book_story.data.parser.MarkdownParser
import ua.acclorite.book_story.data.parser.txt.TxtHeadings
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.domain.model.reader.ReaderText.Chapter
import java.io.*
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.util.UUID

internal object TxtIndex {
    private const val VERSION = 3
    private const val LIMIT = 12288
    private data class Block(val chapter: Chapter, val offset: Long, val length: Int, val heading: Boolean)

    suspend fun open(
        folder: File, id: Int, uri: String, name: String, size: Long, modified: Long,
        markdown: MarkdownParser, stream: () -> InputStream?
    ): PageSource = withContext(Dispatchers.IO) {
        folder.mkdirs()
        val path = File(folder, "$id.bin")
        val identity = UUID.nameUUIDFromBytes("$VERSION|$uri|$size|$modified".toByteArray()).toString()
        val cached = if (modified > 0 && size > 0 && path.isFile) runCatching {
            RandomAccessFile(path, "r").use { f ->
                require(f.readUTF() == identity)
                f.seek(f.readLong())
                val count = f.readInt()
                require(count in 1..(f.length() / 13))
                val blocks = ArrayList<Block>(count)
                repeat(count) {
                    val start = f.readLong()
                    val length = f.readInt()
                    val heading = f.readBoolean()
                    val chapter = if (heading) Chapter(title = f.readUTF(), nested = false)
                        else blocks.last().chapter
                    blocks.add(Block(chapter, start, length, heading))
                }
                blocks
            }
        }.getOrNull() else null
        val blocks = cached ?: run {
            val tmp = File.createTempFile("index-", ".tmp", folder)
            try {
                fun build(legacy: Boolean): List<Block> = RandomAccessFile(tmp, "rw").use { f ->
                    f.setLength(0)
                    f.writeUTF(identity)
                    val pointer = f.filePointer
                    f.writeLong(0)
                    val result = ArrayList<Block>()
                    val body = StringBuilder()
                    var chapter: Chapter? = null
                    var heading = true
                    fun flush() {
                        val title = chapter ?: return
                        val bytes = body.toString().toByteArray()
                        result.add(Block(title, f.filePointer, bytes.size, heading))
                        f.write(bytes)
                        body.setLength(0)
                        heading = false
                    }
                    fun accept(raw: String, continuation: Boolean) {
                        val line = raw.removePrefix("\uFEFF").trim()
                        if (line.isBlank()) return
                        val title = if (continuation) null else TxtHeadings.title(line)
                        if (title != null) {
                            flush()
                            chapter = Chapter(title = title, nested = false)
                            heading = true
                        } else {
                            if (chapter == null) chapter = Chapter(title = name.substringBeforeLast('.'), nested = false)
                            if (body.length + line.length > LIMIT) flush()
                            body.append(line).append('\n')
                        }
                    }
                    val input = requireNotNull(stream()).buffered()
                    input.use {
                        input.mark(4)
                        val a = input.read()
                        val b = input.read()
                        input.reset()
                        val charset = when {
                            a == 255 && b == 254 -> Charsets.UTF_16LE
                            a == 254 && b == 255 -> Charsets.UTF_16BE
                            legacy -> Charset.forName("GB18030")
                            else -> Charsets.UTF_8
                        }
                        val reader = InputStreamReader(input, charset.newDecoder())
                        val buffer = CharArray(8192)
                        val line = StringBuilder()
                        var continuation = false
                        while (true) {
                            ensureActive()
                            val n = reader.read(buffer)
                            if (n < 0) break
                            for (i in 0 until n) {
                                val ch = buffer[i]
                                if (ch == '\r' || ch == '\n') {
                                    accept(line.toString(), continuation)
                                    line.setLength(0)
                                    continuation = false
                                } else {
                                    line.append(ch)
                                    if (line.length >= 2048 && !ch.isHighSurrogate()) {
                                        accept(line.toString(), true)
                                        line.setLength(0)
                                        continuation = true
                                    }
                                }
                            }
                        }
                        accept(line.toString(), continuation)
                    }
                    flush()
                    require(result.isNotEmpty())
                    val directory = f.filePointer
                    f.writeInt(result.size)
                    for (block in result) {
                        f.writeLong(block.offset)
                        f.writeInt(block.length)
                        f.writeBoolean(block.heading)
                        if (block.heading) f.writeUTF(block.chapter.title)
                    }
                    f.seek(pointer)
                    f.writeLong(directory)
                    result
                }
                val result = try { build(false) } catch (_: CharacterCodingException) { build(true) }
                ensureActive()
                java.nio.file.Files.move(
                    tmp.toPath(), path.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
                result
            } finally {
                tmp.delete()
            }
        }
        path.setLastModified(System.currentTimeMillis())
        var total = path.length()
        folder.listFiles()?.filter { it != path && it.extension == "bin" }
            ?.sortedByDescending { it.lastModified() }?.forEach {
                total += it.length()
                if (total > 256L * 1024 * 1024) it.delete()
            }
        PageSource(blocks.map { it.chapter }, blocks.map { it.length.toLong() }) { i ->
            withContext(Dispatchers.IO) {
                val block = blocks[i]
                val bytes = ByteArray(block.length)
                RandomAccessFile(path, "r").use { f ->
                    check(f.readUTF() == identity)
                    f.seek(block.offset)
                    f.readFully(bytes)
                }
                buildList {
                    if (block.heading) add(block.chapter)
                    for (line in bytes.decodeToString().lineSequence()) {
                        if (line.isEmpty()) continue
                        add(if (line == "---" || line == "***") ReaderText.Separator
                            else ReaderText.Text(if (line.any { it in "*_[]<>\\&~" || it.code == 96 })
                                markdown.parse(line) else AnnotatedString(line)))
                    }
                }
            }
        }
    }
}
