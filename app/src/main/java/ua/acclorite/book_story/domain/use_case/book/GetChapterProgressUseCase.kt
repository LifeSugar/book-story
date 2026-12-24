/*
 * Book's Story — free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * SPDX-License-Identifier: GPL-3.0-only
 */

package ua.acclorite.book_story.domain.use_case.book

import java.lang.ref.WeakReference
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.domain.model.reader.ReaderText.Chapter
import javax.inject.Inject

class GetChapterProgressUseCase @Inject constructor() {

    // Reader lists are immutable after loading. Do not keep the book or its images alive.
    private var source = WeakReference<List<ReaderText>>(null)
    private var starts = IntArray(0)

    @Synchronized
    private fun bounds(index: Int, text: List<ReaderText>): Pair<Int, Int>? {
        if (index !in text.indices) return null
        if (source.get() !== text) {
            starts = text.indices.filter { text[it] is Chapter }.toIntArray()
            source = WeakReference(text)
        }
        val hit = starts.binarySearch(index)
        val slot = if (hit >= 0) hit else -hit - 2
        if (slot < 0) return null
        return starts[slot] to starts.getOrElse(slot + 1) { text.size }
    }

    fun position(index: Int, text: List<ReaderText>): Pair<Int, Int> {
        val (start, end) = bounds(index, text) ?: return -1 to -1
        return (index - start) to (end - start - 1).coerceAtLeast(1)
    }

    operator fun invoke(index: Int, text: List<ReaderText>): Pair<Chapter?, Float> {
        val (start, end) = bounds(index, text) ?: return null to 0f
        val length = (end - start - 1).coerceAtLeast(1)
        return (text[start] as Chapter) to (index - start).toFloat() / length
    }
}
