// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import android.app.Presentation
import android.graphics.Bitmap
import android.view.PixelCopy
import android.view.MotionEvent
import java.util.UUID
import java.util.concurrent.*
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.ImageReader
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.savedstate.*
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.ui.study.*

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import ua.acclorite.book_story.domain.model.reader.ColorPreset
import ua.acclorite.book_story.ui.reader.paperSelection
import ua.acclorite.book_story.ui.reader.readingColors
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.*
import ua.acclorite.book_story.data.paging.PageSource
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.presentation.reader.*
import ua.acclorite.book_story.ui.reader.PagedLayout

class WordSelectionTest {
    private class Owner : SavedStateRegistryOwner, OnBackPressedDispatcherOwner {
        override val lifecycle = LifecycleRegistry(this)
        override val onBackPressedDispatcher = OnBackPressedDispatcher()
        private val controller = SavedStateRegistryController.create(this)
        override val savedStateRegistry get() = controller.savedStateRegistry
        init {
            controller.performRestore(null)
            lifecycle.currentState = Lifecycle.State.RESUMED
        }
    }

    // A private, synthetic page. No reading history, network calls or live display capture.
    @Test fun words() = verify(false)
    @Test fun nightWords() = verify(true)

    private fun verify(dark: Boolean) {
        val colors = readingColors(ColorPreset.default, true, dark, false)
        val test = InstrumentationRegistry.getInstrumentation()
        val ctx = test.targetContext
        val images = ImageReader.newInstance(1080, 2340, PixelFormat.RGBA_8888, 3)
        images.setOnImageAvailableListener({ it.acquireLatestImage()?.close() }, android.os.Handler(ctx.mainLooper))
        val display = ctx.getSystemService(DisplayManager::class.java).createVirtualDisplay(
            "Leaf word test", 1080, 2340, 480, images.surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION)
        lateinit var view: ComposeView
        lateinit var owner: Owner
        lateinit var dialog: Presentation
        val body = "Bright lanterns guided the river boats through the narrow channel. The quiet waves rolled away. "
        val entries = listOf("Their story made them the unlikeliest competitors in the world.", "Under the bridge, the river shone.", body.repeat(60))
            .map { ReaderText.Text(AnnotatedString(it)) }
        val source = PageSource(listOf(ReaderText.Chapter(title = "Test", nested = false)), listOf(1L)) { entries }
        val session = PageSession(source, Book.default) {}
        val study = Study(ctx, "selection-" + UUID.randomUUID(), session, entries, LazyListState())
        val toolbar = object : TextToolbar {
            override var status = TextToolbarStatus.Hidden
            var copy: (() -> Unit)? = null
            var area = Rect.Zero
            override fun hide() { status = TextToolbarStatus.Hidden }
            override fun showMenu(rect: Rect, onCopyRequested: (() -> Unit)?, onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?, onSelectAllRequested: (() -> Unit)?) {
                status = TextToolbarStatus.Shown
                copy = onCopyRequested
                area = rect
            }
        }
        val copied = java.util.concurrent.atomic.AtomicReference("")
        fun ui(action: () -> Unit) {
            val task = FutureTask<Unit> { action() }
            android.os.Handler(ctx.mainLooper).post(task)
            task.get(5, TimeUnit.SECONDS)
        }
        try {
            ui {
                owner = Owner()
                dialog = Presentation(ctx, display.display)
                view = ComposeView(dialog.context)
                dialog.window!!.decorView.setViewTreeLifecycleOwner(owner)
                dialog.window!!.decorView.setViewTreeSavedStateRegistryOwner(owner)
                dialog.setContentView(view)
                view.setContent {
                    val style = TextStyle(color = colors.fontColor, fontSize = 18.sp, lineHeight = 28.sp, letterSpacing = 0.em,
                        textAlign = TextAlign.Justify, textIndent = TextIndent(firstLine = 36.sp),
                        lineBreak = LineBreak.Paragraph, fontFamily = FontFamily.Default)
                    val base = LocalClipboard.current
                    val clipboard = remember { object : Clipboard by base {
                        override suspend fun setClipEntry(clipEntry: ClipEntry?) {
                            copied.set(clipEntry?.clipData?.getItemAt(0)?.text.toString())
                        }
                    } }
                    CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides owner,
                        LocalTextSelectionColors provides paperSelection(colors.backgroundColor),
                        LocalStudy provides study, LocalTextToolbar provides toolbar, LocalClipboard provides clipboard) {
                        SelectionContainer {
                            PagedLayout(session, Modifier.fillMaxSize().background(colors.backgroundColor).padding(24.dp, 54.dp),
                                style, style, 9.dp, true, true, 1f, Alignment.Center, 0.dp, null, null, null, {}, paper = colors.backgroundColor)
                        }
                    }
                }
                dialog.show()
            }
            Thread.sleep(950)
            val issues = mutableListOf<String>()
            fun verifyInk(area: Rect) {
                val bitmap = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888)
                val copiedFrame = CompletableFuture<Int>()
                PixelCopy.request(dialog.window!!, bitmap, { copiedFrame.complete(it) }, android.os.Handler(ctx.mainLooper))
                assertEquals(PixelCopy.SUCCESS, copiedFrame.get(4, TimeUnit.SECONDS))
                // Compare both ends of the selection to actual ink, not to another caret calculation.
                fun inkAt(x: Int) = (area.top.toInt() + 3..area.top.toInt() + 60).any { y ->
                    val intensity = android.graphics.Color.red(bitmap.getPixel(x, y))
                    if (dark) intensity > 155 else intensity < 90
                }
                val l = area.left.toInt()
                val r = area.right.toInt()
                // Most of the space between letters must visibly differ from unselected paper.
                val selected = if (dark) 64..126 else 135..208
                val shaded = (l..r).sumOf { x ->
                    (area.top.toInt() + 4..area.top.toInt() + 58).count { y ->
                        android.graphics.Color.red(bitmap.getPixel(x, y)) in selected
                    }
                }
                if (dark && InstrumentationRegistry.getArguments().getString("savePaperPreview") == "yes") {
                    java.io.File(ctx.cacheDir, "leaf-night-selection.png").outputStream().use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
                assertTrue("Selection blends into paper ($shaded)", shaded > (r - l) * 16)
                assertTrue("First glyph outside selection", (l..l + 10).any(::inkAt))
                assertTrue("Last glyph outside selection", (r - 10..r).any(::inkAt))
                assertFalse("Selection cuts a letter", (l - 12..l - 3).any(::inkAt) || (r + 3..r + 12).any(::inkAt))
                bitmap.recycle()
            }
            fun press(word: String, last: Boolean, edge: Float) {
                var point = androidx.compose.ui.geometry.Offset.Zero
                var absolute = 0
                var expectedY = 0f
                ui {
                    val piece = if (last) study.page.last() else study.page.first()
                    val i = if (last) piece.text.lastIndexOf(word) else piece.text.indexOf(word)
                    check(i >= 0)
                    absolute = piece.start + i
                    val anchor = study.anchors.values.filter { it.origin <= absolute }.maxBy { it.origin }
                    val result = anchor.layout!!
                    val start = absolute - anchor.origin
                    val offset = if (edge < 0.5f) start else start + word.lastIndex
                    val box = result.getBoundingBox(offset)
                    val origin = anchor.coords!!.positionInRoot()
                    expectedY = origin.y + result.getLineTop(result.getLineForOffset(offset))
                    point = origin + androidx.compose.ui.geometry.Offset(box.left + box.width * edge, box.center.y)
                    copied.set("")
                    toolbar.copy = null
                }
                val now = android.os.SystemClock.uptimeMillis()
                fun touch(action: Int) = ui {
                    val properties = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER }
                    val coords = MotionEvent.PointerCoords().apply { x = point.x; y = point.y }
                    val event = MotionEvent.obtain(now, android.os.SystemClock.uptimeMillis(), action, 1,
                        arrayOf(properties), arrayOf(coords), 0, 0, 1f, 1f, 0, 0,
                        android.view.InputDevice.SOURCE_TOUCHSCREEN, 0)
                    view.dispatchTouchEvent(event)
                    event.recycle()
                }
                touch(MotionEvent.ACTION_DOWN)
                Thread.sleep(android.view.ViewConfiguration.getLongPressTimeout() + 180L)
                touch(MotionEvent.ACTION_UP)
                Thread.sleep(200)
                if (word == "them") verifyInk(toolbar.area)
                ui {
                    val area = toolbar.area
                    toolbar.copy?.invoke()
                    val actual = copied.get()
                    val hit = study.touch?.second ?: -1
                    val msg = "$word edge=$edge pos=$absolute x=$point hit=$hit got=$actual rect=$area top=$expectedY"
                    if (actual != word || hit !in absolute..absolute + word.length ||
                        kotlin.math.abs(area.top - expectedY) > 4f) issues.add(msg)
                }
                Thread.sleep(150)
            }
            press("them", false, .35f)
            press("river", true, .35f)
            press("river", true, .9f)
            press("channel", true, .35f)
            press("away", true, .35f)
            ui { check(session.turn(true)) }
            Thread.sleep(400)
            press("boats", false, .35f)
            press("river", true, .35f)
            assertTrue(issues.joinToString("\n"), issues.isEmpty())
        } finally {
            ui { dialog.dismiss(); owner.lifecycle.currentState = Lifecycle.State.DESTROYED }
            display.release()
            images.close()
        }
    }
}
