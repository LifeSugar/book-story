// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import ua.acclorite.book_story.presentation.main.LauncherShortcut
import ua.acclorite.book_story.presentation.main.MainActivity
import java.io.File
import android.content.ComponentName
import android.content.pm.ActivityInfo
import androidx.lifecycle.SavedStateHandle
import ua.acclorite.book_story.presentation.library.LibraryScreen
import ua.acclorite.book_story.presentation.navigator.Navigator
import ua.acclorite.book_story.presentation.reader.ReaderScreen

class LauncherDeviceTest {
    @Test fun launcherReusesTopAndRestoresTheSavedScreenImmediately() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode)
        assertTrue(info.flags and ActivityInfo.FLAG_ALWAYS_RETAIN_TASK_STATE != 0)

        val reader = ReaderScreen(42)
        val saved = SavedStateHandle(mapOf("items" to arrayListOf(LibraryScreen, reader)))
        val navigator = Navigator(saved, LibraryScreen)
        assertEquals(reader, navigator.lastItem.value)
        assertEquals(listOf(LibraryScreen, reader), navigator.items.value)
    }

    @Test fun launcherPublishesFourExplicitLocalActions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("leaf reader", context.getString(R.string.app_name))
        val actions = context.getSystemService(ShortcutManager::class.java)!!.manifestShortcuts
        assertEquals(4, actions.size)
        assertEquals(LauncherShortcut.entries.toSet(), actions.map { action ->
            assertTrue(action.isEnabled)
            assertFalse(action.shortLabel.isNullOrBlank())
            val intent = requireNotNull(action.intent)
            val target = requireNotNull(intent.component)
            assertEquals(context.packageName, target.packageName)
            assertEquals(MainActivity::class.java.name, target.className)
            assertEquals(target, intent.resolveActivity(context.packageManager))
            LauncherShortcut.from(intent.action)
        }.toSet())
        assertNull(LauncherShortcut.from("android.intent.action.MAIN"))
        assertNull(LauncherShortcut.from("foreign.RESUME"))
    }

    @Test fun adaptiveIconKeepsWhiteGinkgoSymmetric() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val icon = context.packageManager.getApplicationIcon(context.packageName)
        assertTrue(icon is AdaptiveIconDrawable)
        for (size in listOf(48, 192, 512)) {
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            icon.setBounds(0, 0, size, size)
            icon.draw(Canvas(bitmap))
            val middle = size / 2
            // White silhouette and stem, with an open notch and generous outside margins.
            val stem = bitmap.getPixel(middle, size * 72 / 100)
            val center = bitmap.getPixel(middle, middle)
            assertEquals(255, Color.alpha(stem))
            assertTrue(Color.red(stem) > 240)
            assertEquals(Color.WHITE, center)
            assertTrue(Color.red(bitmap.getPixel(size / 8, middle)) < 247)
            assertTrue(Color.red(bitmap.getPixel(middle, size * 3 / 10)) < 251)
            var leftInk = 0
            var rightInk = 0
            for (y in 0 until size) for (x in 0 until size) {
                val pixel = bitmap.getPixel(x, y)
                if (Color.alpha(pixel) != 255) continue
                assertEquals(Color.red(pixel), Color.green(pixel))
                assertEquals(Color.green(pixel), Color.blue(pixel))
                if (Color.red(pixel) > 250) {
                    if (x < middle) leftInk++ else rightInk++
                }
            }
            assertTrue(leftInk in (size * size * .045).toInt()..(size * size * .12).toInt())
            assertEquals(leftInk.toDouble(), rightInk.toDouble(), leftInk * .1)
            if (InstrumentationRegistry.getArguments().getString("saveLauncherPreview") == "true") {
                File(context.cacheDir, "launcher-$size.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            bitmap.recycle()
        }
    }
}
