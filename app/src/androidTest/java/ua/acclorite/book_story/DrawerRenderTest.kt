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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.savedstate.*
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.ui.study.*

class DrawerRenderTest {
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
    @Test fun bothEdgesAndReturn() {
        val test = InstrumentationRegistry.getInstrumentation()
        val ctx = test.targetContext
        val images = ImageReader.newInstance(1080, 2340, PixelFormat.RGBA_8888, 3)
        images.setOnImageAvailableListener({ it.acquireLatestImage()?.close() }, android.os.Handler(ctx.mainLooper))
        val display = ctx.getSystemService(DisplayManager::class.java).createVirtualDisplay(
            "Leaf drawer test", 1080, 2340, 480, images.surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION)
        lateinit var view: ComposeView
        lateinit var owner: Owner
        lateinit var dialog: Presentation
        val path = "drawer-" + UUID.randomUUID()
        val study = Study(ctx, path, null, emptyList(), LazyListState())
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val lines = listOf(
            "We left the harbor before dawn.",
            "By the time we reached the point,",
            "the tide had turned.",
            "A silver line appeared beneath",
            "the clouds, and one by one the",
            "lanterns on the pier went out.",
            "",
            "My father folded his chart and",
            "put it back inside his coat.",
            "“Listen,” he said. “You can hear",
            "the water under the boards.",
            "The tide is coming in.”",
            "",
            "We sat there for an hour, our",
            "feet just above the waves, until",
            "the little red boat was afloat.",
            "Then he untied the rope and",
            "handed me the oars."
        )
        fun ui(action: () -> Unit) {
            val task = FutureTask<Unit> { action() }
            android.os.Handler(ctx.mainLooper).post(task)
            task.get(5, TimeUnit.SECONDS)
        }
        fun frame(name: String): Bitmap {
            Thread.sleep(750)
            val bitmap = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888)
            val copied = CompletableFuture<Int>()
            PixelCopy.request(dialog.window!!, bitmap, { copied.complete(it) }, android.os.Handler(ctx.mainLooper))
            assertEquals(PixelCopy.SUCCESS, copied.get(4, TimeUnit.SECONDS))
            if (InstrumentationRegistry.getArguments().getString("preview") == "yes") {
                ctx.openFileOutput("drawer-$name.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            return bitmap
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
                    CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides owner,
                        LocalStudy provides study) {
                        DictionaryLayers(study, define = { _, _ ->
                            calls.incrementAndGet()
                            Definition("/taɪd/", "n. 名词", "潮汐，潮水。",
                                "We walked along the beach at low tide.", "退潮时，我们沿着海滩散步。", "原文说的是海水涨落。", "趋势")
                        }) {
                            Column(Modifier.fillMaxSize().background(Color(0xFFF7F2E7)).padding(top = 60.dp)) {
                                lines.forEachIndexed { i, text ->
                                    val anchor = rememberTextAnchor(i, 0)
                                    Text(study.decorate(AnnotatedString(text), i, 0),
                                        Modifier.height(34.dp).padding(start = 22.dp)
                                            .selectionAnchor(anchor),
                                        onTextLayout = { anchor.layout = it },
                                        fontSize = 18.sp, fontFamily = FontFamily.Serif,
                                        color = Color(0xFF3A332D))
                                }
                            }
                        }
                    }
                }
                dialog.show()
            }
            Thread.sleep(400)
            if (android.os.Build.VERSION.SDK_INT >= 30) ui {
                val camera = android.graphics.Insets.of(0, 91, 0, 0)
                val inset = android.view.WindowInsets.Type.displayCutout()
                view.dispatchApplyWindowInsets(android.view.WindowInsets.Builder()
                    .setInsets(inset, camera).setInsetsIgnoringVisibility(inset, camera).build())
            }
            val before = frame("before")
            for (i in listOf(2, 11)) {
                val y = 180 + i * 102
                ui {
                    val focus = Mark(listOf(Piece(i, 4, "tide")), "Test", false)
                    val bounds = selectedLines(focus.pieces, study.anchors, Rect.Zero)
                    assertEquals(y.toFloat(), bounds.top, 1f)
                    study.request = Request(Tool.WORD, focus, lines = bounds)
                }
                val after = frame("line$i")
                val band = if (i == 2) y + 130 else y - 120
                assertTrue(android.graphics.Color.red(after.getPixel(20, band)) < 130)
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    assertTrue((0..1079).all { after.getPixel(it, 64) == before.getPixel(it, 64) })
                }
                assertEquals(before.getPixel(20, y + 12), after.getPixel(20, y + 12))
                assertTrue((0..1079).any { after.getPixel(it, y + 32) != before.getPixel(it, y + 32) })
                ui { owner.onBackPressedDispatcher.onBackPressed() }
                val closed = frame("closed")
                assertNull(study.request)
                assertTrue(before.sameAs(closed))
            }
            val focus = Mark(listOf(Piece(2, 4, "tide")), "Test", false)
            fun openWord() = ui {
                val bounds = selectedLines(focus.pieces, study.anchors, Rect.Zero)
                study.request = Request(Tool.WORD, focus, lines = bounds)
            }
            openWord()
            Thread.sleep(650)
            ui {
                // Tap the bookmark in the full-width drawer.
                val now = android.os.SystemClock.uptimeMillis()
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val event = MotionEvent.obtain(now, now + action * 18L, action, 804f, 560f, 0)
                    view.dispatchTouchEvent(event)
                    event.recycle()
                }
            }
            Thread.sleep(200)
            assertEquals("潮汐，潮水。", study.marks.single().words.single().definition.meaning)
            ui { owner.onBackPressedDispatcher.onBackPressed() }
            Thread.sleep(450)
            val previousCalls = calls.get()
            openWord()
            Thread.sleep(650)
            assertEquals(previousCalls, calls.get())
        } finally {
            ui {
                dialog.dismiss()
                owner.lifecycle.currentState = Lifecycle.State.DESTROYED
            }
            ctx.deleteSharedPreferences("leaf-marks-" + UUID.nameUUIDFromBytes(path.toByteArray()))
            display.release()
            images.close()
        }
    }
}
