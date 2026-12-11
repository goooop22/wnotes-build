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
        Factory(applicationContext, intent.getIntExtra("hdp", 0))

    class Factory(private val ctx: Context, private val panelH: Int) : RemoteViewsFactory {
        private var items: List<Pair<String, Long>> = emptyList()

        override fun onCreate() {}

        override fun onDataSetChanged() {
            items = try {
                val note = Prefs(ctx).pinnedNote.trim()
                val now = System.currentTimeMillis()
                val tomorrow = addDays(now, 1)
                // Today and tomorrow, in time order, matching the panel's own list.
                val tasks = Db(ctx).tasks()
                    .filter { sameDay(it.dueAt, now) || sameDay(it.dueAt, tomorrow) }
                    .sortedWith(compareBy({ it.done }, { it.dueAt }))
                val out = ArrayList<Pair<String, Long>>()
                if (note.isNotEmpty()) out.add(note to -1L)
                for (t in tasks) out.add(t.title to t.id)
                out
            } catch (e: Exception) {
                emptyList()
            }
        }

        override fun onDestroy() { items = emptyList() }
        override fun getCount(): Int = items.size

        override fun getViewAt(position: Int): RemoteViews? {
            val item = items.getOrNull(position) ?: return null
            val rv = RemoteViews(ctx.packageName, R.layout.widget_row)
            // The leading RLM keeps the letters in their right order whatever language the
            // launcher renders the widget in.
            rv.setTextViewText(R.id.wrow, "\u200F" + item.first)
            val fill = Intent()
            if (item.second < 0L) fill.putExtra("note", true) else fill.putExtra("task", item.second)
            // The text travels with the intent, so the box opens with the word he tapped in it
            // even if the id does not resolve.
            fill.putExtra("title", item.first)
            rv.setOnClickFillInIntent(R.id.wrow, fill)
            rv.setOnClickFillInIntent(R.id.wrow_dot, fill)
            // The rows share the panel height exactly: same number of whole rows, none cut
            // off at the bottom, and no gap left above «إضافة».
            if (panelH > 0 && android.os.Build.VERSION.SDK_INT >= 31) {
                val available = panelH - 12 - 10 - 30
                val rows = (available.toFloat() / 40f).toInt().coerceAtLeast(1)
                val rowH = available.toFloat() / rows
                rv.setViewLayoutHeight(R.id.wrowroot, rowH, android.util.TypedValue.COMPLEX_UNIT_DIP)
            }
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = items.getOrNull(position)?.second ?: position.toLong()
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
