// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.data.paging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import ua.acclorite.book_story.domain.model.library.Book
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A small, disposable journal. The book database remains usable after Android clears cacheDir. */
@Singleton
class ReadingCache @Inject constructor(@ApplicationContext context: Context) {
    private val folder = File(context.cacheDir, "leaf-pages/resume")
    private val io = Dispatchers.IO.limitedParallelism(1)
    private val writer = CoroutineScope(SupervisorJob() + io)
    private var lastPrunedId: Int? = null // accessed only on io

    private fun file(id: Int, extension: String) = AtomicFile(File(folder, "$id.$extension"))
    private fun identity(book: Book) = UUID.nameUUIDFromBytes(book.filePath.toByteArray()).toString()
    private fun frameKey(book: Book, layout: Int) =
        "${identity(book)}/${book.scrollIndex}/${book.scrollOffset}/$layout"

    private inline fun AtomicFile.replace(write: (DataOutputStream) -> Unit) {
        folder.mkdirs()
        val stream = startWrite()
        try {
            val out = DataOutputStream(stream)
            write(out)
            out.flush()
            finishWrite(stream)
        } catch (failure: Throwable) {
            failWrite(stream)
            throw failure
        }
    }

    // Scheduled immediately, independently of debounced DB writes and rendering.
    fun checkpoint(book: Book, page: Int = 0, count: Int = 0) {
        if (book.id <= 0) return
        writer.launch {
            try {
                val target = file(book.id, "position")
                target.replace {
                    it.writeUTF(identity(book))
                    it.writeInt(book.scrollIndex)
                    it.writeInt(book.scrollOffset)
                    it.writeFloat(book.progress)
                    it.writeInt(page)
                    it.writeInt(count)
                }
                if (lastPrunedId == book.id) return@launch
                lastPrunedId = book.id
                folder.listFiles().orEmpty().filter { it.extension == "position" && it != target.baseFile }
                    .sortedByDescending { it.lastModified() }.drop(3)
                    .forEach { it.nameWithoutExtension.toIntOrNull()?.let(::removeFiles) }
            } catch (_: Exception) {
                // Low storage must never prevent turning the page.
            }
        }
    }

    private fun restoreFromDisk(book: Book): Book {
        return try {
            DataInputStream(file(book.id, "position").openRead()).use {
                require(it.readUTF() == identity(book))
                val index = it.readInt()
                val offset = it.readInt()
                val progress = it.readFloat()
                val page = it.readInt()
                val count = it.readInt()
                require(index >= 0 && progress in 0f..1f && page in 0..count)
                book.copy(scrollIndex = index, scrollOffset = offset, progress = progress)
            }
        } catch (_: Exception) { book }
    }

    suspend fun restore(book: Book) = withContext(io) { restoreFromDisk(book) }

    suspend fun preview(book: Book, layout: Int): Bitmap? = withContext(io) {
        try {
            DataInputStream(file(book.id, "page").openRead().buffered()).use {
                require(it.readUTF() == frameKey(book, layout))
                BitmapFactory.decodeStream(it)
            }
        } catch (_: Exception) { null }
    }

    // Store only a settled page, never the surrounding controls, menus or assistant.
    suspend fun store(book: Book, layout: Int, bitmap: Bitmap) = withContext(io) {
        val key = frameKey(book, layout)
        if (!file(book.id, "position").baseFile.exists() || frameKey(restoreFromDisk(book), layout) != key)
            return@withContext
        val scale = sqrt(2_600_000.0 / (bitmap.width.toDouble() * bitmap.height)).coerceAtMost(1.0)
        val preview = if (scale == 1.0) bitmap else Bitmap.createScaledBitmap(bitmap,
            (bitmap.width * scale).roundToInt().coerceAtLeast(1),
            (bitmap.height * scale).roundToInt().coerceAtLeast(1), true)
        try {
            ensureActive()
            file(book.id, "page").replace {
                it.writeUTF(key)
                check(preview.compress(Bitmap.CompressFormat.JPEG, 93, it))
            }
        } finally {
            if (preview !== bitmap) preview.recycle()
        }
    }

    private fun removeFiles(id: Int) {
        if (lastPrunedId == id) lastPrunedId = null
        file(id, "position").delete()
        file(id, "page").delete()
    }

    suspend fun remove(id: Int) = withContext(io) { removeFiles(id) }
}
