// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.data.paging.ReadingCache
import ua.acclorite.book_story.domain.model.library.Book
import java.io.File
import java.util.UUID

class ReadingCacheDeviceTest {
    @Test fun restoresAnchorsAndOnlyMatchingFrames() = runBlocking<Unit> {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(app.cacheDir, "cache-test-${UUID.randomUUID()}")
        val context = object : android.content.ContextWrapper(app) {
            override fun getCacheDir(): File = dir
        }
        val cache = ReadingCache(context)
        val original = Book.default.copy(id = 21, filePath = "example.epub")
        val anchor = original.copy(scrollIndex = 3, scrollOffset = 1724.inv(), progress = .72f)
        val page = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        try {
            assertEquals(original, cache.restore(original))
            cache.checkpoint(anchor, 4, 8)
            cache.store(anchor, 12, page)
            val reopened = ReadingCache(context)
            assertEquals(anchor, reopened.restore(original))
            val restored = requireNotNull(reopened.preview(anchor, 12))
            assertEquals(360, restored.width)
            restored.recycle()
            assertNull(reopened.preview(anchor, 13))
            assertNull(reopened.preview(original, 12))
            val different = original.copy(filePath = "different.epub")
            assertEquals(different, reopened.restore(different))
            val next = anchor.copy(scrollOffset = 1849.inv(), progress = .74f)
            reopened.checkpoint(next, 5, 8)
            assertEquals(next, reopened.restore(original))
            assertNull(reopened.preview(next, 12))
            reopened.remove(original.id)
            assertNull(reopened.preview(anchor, 12))
            assertEquals(original, reopened.restore(original))
        } finally {
            page.recycle()
            dir.deleteRecursively()
        }
    }

    @Test fun rapidCheckpointsKeepLatestAndStorageIsBounded() = runBlocking<Unit> {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(app.cacheDir, "cache-test-${UUID.randomUUID()}")
        val cache = ReadingCache(object : android.content.ContextWrapper(app) {
            override fun getCacheDir(): File = dir
        })
        try {
            val book = Book.default.copy(id = 1, filePath = "book.txt")
            for (i in 1..8) cache.checkpoint(book.copy(id = i))
            for (i in 1..9) cache.checkpoint(book.copy(scrollIndex = i, scrollOffset = 42))
            assertEquals(9, cache.restore(book).scrollIndex)
            assertEquals(4, dir.walk().count { it.extension == "position" })
            val saved = dir.walk().first { it.name == "1.position" }
            saved.writeBytes(byteArrayOf(0, 0, 0))
            assertEquals(book, cache.restore(book))
        } finally {
            dir.deleteRecursively()
        }
    }
}
