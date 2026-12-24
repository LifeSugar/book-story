// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import kotlinx.coroutines.runBlocking
import java.util.UUID
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.ui.study.*
import android.util.SizeF
import android.view.View
import android.widget.ImageView
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.widget.*

class WidgetDeviceTest {
    @Test fun storedWordsAreReadOfflineAndDoNotRepeat() = runBlocking<Unit> {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val testBook = Book.default.copy(id = 42, title = "Test", filePath = "widget-" + UUID.randomUUID())
        val storage = markStorage(ctx, testBook.filePath)
        val deck = ctx.widgetDeck()
        try {
            assertNull(deck.word(listOf(testBook), null))
            for (word in listOf("lane", "harbor")) {
                val def = Definition("ipa", "noun", "sense", "example", "translation", "clue", "")
                val mark = Mark(listOf(Piece(0, 0, word)), "test", true,
                    words = listOf(SavedWord("test", "test", "test", def)))
                storage.edit().putString(mark.id, mark.json()).apply()
            }
            val plainMark = Mark(listOf(Piece(0, 12, "only a highlight")), "test", true)
            storage.edit().putString(plainMark.id, plainMark.json()).putString("broken", "{").apply()
            val saved = savedVocabulary(ctx, testBook.filePath).toList()
            assertEquals(setOf("lane", "harbor"), saved.map { it.quote }.toSet())
            assertTrue(saved.all { it.words.single().matches("translation") })
            assertTrue(saved.all { it.words.single().context == "test" })
            val one = requireNotNull(deck.word(listOf(testBook), null))
            val two = requireNotNull(deck.word(listOf(testBook), one))
            assertNotEquals(one.text, two.text)
            assertTrue(one.meaning.contains("sense") && two.detail.contains("translation"))
        } finally {
            ctx.deleteSharedPreferences("leaf-marks-" + UUID.nameUUIDFromBytes(testBook.filePath.toByteArray()))
        }
    }

    @Test fun bothProvidersAndLauncherViews() {
        val test = InstrumentationRegistry.getInstrumentation()
        val ctx = test.targetContext
        val providers = AppWidgetManager.getInstance(ctx).installedProviders
        val cards = listOf(
            ReadingCard(CardType.WORD, "serendipity", "A quiet afternoon", 18, "/ˌserənˈdɪpəti/", "n. 无意间的美好发现"),
            ReadingCard(CardType.QUOTE, "行到水穷处，坐看云起时。", "终南别业", 19, author = "王维")
        )
        for (card in cards) {
            assertEquals(card, ReadingCard.decode(card.encode()))
            val info = providers.first { it.provider == card.type.provider(ctx) }
            for (size in listOf(SizeF(172f, 108f), SizeF(322f, 152f), SizeF(360f, 228f))) {
                val views = WidgetViews.build(ctx, -1, card, size)
                test.runOnMainSync {
                    val host = AppWidgetHostView(ctx)
                    val d = ctx.resources.displayMetrics.density
                    host.setAppWidget(-1, info)
                    host.updateAppWidget(views)
                    val w = (size.width * d).toInt()
                    val h = (size.height * d).toInt()
                    host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    host.layout(0, 0, w, h)
                    val target = host.findViewById<ImageView>(R.id.leaf_widget_body)
                    assertNotNull(target)
                    assertNotNull(target.drawable)
                    assertTrue(target.contentDescription.contains(card.text))
                    assertTrue(target.hasOnClickListeners())
                    assertTrue(host.findViewById<View>(R.id.leaf_widget_refresh).hasOnClickListeners())
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    host.draw(Canvas(bitmap))
                    assertTrue(bitmap.getPixel(w / 2, h / 2) != 0)
                    bitmap.recycle()
                }
            }
        }
    }
}
