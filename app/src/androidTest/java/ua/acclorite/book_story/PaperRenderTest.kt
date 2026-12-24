// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import android.app.Presentation
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.ImageReader
import android.os.Handler
import android.view.PixelCopy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.savedstate.*
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.data.paging.PageSource
import ua.acclorite.book_story.domain.model.library.Book
import ua.acclorite.book_story.domain.model.reader.ReaderText
import ua.acclorite.book_story.presentation.reader.PageSession
import ua.acclorite.book_story.ui.reader.PagedLayout
import ua.acclorite.book_story.ui.reader.ReaderProgressBar
import ua.acclorite.book_story.ui.settings.SettingsScaffold
import ua.acclorite.book_story.ui.theme.color.grayTheme
import ua.acclorite.book_story.ui.theme.model.HorizontalAlignment
import java.io.File
import java.util.concurrent.*

@OptIn(ExperimentalMaterial3Api::class)
class PaperRenderTest {
    private class Owner : SavedStateRegistryOwner {
        override val lifecycle = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)
        override val savedStateRegistry get() = controller.savedStateRegistry
        init {
            controller.performRestore(null)
            lifecycle.currentState = Lifecycle.State.RESUMED
        }
    }

    // Own presentation and fictional text. Never capture the user's screen or library.
    @Test fun fullBleedAndCancel() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val handler = Handler(ctx.mainLooper)
        val width = 720
        val height = 1560
        val images = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
        images.setOnImageAvailableListener({ it.acquireLatestImage()?.close() }, handler)
        val display = ctx.getSystemService(DisplayManager::class.java).createVirtualDisplay(
            "Leaf paper test", width, height, 320, images.surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION)
        lateinit var lifecycle: Owner
        lateinit var dialog: Presentation
        val sample = listOf(
            "每到深秋，城南那条安静的小路便铺满了银杏叶。我总是从小路的西头走进去，经过一段低矮的石墙，再拐进河边的旧书店。",
            "书店每天开门很早。天还没亮透，窗台上就有了一盏小灯。木门推开，门上的铜铃响了一声，伏在柜台上睡觉的花猫便睁开眼睛。",
            "我沿着靠窗的一排书架慢慢找过去，看到一本薄薄的旅行笔记。书页间夹着一片银杏叶，细长的叶柄朝外，露出一小截。",
            "叶子下面有一行铅笔写的小字。那年十月，河水清得可以看见桥洞里摇晃的天光。",
            "我抬起头，从书店的窗子望出去。石桥还在，桥边的银杏树却已经长得比屋顶更高了。",
            "一阵风从河面吹来，树叶簌簌落下。有人撑着一把深色的伞走过桥，伞面上也停着几片叶子。",
            "店主把窗子开了一条缝，给我倒了一杯热茶。花猫已经换了一个地方，蜷在窗边空着的藤椅上。",
            "我坐在它旁边，翻到下一页。远处传来卖早点的吆喝声，沿河的铺子一家接一家地开了门。"
        ).map { ReaderText.Text(AnnotatedString(it)) }
        val chapter = ReaderText.Chapter(title = "河边的书店", nested = false)
        val session = PageSession(PageSource(listOf(chapter), listOf(1L)) { sample }, Book.default) {}
        val preview = InstrumentationRegistry.getArguments().getString("savePaperPreview") == "yes"
        var settings by mutableStateOf(false)
        fun ui(action: () -> Unit) {
            val task = FutureTask<Unit> { action() }
            handler.post(task)
            task.get(5, TimeUnit.SECONDS)
        }
        fun capture(name: String): Bitmap {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val copied = CompletableFuture<Int>()
            PixelCopy.request(dialog.window!!, bitmap, { copied.complete(it) }, handler)
            assertEquals(PixelCopy.SUCCESS, copied.get(4, TimeUnit.SECONDS))
            if (preview) File(ctx.cacheDir, "leaf-$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            return bitmap
        }
        try {
            ui {
                lifecycle = Owner()
                dialog = Presentation(ctx, display.display)
                dialog.window!!.decorView.setViewTreeLifecycleOwner(lifecycle)
                dialog.window!!.decorView.setViewTreeSavedStateRegistryOwner(lifecycle)
                val view = ComposeView(dialog.context)
                dialog.setContentView(view)
                view.setContent {
                    val font = remember { FontFamily(Font(R.font.leaf_zhuque)) }
                    val type = Typography()
                    MaterialTheme(colorScheme = grayTheme(false), typography = type.copy(
                        bodyLarge = type.bodyLarge.copy(fontFamily = font),
                        bodyMedium = type.bodyMedium.copy(fontFamily = font),
                        headlineMedium = type.headlineMedium.copy(fontFamily = font)
                    )) {
                        if (settings) {
                            SettingsScaffold(rememberLazyListState(), TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
                                {}, {}, {}, {}, {}, {})
                        } else {
                            val style = TextStyle(fontFamily = font, color = Color(0xFF282828), fontSize = 20.sp,
                                lineHeight = 33.sp, textAlign = TextAlign.Justify, textIndent = TextIndent(40.sp))
                            PagedLayout(session, Modifier.fillMaxSize(), style, style, 12.dp, true, true, 1f,
                                Alignment.Center, 0.dp, null, null, null, {}, paper = Color(0xFFF7F7F7),
                                margins = PaddingValues(24.dp, 40.dp, 24.dp, 68.dp),
                                footer = { pos ->
                                    Box(Modifier.padding(bottom = 10.dp)) {
                                        ReaderProgressBar(chapter.title, pos.label, 12.dp, HorizontalAlignment.END,
                                            12.sp, style.color, 24.dp)
                                    }
                                })
                        }
                    }
                }
                dialog.show()
            }
            Thread.sleep(900)
            val original = capture("flat")
            ui { session.drag(true, .84f, .39f) }
            Thread.sleep(340)
            val folded = capture("fold")
            for (y in listOf(0, height - 1)) {
                val changed = (0 until width).count { x ->
                    kotlin.math.abs((original.getPixel(x, y) and 255) - (folded.getPixel(x, y) and 255)) > 5
                }
                assertTrue("Fold clipped at row $y", changed > width / 12)
            }
            ui { session.release(false) }
            Thread.sleep(530)
            val restored = capture("restored")
            assertTrue("Page moved after cancelled turn", original.sameAs(restored))
            ui { assertEquals(1, session.position?.number) }
            if (preview) {
                ui { settings = true }
                Thread.sleep(800)
                capture("settings").recycle()
            }
            listOf(original, folded, restored).forEach { it.recycle() }
        } finally {
            ui {
                dialog.dismiss()
                lifecycle.lifecycle.currentState = Lifecycle.State.DESTROYED
            }
            display.release()
            images.close()
        }
    }
}
