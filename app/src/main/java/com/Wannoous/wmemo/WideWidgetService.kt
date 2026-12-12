package com.Wannoous.wmemo

import androidx.compose.ui.graphics.toArgb

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.util.Calendar

// The lines of the wide widget, as a real scrolling list: the note he wrote first, then
// tomorrow's tasks, all inside the panel he dragged to the size he wants, with «إضافة»
// fixed at the bottom outside this list.
class WideWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(
            applicationContext,
            intent.getIntExtra("hdp", 0),
            intent.getIntExtra("start", 0),
            intent.getIntExtra("rowH", 38)
        )

    class Factory(
        private val ctx: Context,
        private val panelH: Int,
        private val start: Int,
        private val rowH: Int
    ) : RemoteViewsFactory {
        private var items: List<WItem> = emptyList()

        override fun onCreate() {}

        override fun onDataSetChanged() {
            items = try {
                val note = Prefs(ctx).pinnedNote.trim()
                val now = System.currentTimeMillis()
                val tomorrow = addDays(now, 1)
                // Today and tomorrow, in time order, matching the panel's own list.
                val tasks = Db(ctx).tasks()
                    .filter { sameDay(it.dueAt, now) || sameDay(it.dueAt, tomorrow) }
                    .sortedWith(compareBy({ it.done }, { it.id }))
                val out = ArrayList<WItem>()
                if (note.isNotEmpty()) out.add(WItem(note, -1L, 0L))
                for (t in tasks) out.add(WItem(t.title, t.id, t.dueAt))
                // The plain rows above the list already show the first lines.
                // The task he just deleted keeps its row, turned into the undo, until the
                // seconds run out.
                android.util.Log.i(
                    "WMEMO_UNDO",
                    "adapter sees undoId=" + Undo.id(ctx) + " left=" + Undo.secondsLeft(ctx)
                )
                if (Undo.id(ctx) != 0L) {
                    val undoItem = WItem(Undo.title(ctx), -3L, Undo.due(ctx))
                    val at = out.indexOfFirst { it.due > undoItem.due }
                    out.add(if (at < 0) out.size else at, undoItem)
                }
                // The list ends with as many accent «إضافة» rows as it takes to fill the two
                // visible slots and leave one below: two when there is nothing or one task,
                // one once two tasks are showing.
                // Two «إضافة» rows only when there is nothing else to show; otherwise one,
                // under the task or tasks.
                val addCount = if (out.isEmpty()) 2 else 1
                for (i in 1..addCount) out.add(WItem(s("إضافة", "Add"), -2L, 0L))
                if (start > 0) ArrayList(out.drop(start)) else out
            } catch (e: Exception) {
                android.util.Log.i("WMEMO_WIDGET", "adapter failed: " + e)
                emptyList()
            }
            // The tour reads these lines back: how many rows the panel was handed, and which
            // ones. A row id of -3 is the undo row, -1 the note, -2 an «إضافة» row.
            android.util.Log.i("WMEMO_WIDGET", "adapter items=" + items.size)
            android.util.Log.i(
                "WMEMO_WIDGET",
                "adapter rows=" + items.joinToString("|") { it.id.toString() + ":" + it.title }
            )
            // A host that asks for rows can draw them, so the two plain rows behind the list are
            // no longer needed: the next update takes them away and nothing shows through while
            // the list scrolls.
            if (!WidgetProvider.fallbackGone(ctx)) {
                WidgetProvider.setFallbackGone(ctx)
                // Outside this callback, never inside it: updating the widget from here makes
                // the launcher re-bind the adapter while it is still filling it.
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    try {
                        WidgetProvider.refreshAll(ctx)
                    } catch (e: Exception) {
                    }
                }, 500L)
                android.util.Log.i("WMEMO_WIDGET", "fallback hidden: the collection drew")
            }
        }

        private fun accentOf(ctx: Context): Int {
            val p = Prefs(ctx)
            val dark = when (p.themeMode) {
                1 -> false
                2, 3 -> true
                else -> (ctx.resources.configuration.uiMode and
                    android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
            val black = p.themeMode == 3
            return palFor(p.themeMode, dark).withAccent(p.accent, black).blue.toArgb()
        }

        override fun onDestroy() { items = emptyList() }
        override fun getCount(): Int = items.size

        override fun getViewAt(position: Int): RemoteViews? {
            val item = items.getOrNull(position) ?: return null
            val rv = RemoteViews(ctx.packageName, R.layout.widget_row)
            if (item.id == -3L) {
                // The undo row: the deleted title dimmed, «تراجع» in the accent, and the thin
                // line under it showing what is left of the seconds.
                val rv2 = RemoteViews(ctx.packageName, R.layout.widget_row_undo)
                rv2.setViewLayoutHeight(
                    R.id.wurchip, (rowH - 4).toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP
                )
                rv2.setInt(R.id.wurchip, "setBackgroundResource", WidgetProvider.chipRes(Prefs(ctx).themeMode))
                rv2.setTextViewText(R.id.wur_title, "\u200F" + item.title)
                val left = Undo.secondsLeft(ctx).coerceAtLeast(0)
                val fraction = left.toFloat() / UndoSeconds.toFloat()
                rv2.setViewLayoutWidth(
                    R.id.wur_line,
                    (60f * fraction.coerceIn(0f, 1f)).coerceAtLeast(2f),
                    android.util.TypedValue.COMPLEX_UNIT_DIP
                )
                rv2.setInt(R.id.wur_line, "setBackgroundColor", accentOf(ctx))
                rv2.setTextColor(R.id.wur_undo, accentOf(ctx))
                val fill = Intent()
                fill.putExtra("undo", true)
                rv2.setOnClickFillInIntent(R.id.wurchip, fill)
                rv2.setOnClickFillInIntent(R.id.wur_title, fill)
                rv2.setOnClickFillInIntent(R.id.wur_undo, fill)
                return rv2
            }
            if (item.id == -2L) {
                // The add row: accent «إضافة» centred, no dot, no time, and it opens the add
                // screen through the same template as every other row.
                rv.setViewVisibility(R.id.wrow_dot, android.view.View.GONE)
                rv.setViewLayoutHeight(
                    R.id.wrowchip, (rowH - 4).toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP
                )
                rv.setInt(R.id.wrowchip, "setBackgroundResource", WidgetProvider.chipRes(Prefs(ctx).themeMode))
                rv.setTextViewText(R.id.wrow, s("إضافة", "Add"))
                rv.setInt(R.id.wrow, "setGravity", android.view.Gravity.CENTER)
                rv.setTextColor(R.id.wrow, accentOf(ctx))
                rv.setTextViewText(R.id.wrow_time, "")
                rv.setViewVisibility(R.id.wrow_time, android.view.View.GONE)
                val fill = Intent()
                fill.putExtra("add", true)
                rv.setOnClickFillInIntent(R.id.wrow, fill)
                rv.setOnClickFillInIntent(R.id.wrowchip, fill)
                return rv
            }
            // The leading RLM keeps the letters in their right order whatever language the
            // launcher renders the widget in.
            // The host recycles row views, so every property the add row changes is set back
            // here: the task row is never drawn with the add row's template.
            rv.setViewVisibility(R.id.wrow_dot, android.view.View.VISIBLE)
            rv.setViewVisibility(R.id.wrow_time, android.view.View.VISIBLE)
            rv.setInt(R.id.wrow, "setGravity", android.view.Gravity.RIGHT or
                android.view.Gravity.CENTER_VERTICAL)
            rv.setTextColor(R.id.wrow, if (Prefs(ctx).themeMode == 1) 0xFF0F1420.toInt()
                else 0xFFE6EDF3.toInt())
            rv.setTextViewText(R.id.wrow, "\u200F" + item.title)
            // The time sits on the far side of the box, small and grey.
            val quiet = if (Prefs(ctx).themeMode == 1) 0xFF6B7280.toInt() else 0xFF8B949E.toInt()
            rv.setTextColor(R.id.wrow_time, quiet)
            // A task always has a time; the pinned note never does, and he wants that space
            // left empty rather than labelled.
            rv.setTextViewText(R.id.wrow_time, if (item.due > 0L) fmtClock(item.due) else "")
            val fill = Intent()
            // The template's PendingIntent is mutable and shared, so the flags another row set
            // are cleared here: a task tap must never be read as the add row's tap.
            fill.putExtra("add", false)
            fill.putExtra("undo", false)
            if (item.id < 0L) fill.putExtra("note", true) else fill.putExtra("task", item.id)
            // The text travels with the intent, so the box opens with the word he tapped in it
            // even if the id does not resolve.
            fill.putExtra("title", item.title)
            // Every view the add row puts its own fill-in intent on is set again here: the host
            // recycles rows, and a leftover add intent made a task row open the add sheet.
            rv.setOnClickFillInIntent(R.id.wrow, fill)
            rv.setOnClickFillInIntent(R.id.wrow_dot, fill)
            rv.setOnClickFillInIntent(R.id.wrow_time, fill)
            rv.setOnClickFillInIntent(R.id.wrowchip, fill)
            // Each task is its own chip of a fixed height, so a chip never stretches. The
            // height comes from the panel, so the list row and the boxes above it match.
            rv.setViewLayoutHeight(
                R.id.wrowchip, (rowH - 4).toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP
            )
            rv.setInt(R.id.wrowchip, "setBackgroundResource", WidgetProvider.chipRes(Prefs(ctx).themeMode))
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = items.getOrNull(position)?.id ?: position.toLong()
        override fun hasStableIds(): Boolean = true
    }

    companion object {
        fun addDays(ms: Long, days: Int): Long {
            val c = Calendar.getInstance()
            c.timeInMillis = ms
            c.add(Calendar.DAY_OF_YEAR, days)
            return c.timeInMillis
        }

        fun sameDay(a: Long, b: Long): Boolean {
            val ca = Calendar.getInstance().apply { timeInMillis = a }
            val cb = Calendar.getInstance().apply { timeInMillis = b }
            return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
                ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
        }
    }
}
