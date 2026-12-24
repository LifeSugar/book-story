// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.data.local.dto.BookEntity
import ua.acclorite.book_story.data.local.dto.HistoryEntity
import ua.acclorite.book_story.data.local.room.BookDatabase

class ShelfQueryDeviceTest {
    @Test fun latestVisitAndPositionAreIndependentOfMetadata() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, BookDatabase::class.java).build()
        try {
            val books = db.bookDao
            val book = BookEntity(id = 1, title = "Morning", author = "R.", description = "Test",
                filePath = "sample.epub", scrollIndex = 0, scrollOffset = 0, progress = 0f,
                image = "test-cover", categories = listOf(1, 4))
            books.insertBook(book)
            books.insertBook(book.copy(id = 2, title = "Night", filePath = "other.epub"))
            for (visit in listOf(20L, 30L, 10L)) {
                db.historyDao.insertHistory(HistoryEntity(bookId = 1, time = visit))
            }
            val shelf = books.searchShelf("").associateBy { it.book.id }
            assertEquals(2, shelf.size)
            assertEquals(30L, shelf.getValue(1).lastOpened)
            assertNull(shelf.getValue(2).lastOpened)
            assertEquals(book, books.searchShelf("MORN").single().book)
            assertEquals(0, books.updatePosition(1, "replaced", 2, 0, .5f))
            assertEquals(1, books.updatePosition(1, book.filePath, 3, 40.inv(), .42f))
            assertEquals(book.copy(scrollIndex = 3, scrollOffset = 40.inv(), progress = .42f),
                books.findBookById(1))
            db.historyDao.deleteHistoryForBook(1)
            assertNull(books.searchShelf("Morning").single().lastOpened)
        } finally {
            db.close()
        }
    }
}
