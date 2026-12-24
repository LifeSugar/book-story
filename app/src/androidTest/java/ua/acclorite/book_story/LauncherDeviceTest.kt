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

class LauncherDeviceTest {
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

    @Test fun adaptiveIconKeepsMonochromeVeinsSymmetric() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val icon = context.packageManager.getApplicationIcon(context.packageName)
        assertTrue(icon is AdaptiveIconDrawable)
        for (size in listOf(48, 192, 512)) {
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            icon.setBounds(0, 0, size, size)
            icon.draw(Canvas(bitmap))
            val middle = size / 2
            val midrib = bitmap.getPixel(middle, middle)
            assertEquals(255, Color.alpha(midrib))
            assertTrue(Color.red(midrib) < 110)
            var leftInk = 0
            var rightInk = 0
            for (y in 0 until size) for (x in 0 until size) {
                val pixel = bitmap.getPixel(x, y)
                if (Color.alpha(pixel) != 255) continue
                assertEquals(Color.red(pixel), Color.green(pixel))
                assertEquals(Color.green(pixel), Color.blue(pixel))
                if (Color.red(pixel) < 130) {
                    if (x < middle) leftInk++ else rightInk++
                }
            }
            assertTrue(leftInk > size * size * .035)
            assertEquals(leftInk.toDouble(), rightInk.toDouble(), leftInk * .06)
            if (InstrumentationRegistry.getArguments().getString("saveLauncherPreview") == "true") {
                File(context.cacheDir, "launcher-$size.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            bitmap.recycle()
        }
    }
}
