package com.Wannoous.wmemo

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.util.Calendar

// The task lines of the wide widget, as a real scrolling list: he keeps the size he dragged
// the widget to, and when he writes more tasks they keep coming under the ones already there,
// with «إضافة» still at the end of the panel.
class WideWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    class Factory(private val ctx: Context) : RemoteViewsFactory {
        private var items: List<Task> = emptyList()

        override fun onCreate() {}

        override fun onDataSetChanged() {
            items = try {
                val tomorrow = addDays(System.currentTimeMillis(), 1)
                Db(ctx).tasks()
                    .filter { sameDay(it.dueAt, tomorrow) }
                    .sortedWith(compareBy({ it.done }, { it.dueAt }))
                    .take(30)
            } catch (e: Exception) {
                emptyList()
            }
        }

        override fun onDestroy() { items = emptyList() }
        override fun getCount(): Int = items.size

        override fun getViewAt(position: Int): RemoteViews? {
            val t = items.getOrNull(position) ?: return null
            val rv = RemoteViews(ctx.packageName, R.layout.widget_row)
            rv.setTextViewText(R.id.wrow, "\u200F" + t.title)
            val fill = Intent()
            fill.putExtra("task", t.id)
            fill.putExtra("title", t.title)
            rv.setOnClickFillInIntent(R.id.wrow, fill)
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = items.getOrNull(position)?.id ?: 0L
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
