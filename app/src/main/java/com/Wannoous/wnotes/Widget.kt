package com.Wannoous.wnotes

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
                manager.updateAppWidget(id, build(context))
            } catch (e: Exception) {
            }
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
        const val ACTION_DONE = "com.Wannoous.wnotes.WIDGET_DONE"
        const val ACTION_ADD = "com.Wannoous.wnotes.ADD_TASK"

        fun refreshAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val cn = ComponentName(ctx, WidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(cn)
                for (id in ids) mgr.updateAppWidget(id, build(ctx))
            } catch (e: Exception) {
            }
        }

        private fun build(ctx: Context): RemoteViews {
            val dark = isDarkNow(ctx)
            val rv = RemoteViews(ctx.packageName, R.layout.widget_today)
            val inkMain = if (dark) 0xFFEDF1F8.toInt() else 0xFF0F1420.toInt()
            val inkRow = if (dark) 0xFFC6CEDB.toInt() else 0xFF2B3446.toInt()
            val inkDone = if (dark) 0xFF818B9D.toInt() else 0xFF98A1B2.toInt()
            val inkTime = if (dark) 0xFF818B9D.toInt() else 0xFF8A93A6.toInt()
            val accent = if (dark) 0xFF5A82FF.toInt() else 0xFF2F5BE0.toInt()
            rv.setInt(R.id.wroot, "setBackgroundResource", if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg)
            rv.setTextColor(R.id.wtitle, inkMain)
            rv.setInt(R.id.wcount, "setBackgroundColor", if (dark) 0xFF1B2440.toInt() else 0xFFE8EDFD.toInt())
            rv.setTextColor(R.id.wcount, accent)
            rv.setTextColor(R.id.wadd, accent)
            val db = Db(ctx)
            val now = System.currentTimeMillis()
            val today = db.tasks().filter { sameDay(it.dueAt, now) || (!it.done && it.dueAt < now) }
                .sortedBy { if (it.done) 1 else 0 }
                .take(4)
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
            rv.setOnClickPendingIntent(R.id.wtitle, openPi)
            rv.setOnClickPendingIntent(R.id.wadd, addPi)
            rv.setTextViewText(R.id.wcount, "" + today.count { !it.done })
            val rowIds = intArrayOf(R.id.wrow1, R.id.wrow2, R.id.wrow3, R.id.wrow4)
            val circIds = intArrayOf(R.id.wc1, R.id.wc2, R.id.wc3, R.id.wc4)
            val txtIds = intArrayOf(R.id.wt1, R.id.wt2, R.id.wt3, R.id.wt4)
            val timeIds = intArrayOf(R.id.wtime1, R.id.wtime2, R.id.wtime3, R.id.wtime4)
            for (i in 0 until 4) {
                if (i < today.size) {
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
                    val bi = Intent(ctx, WidgetProvider::class.java)
                    bi.action = ACTION_DONE
                    bi.putExtra("task", t.id)
                    val pi = PendingIntent.getBroadcast(
                        ctx, (2000 + t.id).toInt(), bi,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    rv.setOnClickPendingIntent(rowIds[i], pi)
                } else {
                    rv.setViewVisibility(rowIds[i], View.GONE)
                }
            }
            return rv
        }
    }
}
