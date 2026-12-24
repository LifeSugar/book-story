// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.*
import android.text.style.MetricAffectingSpan
import ua.acclorite.book_story.R
import kotlin.math.roundToInt

/** Launcher processes cannot reliably resolve custom Typeface spans in a RemoteViews TextView. */
internal object CardArt {
    private class Face(private val value: Typeface) : MetricAffectingSpan() {
        override fun updateDrawState(paint: TextPaint) { paint.typeface = value }
        override fun updateMeasureState(paint: TextPaint) { paint.typeface = value }
    }

    private fun mixed(text: String, chinese: Typeface): CharSequence {
        if (text.none(Excerpt::isCjk)) return text
        val styled = SpannableString(text)
        var start = -1
        for (i in 0..text.length) {
            val han = i < text.length && Excerpt.isCjk(text[i])
            if (han && start < 0) start = i
            if (!han && start >= 0) {
                styled.setSpan(Face(chinese), start, i, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                start = -1
            }
        }
        return styled
    }

    fun render(ctx: Context, card: ReadingCard, width: Float, height: Float): Bitmap {
        val w = width.coerceIn(140f, 620f)
        val h = height.coerceIn(88f, 350f)
        val scale = minOf(ctx.resources.displayMetrics.density, 1080f / w, 770f / h)
        val image = Bitmap.createBitmap((w * scale).roundToInt(), (h * scale).roundToInt(),
            Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        canvas.scale(scale, scale)
        val dark = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        val ink = if (dark) Color.rgb(240,240,240) else Color.rgb(34,34,34)
        val gray = if (dark) Color.rgb(180,180,180) else Color.rgb(96,96,96)
        val tinos = ctx.resources.getFont(R.font.leaf_tinos)
        val zhuque = ctx.resources.getFont(R.font.leaf_zhuque)
        val pad = (w * .055f).coerceIn(13f, 23f)
        val widthPx = ((w - pad * 2) * scale).toInt()
        val short = h < 121
        val fontScale = ctx.resources.configuration.fontScale.coerceIn(.9f, 1.28f)
        val labelY = if (short) 18f else 24f
        val firstY = if (short) 24f else 31f
        val twoLines = card.type == CardType.QUOTE && card.author.isNotBlank()
        val footer = h - if (short) 9f else 13f
        val creditTop = footer - if (twoLines) (if (short) 12f else 15f) else 0f
        val lastY = creditTop - if (short) 11f else 16f
        val area = (lastY - firstY).coerceAtLeast(24f)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        fun face(font: Typeface, size: Float, color: Int) {
            paint.typeface = font
            paint.textSize = size
            paint.color = color
            paint.letterSpacing = 0f
        }
        fun single(text: String, x: Float, baseline: Float, maxWidth: Float = w - pad - x) {
            val fitted = TextUtils.ellipsize(text, paint, maxWidth.coerceAtLeast(1f), TextUtils.TruncateAt.END)
            canvas.drawText(fitted.toString(), x, baseline, paint)
        }
        fun paragraph(value: String, y: Float, available: Float, preferred: Float, serif: Boolean) {
            val content = if (serif) mixed(value, zhuque) else value
            var size = preferred * fontScale
            while (true) {
                face(if (serif) tinos else Typeface.DEFAULT, size * scale, ink)
                val layout = StaticLayout.Builder.obtain(content, 0, content.length, paint, widthPx)
                    .setIncludePad(false).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
                    .setLineSpacing(0f, if (serif) 1.10f else 1.06f)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .setMaxLines(if (size > 11.5f) 14 else (available / (size * 1.25f)).toInt().coerceAtLeast(1))
                    .build()
                if (layout.height <= available * scale || size <= 11.5f) {
                    canvas.save()
                    canvas.clipRect(pad - 1f, y - 1f, w - pad + 1f, y + available + 1f)
                    canvas.translate(pad, y + ((available - layout.height / scale) / 2).coerceAtLeast(0f))
                    canvas.scale(1 / scale, 1 / scale)
                    layout.draw(canvas)
                    canvas.restore()
                    break
                }
                size -= .75f
            }
        }

        val quote = card.type == CardType.QUOTE
        face(tinos, if (quote) 32f else 16f, gray)
        canvas.drawText(if (quote) "“" else "Aa", pad, labelY + if (quote) 9f else 1f, paint)
        val lineStart = pad + if (quote) 23f else 27f
        paint.alpha = 52
        paint.strokeWidth = .65f
        if (lineStart < w - 45) canvas.drawLine(lineStart, labelY - 3.5f, w - 45, labelY - 3.5f, paint)
        paint.alpha = 255

        if (card.empty || quote) {
            paragraph(card.text, firstY, area, when {
                card.empty -> 18f
                h > 180 -> 24f
                short -> 16.5f
                else -> 20f
            }, true)
        } else {
            val headSize = (area * .45f).coerceIn(17f, 32f)
            val headTop = firstY + (area - 92f).coerceAtLeast(0f) * .3f
            face(tinos, headSize, ink)
            val baseline = headTop - paint.ascent()
            val wordWidth = paint.measureText(card.text)
            single(card.text, pad, baseline)
            val soundLeft = pad + wordWidth + 10f
            face(tinos, 14f, gray)
            if (soundLeft + paint.measureText(card.pronunciation) < w - pad) {
                single(card.pronunciation, soundLeft, baseline)
            }
            val y = baseline + headSize * .23f
            paragraph(card.meaning, y, (lastY - y).coerceAtLeast(12f), if (short) 13f else 15f, false)
        }
        if (twoLines) {
            val left = pad + 10
            paint.color = gray
            paint.alpha = 88
            paint.strokeWidth = 1f
            canvas.drawLine(pad + 1, creditTop - if (short) 8f else 9f, pad + 1, footer + 1, paint)
            paint.alpha = 255
            fun credit(text: String, y: Float, size: Float, color: Int) {
                val family = if (text.any { it in '㐀'..'鿿' }) zhuque else tinos
                face(family, size, color)
                val max = w - left - pad
                if (paint.measureText(text) > max) {
                    paint.textSize = (size * max / paint.measureText(text)).coerceAtLeast(9.5f)
                }
                single(text, left, y, max)
            }
            credit(card.source, creditTop, if (short) 10.5f else 12.5f, ink)
            credit(card.author, footer, if (short) 10f else 11.5f, gray)
        } else {
            face(Typeface.DEFAULT, if (short) 10f else 11.5f, gray)
            val source = if (card.empty || card.sample) card.source else "—  " + card.source
            single(source, pad, footer)
        }
        return image
    }
}
