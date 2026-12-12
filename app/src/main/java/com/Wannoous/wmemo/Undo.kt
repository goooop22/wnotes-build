package com.Wannoous.wmemo

import android.content.Context

/** The task he just deleted, kept for the few seconds its row offers «تراجع». */
object Undo {
    private fun sp(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("wnotes", Context.MODE_PRIVATE)

    fun put(ctx: Context, t: Task) {
        sp(ctx).edit()
            .putLong("undo_id", t.id)
            .putString("undo_title", t.title)
            .putLong("undo_due", t.dueAt)
            .putLong("undo_until", System.currentTimeMillis() + UndoSeconds * 1000L)
            .apply()
    }

    fun id(ctx: Context): Long {
        val until = sp(ctx).getLong("undo_until", 0L)
        if (until <= System.currentTimeMillis()) return 0L
        return sp(ctx).getLong("undo_id", 0L)
    }

    fun title(ctx: Context): String = sp(ctx).getString("undo_title", "") ?: ""

    fun due(ctx: Context): Long = sp(ctx).getLong("undo_due", 0L)

    fun secondsLeft(ctx: Context): Int {
        val ms = sp(ctx).getLong("undo_until", 0L) - System.currentTimeMillis()
        if (ms <= 0L) return 0
        return ((ms + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun clear(ctx: Context) {
        sp(ctx).edit()
            .remove("undo_id").remove("undo_title")
            .remove("undo_due").remove("undo_until").apply()
    }
}
