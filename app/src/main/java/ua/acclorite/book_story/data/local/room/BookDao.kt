/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.data.local.room

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import ua.acclorite.book_story.data.local.dto.BookEntity

data class ShelfBook(@Embedded val book: BookEntity, val lastOpened: Long?)

@Dao
interface BookDao {
    // Aggregate once rather than loading the entire related book for each row.
    @Query("""
        SELECT b.*, visits.lastOpened FROM bookentity AS b
        LEFT JOIN (
            SELECT bookId, MAX(time) AS lastOpened FROM historyentity GROUP BY bookId
        ) AS visits ON visits.bookId = b.id
        WHERE LOWER(b.title) LIKE '%' || LOWER(:query) || '%'
    """)
    suspend fun searchShelf(query: String): List<ShelfBook>

    @Query("""
        UPDATE bookentity SET scrollIndex = :section, scrollOffset = :offset, progress = :progress
        WHERE id = :id AND filePath = :path
    """)
    suspend fun updatePosition(id: Int, path: String, section: Int, offset: Int, progress: Float): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(
        book: BookEntity
    )

    @Query(
        """
        SELECT * FROM bookentity
        WHERE LOWER(title) LIKE '%' || LOWER(:query) || '%'
    """
    )
    suspend fun searchBooks(query: String): List<BookEntity>

    @Query("SELECT * FROM bookentity WHERE id=:id")
    suspend fun findBookById(id: Int): BookEntity?

    @Delete
    suspend fun deleteBook(book: BookEntity): Int

    @Update
    suspend fun updateBook(book: BookEntity): Int
}