// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.*
import ua.acclorite.book_story.R

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface DeckEntry { fun deck(): WidgetDeck }

internal fun Context.widgetDeck() =
    EntryPointAccessors.fromApplication(applicationContext, DeckEntry::class.java).deck()

internal fun CardType.provider(context: Context) = ComponentName(context,
    if (this == CardType.WORD) WordWidget::class.java else QuoteWidget::class.java)

internal const val PINNED = "ua.acclorite.book_story.leaf.widget.PINNED"
internal const val NEXT = "ua.acclorite.book_story.leaf.widget.NEXT"
internal const val CHANGED = "ua.acclorite.book_story.leaf.widget.CHANGED"
internal const val KIND = "kind"
internal const val WIDGET_ID = AppWidgetManager.EXTRA_APPWIDGET_ID

internal object WidgetViews {
    private const val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun build(context: Context, id: Int, card: ReadingCard, size: SizeF): RemoteViews {
        val base = "leaf://widgets/" + card.type.name + "/" + id
        val next = Intent(NEXT).setComponent(card.type.provider(context))
            .setData(Uri.parse("$base/next")).putExtra(WIDGET_ID, id)
        val detail = Intent(context, WidgetActivity::class.java).setData(Uri.parse("$base/open"))
            .putExtra(WIDGET_ID, id).putExtra(KIND, card.type.name)
        return RemoteViews(context.packageName, R.layout.leaf_widget).apply {
            setImageViewBitmap(R.id.leaf_widget_body, CardArt.render(context, card, size.width, size.height))
            setContentDescription(R.id.leaf_widget_body,
                listOf(card.text, card.pronunciation, card.meaning, card.source, card.author).filter { it.isNotBlank() }.joinToString("，"))
            setOnClickPendingIntent(R.id.leaf_widget_body, PendingIntent.getActivity(context, id, detail, flags))
            setOnClickPendingIntent(R.id.leaf_widget_refresh, PendingIntent.getBroadcast(context, id, next, flags))
        }
    }

    @Suppress("DEPRECATION")
    fun render(context: Context, id: Int, card: ReadingCard, options: Bundle): RemoteViews {
        if (Build.VERSION.SDK_INT >= 31) {
            val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                .orEmpty().filter { it.width > 0 && it.height > 0 }.distinct().take(3)
            if (sizes.isNotEmpty()) {
                return RemoteViews(sizes.associateWith { build(context, id, card, it) })
            }
        }
        val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val width = if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
        val height = if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
        return build(context, id, card, SizeF(options.getInt(width, 300).toFloat(), options.getInt(height, 145).toFloat()))
    }

    fun update(ctx: Context, id: Int, card: ReadingCard) {
        val manager = AppWidgetManager.getInstance(ctx)
        if (manager.getAppWidgetInfo(id)?.provider != card.type.provider(ctx)) return
        manager.updateAppWidget(id, render(ctx, id, card, manager.getAppWidgetOptions(id)))
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var libraryUpdate: Job? = null

    // One refresh for a whole import or batch removal. Never block a database operation on the launcher.
    @Synchronized fun libraryChanged(ctx: Context) {
        libraryUpdate?.cancel()
        libraryUpdate = scope.launch {
            delay(450)
            CardType.entries.forEach { invalidate(ctx, it) }
        }
    }

    fun invalidate(ctx: Context, type: CardType) {
        val app = ctx.applicationContext
        val target = type.provider(app)
        runCatching {
            if (AppWidgetManager.getInstance(app).getAppWidgetIds(target).isNotEmpty()) {
                app.sendBroadcast(Intent(CHANGED).setComponent(target))
            }
        }
    }
}

internal abstract class LeafWidget(private val kind: CardType) : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NEXT || intent.action == CHANGED || intent.action == PINNED) {
            val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(kind.provider(context))
            val id = intent.getIntExtra(WIDGET_ID, -1)
            val selection = if (intent.action == PINNED) intent.getIntExtra("source", -1) else null
            refresh(context, if (intent.action == CHANGED) ids else ids.filter { it == id }.toIntArray(), false, selection)
        } else super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        refresh(context, ids, false)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context, intArrayOf(id), true)

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach(context.widgetDeck()::clear)
    }

    private fun refresh(context: Context, ids: IntArray, resize: Boolean, selection: Int? = null) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val deck = app.widgetDeck()
                withTimeoutOrNull(8000L) {
                    for (id in ids) {
                        val cached = deck.current(id)?.takeIf { it.type == kind }
                        val card = if (resize && cached != null) cached else deck.draw(kind, id, selection ?: deck.filter(id))
                        ensureActive()
                        WidgetViews.update(app, id, card)
                    }
                }
            } catch (e: Exception) {
                if (e !is CancellationException) android.util.Log.w("LeafWidgets", e.javaClass.simpleName)
            } finally {
                pending.finish()
            }
        }
    }
}

internal class WordWidget : LeafWidget(CardType.WORD)
internal class QuoteWidget : LeafWidget(CardType.QUOTE)
