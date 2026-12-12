package com.Wannoous.wmemo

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
                // The list always ends with the accent «إضافة» row, so there is always a way
                // to add from the widget.
                out.add(WItem(w(ctx, "إضافة", "Add"), -2L, 0L))
                if (start > 0) ArrayList(out.drop(start)) else out
            } catch (e: Exception) {
                android.util.Log.i("WMEMO_WIDGET", "adapter failed: " + e)
                emptyList()
            }
            // The tour reads this line back: it says how many rows the panel was handed.
            android.util.Log.i("WMEMO_WIDGET", "adapter items=" + items.size)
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
            if (item.id == -2L) {
                // The add row: accent «إضافة» centred, no dot, no time, and it opens the add
                // screen through the same template as every other row.
                rv.setViewVisibility(R.id.wrow_dot, android.view.View.GONE)
                rv.setViewLayoutHeight(
                    R.id.wrowchip, (rowH - 4).toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP
                )
                rv.setInt(R.id.wrowchip, "setBackgroundResource", WidgetProvider.chipRes(Prefs(ctx).themeMode))
                rv.setTextViewText(R.id.wrow, w(ctx, "إضافة", "Add"))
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
            rv.setTextViewText(R.id.wrow, "\u200F" + item.title)
            // The time sits on the far side of the box, small and grey.
            val quiet = if (Prefs(ctx).themeMode == 1) 0xFF6B7280.toInt() else 0xFF8B949E.toInt()
            rv.setTextColor(R.id.wrow_time, quiet)
            rv.setTextViewText(R.id.wrow_time, if (item.due > 0L) fmtClock(item.due) else "")
            val fill = Intent()
            if (item.id < 0L) fill.putExtra("note", true) else fill.putExtra("task", item.id)
            // The text travels with the intent, so the box opens with the word he tapped in it
            // even if the id does not resolve.
            fill.putExtra("title", item.title)
            rv.setOnClickFillInIntent(R.id.wrow, fill)
            rv.setOnClickFillInIntent(R.id.wrow_dot, fill)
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
