package com.Wannoous.wmemo

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews

class WidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            try {
                manager.updateAppWidget(id, build(context, manager, id))
            } catch (e: Exception) {
            }
        }
    }

    // He can drag the widget to any size; the layout follows the size it is given.
    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: android.os.Bundle
    ) {
        try {
            manager.updateAppWidget(id, build(context, manager, id))
        } catch (e: Exception) {
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_DONE) {
            val tid = intent.getLongExtra("task", 0L)
            val db = Db(context)
            val t = db.task(tid)
            if (t != null) completeTask(context, db, t)
            refreshAll(context)
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_DONE = "com.Wannoous.wmemo.WIDGET_DONE"
        const val ACTION_ADD = "com.Wannoous.wmemo.ADD_TASK"
        const val ACTION_OPEN = "com.Wannoous.wmemo.OPEN_TASK"

        fun refreshAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val cn = ComponentName(ctx, WidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(cn)
                for (id in ids) mgr.updateAppWidget(id, build(ctx, mgr, id))
            } catch (e: Exception) {
            }
        }

        private fun dp(ctx: Context, v: Int): Int =
            (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

        private fun build(ctx: Context, mgr: AppWidgetManager, id: Int): RemoteViews {
            val opts = try { mgr.getAppWidgetOptions(id) } catch (e: Exception) { null }
            val wDp = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) ?: 250
            val hDp = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110) ?: 110
            // Small: date and the count, nothing else. Medium: the next two. Large: four and the add link.
            val rows = when {
                hDp < 80 || wDp < 150 -> 0
                hDp < 150 -> 2
                else -> 4
            }
            val dark = isDarkNow(ctx)
            val now = System.currentTimeMillis()
            val rv = RemoteViews(ctx.packageName, R.layout.widget_today)
            val inkMain = if (dark) 0xFFEDF1F8.toInt() else 0xFF0F1420.toInt()
            val inkRow = if (dark) 0xFFC6CEDB.toInt() else 0xFF2B3446.toInt()
            val inkDone = if (dark) 0xFF818B9D.toInt() else 0xFF98A1B2.toInt()
            val inkTime = if (dark) 0xFF818B9D.toInt() else 0xFF8A93A6.toInt()
            val accent = if (dark) 0xFF5A82FF.toInt() else 0xFF2F5BE0.toInt()
            // The ripple is the background, so a press shows on the whole card.
            rv.setInt(
                R.id.wroot,
                "setBackgroundResource",
                if (dark) R.drawable.widget_bg_dark_tap else R.drawable.widget_bg_tap
            )
            rv.setTextColor(R.id.wtitle, inkMain)
            rv.setInt(R.id.wcount, "setBackgroundColor", if (dark) 0xFF1B2440.toInt() else 0xFFE8EDFD.toInt())
            rv.setTextColor(R.id.wcount, accent)
            rv.setTextColor(R.id.wadd, accent)
            rv.setTextColor(R.id.wdate, inkMain)
            // Text grows with the box so it reads at arm's length, and stops short of
            // clipping at the smallest shape.
            val big = (hDp / 9 + 8).coerceIn(12, 22).toFloat()
            rv.setTextViewTextSize(R.id.wdate, android.util.TypedValue.COMPLEX_UNIT_SP, big)
            rv.setTextViewTextSize(R.id.wtitle, android.util.TypedValue.COMPLEX_UNIT_SP, big - 1f)
            rv.setTextViewTextSize(R.id.wcount, android.util.TypedValue.COMPLEX_UNIT_SP, big - 2f)
            if (rows == 0) {
                // A wide one-row widget: the date and the count sit centred in the box,
                // not pushed into a corner.
                rv.setInt(R.id.whead, "setGravity", android.view.Gravity.CENTER)
                rv.setInt(R.id.wroot, "setGravity", android.view.Gravity.CENTER)
            } else {
                rv.setInt(R.id.whead, "setGravity", android.view.Gravity.CENTER_VERTICAL or android.view.Gravity.START)
                rv.setInt(R.id.wroot, "setGravity", android.view.Gravity.TOP)
            }
            if (rows == 0) {
                rv.setViewVisibility(R.id.wtitle, View.GONE)
                rv.setViewVisibility(R.id.wdate, View.VISIBLE)
                rv.setViewVisibility(R.id.wadd, View.GONE)
                rv.setTextViewText(R.id.wdate, fmtDayMonth(now))
                rv.setViewPadding(R.id.wroot, dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8))
            } else {
                rv.setViewVisibility(R.id.wtitle, View.VISIBLE)
                rv.setViewVisibility(R.id.wdate, View.GONE)
                rv.setViewVisibility(R.id.wadd, if (rows >= 4) View.VISIBLE else View.GONE)
                rv.setViewPadding(R.id.wroot, dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 14))
            }
            val db = Db(ctx)
            val today = db.tasks().filter { sameDay(it.dueAt, now) || (!it.done && it.dueAt < now) }
                .sortedBy { if (it.done) 1 else 0 }
                .take(rows)
            val openIntent = Intent(ctx, MainActivity::class.java)
            openIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            val openPi = PendingIntent.getActivity(
                ctx, 900, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val addIntent = Intent(ctx, MainActivity::class.java)
            addIntent.action = ACTION_ADD
            addIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            val addPi = PendingIntent.getActivity(
                ctx, 901, addIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // The whole widget opens the app, at every size.
            rv.setOnClickPendingIntent(R.id.wroot, openPi)
            rv.setOnClickPendingIntent(R.id.wtitle, openPi)
            rv.setOnClickPendingIntent(R.id.wadd, addPi)
            rv.setTextViewText(R.id.wcount, "" + today.count { !it.done })
            val rowIds = intArrayOf(R.id.wrow1, R.id.wrow2, R.id.wrow3, R.id.wrow4)
            val circIds = intArrayOf(R.id.wc1, R.id.wc2, R.id.wc3, R.id.wc4)
            val txtIds = intArrayOf(R.id.wt1, R.id.wt2, R.id.wt3, R.id.wt4)
            val timeIds = intArrayOf(R.id.wtime1, R.id.wtime2, R.id.wtime3, R.id.wtime4)
            for (i in 0 until 4) {
                if (i < today.size && i < rows) {
                    val t = today[i]
                    rv.setViewVisibility(rowIds[i], View.VISIBLE)
                    rv.setTextViewText(txtIds[i], t.title)
                    rv.setTextViewText(timeIds[i], fmtClock(t.dueAt))
                    rv.setTextColor(timeIds[i], inkTime)
                    if (t.done) {
                        rv.setImageViewResource(circIds[i], R.drawable.wc_on)
                        rv.setInt(txtIds[i], "setPaintFlags", Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG)
                        rv.setTextColor(txtIds[i], inkDone)
                    } else {
                        rv.setImageViewResource(
                            circIds[i],
                            if (dark) R.drawable.wc_ring_dark else R.drawable.wc_ring
                        )
                        rv.setInt(txtIds[i], "setPaintFlags", Paint.ANTI_ALIAS_FLAG)
                        rv.setTextColor(txtIds[i], inkRow)
                    }
                    // The row opens the task itself; the circle is the only thing that
                    // marks it done, so the two never collide.
                    val openOne = Intent(ctx, MainActivity::class.java)
                    openOne.action = ACTION_OPEN
                    openOne.putExtra("task", t.id)
                    openOne.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    val openOnePi = PendingIntent.getActivity(
                        ctx, (3000 + t.id).toInt(), openOne,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    rv.setOnClickPendingIntent(rowIds[i], openOnePi)
                    val bi = Intent(ctx, WidgetProvider::class.java)
                    bi.action = ACTION_DONE
                    bi.putExtra("task", t.id)
                    val pi = PendingIntent.getBroadcast(
                        ctx, (2000 + t.id).toInt(), bi,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    rv.setOnClickPendingIntent(circIds[i], pi)
                } else {
                    rv.setViewVisibility(rowIds[i], View.GONE)
                }
            }
            return rv
        }
    }
}
