package com.Wannoous.wmemo

import android.app.PendingIntent
import android.os.Build
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.content.Intent
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb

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
        when (intent.action) {
            ACTION_DONE -> {
                val tid = intent.getLongExtra("task", 0L)
                val db = Db(context)
                val t = db.task(tid)
                if (t != null) completeTask(context, db, t)
                refreshAll(context)
                return
            }
            ACTION_SECTION -> {
                Prefs(context).widgetSection = intent.getIntExtra("section", 0)
                refreshAll(context)
                return
            }
            ACTION_NEXT -> {
                // Tapping the section name moves to the next section, the way the
                // reference widget's header does.
                val p = Prefs(context)
                p.widgetSection = (p.widgetSection + 1) % 4
                refreshAll(context)
                return
            }
            ACTION_DELETE -> {
                // Deleting from the widget keeps the task's own fields so «تراجع» can
                // put it back exactly as it was, without opening the app.
                val tid = intent.getLongExtra("task", 0L)
                val db = Db(context)
                val t = db.task(tid)
                if (t != null) {
                    val p = Prefs(context)
                    p.undoTaskId = t.id
                    p.undoTaskTitle = t.title
                    p.undoTaskDue = t.dueAt
                    p.undoTaskRepeat = t.repeat
                    p.undoTaskCat = t.catId
                    p.undoTaskAlarm = t.alarm
                    p.undoTaskPreMin = t.preMin
                    p.undoAt = System.currentTimeMillis()
                    db.deleteTask(t.id)
                    // A deleted task must not remind him afterwards.
                    Alarms.cancel(context, t.id)
                }
                refreshAll(context)
                return
            }
            ACTION_NOTE_DEL -> {
                // The note is cleared from the widget itself, with no app screen involved.
                Prefs(context).pinnedNote = ""
                refreshAll(context)
                return
            }
            ACTION_UNDO -> {
                val p = Prefs(context)
                if (p.undoTaskId != 0L && System.currentTimeMillis() - p.undoAt < UNDO_WINDOW) {
                    val back = Task(
                        id = p.undoTaskId,
                        title = p.undoTaskTitle,
                        dueAt = p.undoTaskDue,
                        repeat = p.undoTaskRepeat,
                        catId = p.undoTaskCat,
                        preMin = p.undoTaskPreMin,
                        alarm = p.undoTaskAlarm
                    )
                    Db(context).restoreTask(back)
                    // Put the reminder back too, otherwise «تراجع» returns a task that
                    // never reminds him again.
                    if (back.alarm) Alarms.schedule(context, back)
                }
                p.undoTaskId = 0L
                p.undoTaskTitle = ""
                p.undoAt = 0L
                refreshAll(context)
                return
            }
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_DONE = "com.Wannoous.wmemo.WIDGET_DONE"
        const val ACTION_ADD = "com.Wannoous.wmemo.ADD_TASK"
        const val ACTION_OPEN = "com.Wannoous.wmemo.OPEN_TASK"
        const val ACTION_SECTION = "com.Wannoous.wmemo.WIDGET_SECTION"
        const val ACTION_NEXT = "com.Wannoous.wmemo.WIDGET_NEXT"
        const val ACTION_DELETE = "com.Wannoous.wmemo.WIDGET_DELETE"
        const val ACTION_UNDO = "com.Wannoous.wmemo.WIDGET_UNDO"
        const val ACTION_NOTE_DEL = "com.Wannoous.wmemo.WIDGET_NOTE_DEL"
        // How long «تراجع» stays available in the widget.
        const val UNDO_WINDOW = 15000L

        // The widget's own words follow the app's language setting, never the locale of
        // whatever context happens to render it (the launcher's, in the real world).
        // The box a task sits in: a shade off the card, in the shade that belongs to the
        // theme he chose, so a chip always reads as a chip.
        fun chipRes(themeMode: Int): Int = when (themeMode) {
            1 -> R.drawable.widget_chip_light
            3 -> R.drawable.widget_chip_black
            else -> R.drawable.widget_chip
        }

        private fun w(ctx: Context, ar: String, en: String): String =
            if (Prefs(ctx).lang == 2) en else ar

        private fun sectionTitle(ctx: Context, section: Int): String = when (section) {
            0 -> w(ctx, "اليوم", "Today")
            1 -> w(ctx, "غداً", "Tomorrow")
            2 -> w(ctx, "القادم", "Upcoming")
            else -> w(ctx, "لاحقاً", "Later")
        }


        // The wide panel: one line for each thing he wrote, a red dot beside every line, and
        // «إضافة» as the last line. The height he drags it to decides how many lines show.
        // The dot beside every task carries the accent too.
        private fun paintDot(rv: RemoteViews, dotId: Int, accent: Int) {
            try {
                rv.setInt(dotId, "setColorFilter", accent)
            } catch (e: Exception) {
            }
        }

        private fun buildWide(ctx: Context, wDp: Int, hDp: Int): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_wide)
            val prefs = Prefs(ctx)
            val now = System.currentTimeMillis()
            val today = now
            val tomorrow = addDays(now, 1)
            // Today's tasks and tomorrow's, in time order, so a task he wrote for today is
            // never hidden from the panel.
            val tasks = Db(ctx).tasks()
                .filter { sameDay(it.dueAt, today) || sameDay(it.dueAt, tomorrow) }
                .sortedWith(compareBy({ it.done }, { it.id }))

            // The panel follows the app's own theme: true black on the black theme, white on
            // the light one, and the app's dark card otherwise, with the ink and the accent to
            // match, so a placed widget never sits on the wrong colour.
            val black = prefs.themeMode == 3
            val light = prefs.themeMode == 1
            val ink = when {
                light -> 0xFF0F1420.toInt()
                else -> 0xFFE6EDF3.toInt()
            }
            // The colour he picked in «المظهر» reaches the widget too: «إضافة» and anything
            // else that carries the accent, in the shade that matches the panel's background.
            val dark = when (prefs.themeMode) {
                1 -> false
                2, 3 -> true
                else -> (ctx.resources.configuration.uiMode and
                    android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
            val pal = palFor(prefs.themeMode, dark).withAccent(prefs.accent, black)
            val accent = pal.blue.toArgb()
            // The card carries the colour, never the widget's root: the root stays fully
            // transparent so the wallpaper runs right up to the card's rounded edge and no
            // dark ring is drawn around it.
            rv.setInt(R.id.wdroot, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
            rv.setInt(
                R.id.wd_card,
                "setBackgroundResource",
                when {
                    black -> R.drawable.widget_wide_bg_black
                    light -> R.drawable.widget_wide_bg_light
                    else -> R.drawable.widget_wide_bg
                }
            )
            // «إضافة» is plain accent text on top of the card; every dot carries the accent too.
            rv.setTextColor(R.id.wd_add, accent)

            val open = Intent(ctx, MainActivity::class.java)
            open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            rv.setOnClickPendingIntent(
                R.id.wdroot,
                PendingIntent.getActivity(
                    ctx, 922, open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            // «إضافة» is the last line of the panel: it opens the writing field with
            // tomorrow already chosen.
            val qa = Intent(ctx, QuickAddActivity::class.java)
            qa.putExtra("day", 1)
            qa.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            rv.setOnClickPendingIntent(
                R.id.wd_add,
                PendingIntent.getActivity(
                    ctx, 921, qa,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // What the panel has to show: the note he wrote first, then tomorrow's tasks.
            val note = prefs.pinnedNote.trim()
            val items = ArrayList<WItem>()
            if (note.isNotEmpty()) items.add(WItem(note, -1L, 0L))
            for (t in tasks) items.add(WItem(t.title, t.id, t.dueAt))

            // How many 28dp lines fit above the footer.
            // Whole rows only: the list is given an exact height that is a multiple of the row
            // height, so the panel never shows half a row cut off at its bottom edge.
            val rowPx = 38
            // He wants two tasks and «إضافة», not a panel that keeps filling with rows. Two
            // is the ceiling; anything past that scrolls inside the panel.
            // How many whole rows the launcher height holds. Each row then gets an equal share
            // of that height, so the rows fill the panel edge to edge: no void, no sliced row.
            // Two task rows, with «إضافة» under them and nothing else inside the card. The
            // card is sized to its content, so any height the launcher adds is transparent.
            // At the small size the card is the button and one task; wider, two. When there are
            // more tasks than fit they live in the scrolling list under the button.
            // Two boxes always. The height the launcher reports is not the height it draws, so
            // the box count never depends on it: the boxes share whatever height there is, and
            // an empty box is the add button.
            val capacity = if (hDp < 60) 1 else 2
            android.util.Log.i(
                "WMEMO_WIDGET",
                "panel w=" + wDp + "dp h=" + hDp + "dp capacity=" + capacity +
                    " branch=" + (if (hDp in 1..95) "short" else "tall") +
                    " items=" + items.size
            )
            // One scrolling list, two rows in view, the last row always «إضافة». The two plain
            // rows behind it carry the same content, so a launcher that refuses the collection
            // still shows two rows instead of a blank card.
            return buildWideList(ctx, wDp, hDp, items, ink, accent, black, light)
            // More tasks than fit: a real scrolling list with «إضافة» fixed above it.
            try {
                // The list is exactly as tall as the two chips and their gaps, so the footer
                // sits right under them: no sliver at the bottom edge and no gap above «إضافة».
                android.util.Log.i("WMEMO_WIDGET", "collection path rows=" + items.size)
                rv.setViewLayoutHeight(
                    R.id.wd_list,
                    (capacity * rowPx).toFloat(),
                    android.util.TypedValue.COMPLEX_UNIT_DIP
                )
                rv.setRemoteAdapter(
                    R.id.wd_list,
                    Intent(ctx, WideWidgetService::class.java).putExtra("hdp", hDp)
                )
                rv.setPendingIntentTemplate(
                    R.id.wd_list,
                    PendingIntent.getActivity(
                        ctx,
                        950,
                        Intent(ctx, EditSheetActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    )
                )
            } catch (e: Exception) {
                // A launcher that refuses the collection still gets one line of ink, never an
                // empty block.
                rv.setViewVisibility(R.id.wd_list, View.GONE)
                rv.setViewVisibility(R.id.wd_fallback, View.VISIBLE)
                rv.setTextColor(R.id.wd_fallback, ink)
                rv.setTextViewText(
                    R.id.wd_fallback,
                    "\u200F" + (items.firstOrNull()?.title ?: w(ctx, "لا مهام هنا", "No tasks here"))
                )
            }
            return rv
        }

        // More tasks than fit: the chips live inside a plain ScrollView, so a third task
        // scrolls while the button stays where it is. No collection is involved.
        private fun buildWideScroll(
            ctx: Context,
            wDp: Int,
            items: List<WItem>,
            ink: Int,
            accent: Int,
            black: Boolean,
            light: Boolean,
            capacity: Int
        ): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_wide_scroll)
            rv.setInt(
                R.id.wd_card,
                "setBackgroundResource",
                when {
                    black -> R.drawable.widget_wide_bg_black
                    light -> R.drawable.widget_wide_bg_light
                    else -> R.drawable.widget_wide_bg
                }
            )
            // «إضافة» is plain accent text on top of the card; every dot carries the accent too.
            rv.setTextColor(R.id.wd_add, accent)
            // The card shows the whole chips that fit; the rest scroll inside the same box.
            try {
                rv.setViewLayoutHeight(
                    R.id.wd_scroll,
                    (capacity * 38).toFloat(),
                    android.util.TypedValue.COMPLEX_UNIT_DIP
                )
            } catch (e: Exception) {
            }
            val open = Intent(ctx, MainActivity::class.java)
            open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            rv.setOnClickPendingIntent(
                R.id.wdroot,
                PendingIntent.getActivity(
                    ctx, 922, open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            val qa = Intent(ctx, QuickAddActivity::class.java)
            qa.putExtra("day", 1)
            qa.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            rv.setOnClickPendingIntent(
                R.id.wd_add,
                PendingIntent.getActivity(
                    ctx, 921, qa,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            val rowIds = intArrayOf(R.id.wd_s1, R.id.wd_s2, R.id.wd_s3, R.id.wd_s4, R.id.wd_s5, R.id.wd_s6, R.id.wd_s7, R.id.wd_s8)
            val dotIds = intArrayOf(R.id.wd_sd1, R.id.wd_sd2, R.id.wd_sd3, R.id.wd_sd4, R.id.wd_sd5, R.id.wd_sd6, R.id.wd_sd7, R.id.wd_sd8)
            val titleIds = intArrayOf(R.id.wd_st1, R.id.wd_st2, R.id.wd_st3, R.id.wd_st4, R.id.wd_st5, R.id.wd_st6, R.id.wd_st7, R.id.wd_st8)
            val timeIds = intArrayOf(R.id.wd_sh1, R.id.wd_sh2, R.id.wd_sh3, R.id.wd_sh4, R.id.wd_sh5, R.id.wd_sh6, R.id.wd_sh7, R.id.wd_sh8)
            val quiet = if (light) 0xFF6B7280.toInt() else 0xFF8B949E.toInt()
            for (i in rowIds.indices) {
                val line = items.getOrNull(i)
                if (line == null) {
                    rv.setViewVisibility(rowIds[i], View.GONE)
                    continue
                }
                rv.setViewVisibility(rowIds[i], View.VISIBLE)
                rv.setInt(rowIds[i], "setBackgroundResource", chipRes(Prefs(ctx).themeMode))
                paintDot(rv, dotIds[i], accent)
                rv.setTextColor(titleIds[i], ink)
                rv.setTextViewText(titleIds[i], "\u200F" + line.title)
                rv.setTextColor(timeIds[i], quiet)
                rv.setTextViewText(timeIds[i], if (line.due > 0L) fmtClock(line.due) else "")
                val target = Intent(ctx, EditSheetActivity::class.java)
                if (line.id < 0L) target.putExtra("note", true) else target.putExtra("task", line.id)
                target.putExtra("title", line.title)
                target.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                rv.setOnClickPendingIntent(
                    rowIds[i],
                    PendingIntent.getActivity(
                        ctx, 960 + i, target,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
            return rv
        }

        // The panel when everything fits: one plain row per line, then «إضافة» directly under
        // them. No collection, so nothing to scroll and nothing to leave a hole.
        // One scrolling list whose last row is always the accent «إضافة» row. Every row is the
        // same height and two of them are in view at the size his launcher gives.
        private fun buildWideList(
            ctx: Context,
            wDp: Int,
            hDp: Int,
            items: List<WItem>,
            ink: Int,
            accent: Int,
            black: Boolean,
            light: Boolean
        ): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_wide_list)
            rv.setInt(
                R.id.wdroot,
                "setBackgroundResource",
                when {
                    black -> R.drawable.widget_wide_bg_black
                    light -> R.drawable.widget_wide_bg_light
                    else -> R.drawable.widget_wide_bg
                }
            )
            val open = Intent(ctx, MainActivity::class.java)
            open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            rv.setOnClickPendingIntent(
                R.id.wdroot,
                PendingIntent.getActivity(
                    ctx, 922, open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            // Two rows in view: the row height is the card's usable height split in two.
            // Two rows of a fixed height: the launcher's reported height does not match the
            // height it actually draws, so guessing from it left a half row at the card's edge.
            val rowH = 34
            if (fallbackGone(ctx)) {
                // The collection draws here, so nothing sits behind it.
                rv.setViewVisibility(R.id.wd_plain, View.GONE)
            }
            val quiet = if (light) 0xFF6B7280.toInt() else 0xFF8B949E.toInt()
            val rowIds = intArrayOf(R.id.wd_p1, R.id.wd_p2)
            val dotIds = intArrayOf(R.id.wd_pd1, R.id.wd_pd2)
            val textIds = intArrayOf(R.id.wd_pt1, R.id.wd_pt2)
            val timeIds = intArrayOf(R.id.wd_ph1, R.id.wd_ph2)
            for (i in rowIds.indices) {
                val line = items.getOrNull(i)
                if (line == null) {
                    // An empty row is the add button: accent «إضافة», no dot, no time.
                    rv.setViewVisibility(dotIds[i], View.GONE)
                    rv.setInt(textIds[i], "setGravity", android.view.Gravity.CENTER)
                    rv.setTextColor(textIds[i], accent)
                    rv.setTextViewText(textIds[i], w(ctx, "إضافة", "Add"))
                    rv.setTextViewText(timeIds[i], "")
                    val qa = Intent(ctx, QuickAddActivity::class.java)
                    qa.putExtra("day", 1)
                    qa.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    rv.setOnClickPendingIntent(
                        rowIds[i],
                        PendingIntent.getActivity(
                            ctx, 921 + i, qa,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                } else {
                    rv.setViewVisibility(dotIds[i], View.VISIBLE)
                    rv.setInt(textIds[i], "setGravity", android.view.Gravity.RIGHT or
                        android.view.Gravity.CENTER_VERTICAL)
                    rv.setTextColor(textIds[i], ink)
                    rv.setTextViewText(textIds[i], "\u200F" + line.title)
                    rv.setTextColor(timeIds[i], quiet)
                    rv.setTextViewText(timeIds[i], if (line.due > 0L) fmtClock(line.due) else "")
                    val target = Intent(ctx, EditSheetActivity::class.java)
                    if (line.id < 0L) target.putExtra("note", true) else target.putExtra("task", line.id)
                    target.putExtra("title", line.title)
                    target.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    rv.setOnClickPendingIntent(
                        rowIds[i],
                        PendingIntent.getActivity(
                            ctx, 940 + i, target,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                }
            }
            try {
                rv.setRemoteAdapter(
                    R.id.wd_list,
                    Intent(ctx, WideWidgetService::class.java)
                        .putExtra("hdp", hDp)
                        .putExtra("rowH", rowH)
                )
                // One template for every row: the fill-in intent says which task, or that the
                // row is the add row.
                rv.setPendingIntentTemplate(
                    R.id.wd_list,
                    PendingIntent.getActivity(
                        ctx,
                        950,
                        Intent(ctx, EditSheetActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    )
                )
                android.util.Log.i(
                    "WMEMO_WIDGET",
                    "list rowH=" + rowH + "dp items=" + items.size + " plain rows behind"
                )
            } catch (e: Exception) {
                android.util.Log.i("WMEMO_WIDGET", "list refused: " + e)
            }
            return rv
        }

        private fun buildWideFit(
            ctx: Context,
            wDp: Int,
            hDp: Int,
            items: List<WItem>,
            ink: Int,
            accent: Int,
            black: Boolean,
            light: Boolean,
            overflowFrom: Int = -1,
            slots: Int = 6
        ): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_wide_fit)
            rv.setInt(
                R.id.wdroot,
                "setBackgroundResource",
                when {
                    black -> R.drawable.widget_wide_bg_black
                    light -> R.drawable.widget_wide_bg_light
                    else -> R.drawable.widget_wide_bg
                }
            )
            val open = Intent(ctx, MainActivity::class.java)
            open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            rv.setOnClickPendingIntent(
                R.id.wdroot,
                PendingIntent.getActivity(
                    ctx, 922, open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            // The box heights and gaps live in the layout, never in setViewLayoutHeight: that
            // call replaces the row's layout params and throws its margins away, which left the
            // two boxes touching. A short card only tightens the card's own padding.
            val tight = hDp in 1..95
            val d = ctx.resources.displayMetrics.density
            val padTop = if (tight) 2f else 6f
            val padBottom = if (tight) 2f else 4f
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                try {
                    rv.setViewPadding(
                        R.id.wdroot,
                        (14 * d).toInt(), (padTop * d).toInt(),
                        (14 * d).toInt(), (padBottom * d).toInt()
                    )
                } catch (e: Exception) {
                }
            }

            val rowIds = intArrayOf(
                R.id.wd_r1, R.id.wd_r2, R.id.wd_r3, R.id.wd_r4, R.id.wd_r5, R.id.wd_r6
            )
            val dotIds = intArrayOf(
                R.id.wd_d1, R.id.wd_d2, R.id.wd_d3, R.id.wd_d4, R.id.wd_d5, R.id.wd_d6
            )
            val textIds = intArrayOf(
                R.id.wd_t1, R.id.wd_t2, R.id.wd_t3, R.id.wd_t4, R.id.wd_t5, R.id.wd_t6
            )
            val timeIds = intArrayOf(
                R.id.wd_h1, R.id.wd_h2, R.id.wd_h3, R.id.wd_h4, R.id.wd_h5, R.id.wd_h6
            )
            // The time is quiet ink: there when he looks, never louder than the task itself.
            val quiet = if (light) 0xFF6B7280.toInt() else 0xFF8B949E.toInt()
            fun paintRow(i: Int, line: WItem) {
                rv.setViewVisibility(rowIds[i], View.VISIBLE)
                rv.setInt(rowIds[i], "setBackgroundResource", chipRes(Prefs(ctx).themeMode))
                // A filled box carries its red dot, the way he said it should look.
                rv.setViewVisibility(dotIds[i], View.VISIBLE)
                rv.setInt(textIds[i], "setGravity", android.view.Gravity.RIGHT or
                    android.view.Gravity.CENTER_VERTICAL)
                rv.setTextColor(textIds[i], ink)
                rv.setTextViewText(textIds[i], "\u200F" + line.title)
                rv.setTextColor(timeIds[i], quiet)
                rv.setTextViewText(timeIds[i], if (line.due > 0L) fmtClock(line.due) else "")
                val target = Intent(ctx, EditSheetActivity::class.java)
                if (line.id < 0L) target.putExtra("note", true) else target.putExtra("task", line.id)
                target.putExtra("title", line.title)
                target.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                rv.setOnClickPendingIntent(
                    rowIds[i],
                    PendingIntent.getActivity(
                        ctx, 940 + i, target,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
            // When there are more tasks than chips, the chips above the list carry the first
            // ones and only the rest goes in the list.
            // An empty box is the add button: «إضافة» centred in the accent colour, no dot and
            // no time. It opens the add screen the moment he taps it.
            fun paintEmptySlot(i: Int) {
                rv.setViewVisibility(rowIds[i], View.VISIBLE)
                rv.setInt(rowIds[i], "setBackgroundResource", chipRes(Prefs(ctx).themeMode))
                rv.setViewVisibility(dotIds[i], View.GONE)
                rv.setInt(textIds[i], "setGravity", android.view.Gravity.CENTER)
                rv.setTextColor(textIds[i], accent)
                rv.setTextViewText(textIds[i], w(ctx, "إضافة", "Add"))
                rv.setTextViewText(timeIds[i], "")
                val qa = Intent(ctx, QuickAddActivity::class.java)
                qa.putExtra("day", 1)
                qa.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                rv.setOnClickPendingIntent(
                    rowIds[i],
                    PendingIntent.getActivity(
                        ctx, 921 + i, qa,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
            // Every row takes an equal share of the card, so the list chip is sized from the
            // share instead of a fixed height: whatever height the launcher gives, nothing clips.
            val shares = (if (overflowFrom >= 0) overflowFrom + 1 else slots).coerceAtLeast(1)
            val listChip = (((hDp - 10) / shares) - 6).coerceIn(18, 30)
            val plain = if (overflowFrom >= 0) items.take(overflowFrom) else items
            for (i in rowIds.indices) {
                if (i >= slots) {
                    rv.setViewVisibility(rowIds[i], View.GONE)
                    continue
                }
                val line = plain.getOrNull(i)
                if (line == null) paintEmptySlot(i) else paintRow(i, line)
            }
            // The overflow scrolls in a one-row list under the plain chips. The chips above it
            // are already filled, so a launcher that refuses the collection shows tasks, never
            // an empty block.
            if (overflowFrom >= 0 && items.size > overflowFrom) {
                try {
                    rv.setViewVisibility(R.id.wd_fallback, View.GONE)
                    rv.setViewVisibility(R.id.wd_list, View.VISIBLE)
                    rv.setRemoteAdapter(
                        R.id.wd_list,
                        Intent(ctx, WideWidgetService::class.java)
                            .putExtra("hdp", hDp)
                            .putExtra("start", overflowFrom)
                            .putExtra("chipH", listChip)
                    )
                    rv.setPendingIntentTemplate(
                        R.id.wd_list,
                        PendingIntent.getActivity(
                            ctx,
                            950,
                            Intent(ctx, EditSheetActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                        )
                    )
                    android.util.Log.i(
                        "WMEMO_WIDGET",
                        "slots=" + slots + " filled=" + plain.size +
                            " list from=" + overflowFrom +
                            " rest=" + (items.size - overflowFrom)
                    )
                } catch (e: Exception) {
                    // A launcher that refuses the collection gets one more plain chip instead.
                    rv.setViewVisibility(R.id.wd_list, View.GONE)
                    val extra = items.getOrNull(overflowFrom)
                    if (extra != null && overflowFrom < rowIds.size) {
                        paintRow(overflowFrom, extra)
                    }
                    android.util.Log.i("WMEMO_WIDGET", "hybrid list refused, plain rows only")
                }
            }
            return rv
        }

        private fun fillRows(
            rv: RemoteViews,
            ctx: Context,
            tasks: List<Task>,
            rows: IntArray,
            titles: IntArray,
            times: IntArray
        ) {
            for (i in rows.indices) {
                val t = tasks.getOrNull(i)
                if (t == null) {
                    rv.setViewVisibility(rows[i], if (i == 0) View.VISIBLE else View.GONE)
                    if (i == 0) {
                        rv.setTextViewText(titles[i], w(ctx, "لا مهام هنا", "No tasks here"))
                        rv.setTextViewText(times[i], "")
                    }
                } else {
                    rv.setViewVisibility(rows[i], View.VISIBLE)
                    rv.setTextViewText(titles[i], t.title)
                    rv.setTextViewText(times[i], fmtClock(t.dueAt))
                }
            }
        }

        // Set once a host has asked the collection for rows, so the two plain rows behind the
        // list stop showing through it.
        fun fallbackGone(ctx: Context): Boolean =
            ctx.getSharedPreferences("wnotes", Context.MODE_PRIVATE)
                .getBoolean("fallback_gone", false)

        fun setFallbackGone(ctx: Context) {
            ctx.getSharedPreferences("wnotes", Context.MODE_PRIVATE).edit()
                .putBoolean("fallback_gone", true).apply()
        }

        // Only the rows change: asking for them again keeps the launcher's adapter bound, so
        // the widget never drops back to «جارى التحميل...».
        fun rowsChanged(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val cn = ComponentName(ctx, WidgetProvider::class.java)
                for (id in mgr.getAppWidgetIds(cn)) {
                    mgr.notifyAppWidgetViewDataChanged(id, R.id.wd_list)
                }
            } catch (e: Exception) {
            }
        }

        // The undo row's thin line shortens once a second, so the widget is redrawn a few
        // times while the window is open and once more when it closes.
        fun pulseUndo(ctx: Context) {
            // The rows are asked for again, never re-bound: replacing the whole RemoteViews
            // makes the launcher drop its adapter and sit on «جارى التحميل...».
            try {
                val h = android.os.Handler(android.os.Looper.getMainLooper())
                for (i in 1..(UndoSeconds + 1)) {
                    h.postDelayed({
                        try {
                            val mgr = AppWidgetManager.getInstance(ctx)
                            val cn = ComponentName(ctx, WidgetProvider::class.java)
                            for (id in mgr.getAppWidgetIds(cn)) {
                                mgr.notifyAppWidgetViewDataChanged(id, R.id.wd_list)
                            }
                        } catch (e: Exception) {
                        }
                    }, i * 1000L)
                }
            } catch (e: Exception) {
            }
        }

        fun refreshAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val cn = ComponentName(ctx, WidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(cn)
                for (id in ids) {
                    mgr.updateAppWidget(id, build(ctx, mgr, id))
                    try {
                        // The lines live in a collection, so it is told to re-read them too.
                        mgr.notifyAppWidgetViewDataChanged(id, R.id.wd_list)
                    } catch (e: Exception) {
                    }
                }
            } catch (e: Exception) {
            }
        }

        private fun dp(ctx: Context, v: Int): Int =
            (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

        private fun build(ctx: Context, mgr: AppWidgetManager, id: Int): RemoteViews {
            val opts = try { mgr.getAppWidgetOptions(id) } catch (e: Exception) { null }
            // The options bound the size the widget currently has: the MIN fields carry the
            // current size in portrait and the MAX fields carry it in landscape. Averaging them
            // described the range it could be dragged to instead of the size it is, so the
            // panel was always built for a size it never had.
            val minW = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320) ?: 320
            val maxW = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW) ?: minW
            val minH = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 96) ?: 96
            val maxH = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH) ?: minH
            val portrait = ctx.resources.configuration.orientation ==
                android.content.res.Configuration.ORIENTATION_PORTRAIT
            val wDp = if (portrait) minW else maxW
            val hDp = if (portrait) minH else maxH
            android.util.Log.i(
                "WMEMO_WIDGET",
                "options min=" + minW + "x" + minH + " max=" + maxW + "x" + maxH +
                    " portrait=" + portrait + " chosen=" + wDp + "x" + hDp
            )
            return buildSized(ctx, wDp, hDp)
        }

        // The same builder the launcher gets, but at a size picked by the caller. The
        // widget lab screen uses it to show what the launcher would really render.
        fun buildSized(ctx: Context, wDp: Int, hDp: Int): RemoteViews {
            // The wide, short panel is its own arrangement: the add link, غداً, and the tasks of
            // tomorrow. Nothing else of the four sections appears in it.
            // His own panel is 320x170 on the home screen, so the wide arrangement has to
            // claim that height too, or the launcher draws the day/time layout instead.
            // The wide panel answers every size it can be dragged to: one chip at the smallest
            // size, two when there is room, and the rest scroll. Nothing falls through to a
            // builder that cannot draw at that size.
            if (wDp >= 150) return buildWide(ctx, wDp, hDp)
            // Height decides how much fits. A wide, one-cell-high widget used to fall into the
            // one-line branch and draw a single line of ink on its own background, which read as
            // an empty block; now only a genuinely short widget goes there, and it keeps the
            // header and the add link.
            // The wide, short panel he chose shows the section name, the two day buttons and the
            // add link, instead of trying to squeeze rows into a panel that has no room for them.
            val pillsMode = hDp < 190 && wDp >= 220
            val rows = when {
                pillsMode -> 0
                hDp < 55 -> 0
                hDp < 110 -> 1
                hDp < 170 -> 2
                hDp < 230 -> 3
                else -> 4
            }
            val dark = isDarkNow(ctx)
            val now = System.currentTimeMillis()
            val prefs = Prefs(ctx)
            // He removed القادم، لاحقاً and اليوم from the widget: it shows غداً only. The app keeps
            // all four sections; this is only what the widget draws.
            val section = 1
            val rv = RemoteViews(ctx.packageName, R.layout.widget_today)
            val inkMain = if (dark) 0xFFEDF1F8.toInt() else 0xFF0F1420.toInt()
            val inkRow = if (dark) 0xFFC6CEDB.toInt() else 0xFF2B3446.toInt()
            val inkDone = if (dark) 0xFF818B9D.toInt() else 0xFF98A1B2.toInt()
            val inkTime = if (dark) 0xFF818B9D.toInt() else 0xFF8A93A6.toInt()
            val accent = if (dark) 0xFF5A82FF.toInt() else 0xFF2F5BE0.toInt()
            rv.setInt(
                R.id.wroot,
                "setBackgroundResource",
                if (dark) R.drawable.widget_bg_dark_tap else R.drawable.widget_bg_tap
            )
            rv.setTextColor(R.id.wtitle, inkMain)
            rv.setInt(R.id.wcount, "setBackgroundColor", if (dark) 0xFF1B2440.toInt() else 0xFFE8EDFD.toInt())
            rv.setTextColor(R.id.wcount, accent)
            rv.setTextColor(R.id.wadd, accent)
            rv.setTextColor(R.id.wundobtn, accent)
            rv.setTextColor(R.id.wdate, inkMain)
            val big = (hDp / 9 + 8).coerceIn(12, 22).toFloat()
            rv.setTextViewTextSize(R.id.wdate, android.util.TypedValue.COMPLEX_UNIT_SP, big)
            rv.setTextViewTextSize(R.id.wtitle, android.util.TypedValue.COMPLEX_UNIT_SP, big - 1f)
            rv.setTextViewTextSize(R.id.wcount, android.util.TypedValue.COMPLEX_UNIT_SP, big - 2f)

            val undoLive = prefs.undoTaskId != 0L && now - prefs.undoAt < UNDO_WINDOW

            // Every string the widget draws is set here, in the theme's own ink, so nothing
            // can come out dark-on-dark at a size that skips the header branch.
            rv.setTextColor(R.id.wtitle1, inkMain)
            rv.setTextColor(R.id.wempty, inkTime)
            rv.setTextViewText(R.id.wadd, w(ctx, "＋ إضافة مهمة", "+ Add task"))
            rv.setViewVisibility(R.id.wtitle, View.GONE)
            rv.setViewVisibility(R.id.wtitle1, View.GONE)
            rv.setTextViewText(R.id.wempty, w(ctx, "لا مهام هنا", "No tasks here"))
            rv.setTextViewText(R.id.wtitle1, sectionTitle(ctx, section))

            if (rows == 0 && pillsMode) {
                // His arrangement: the section name at the start edge, «＋ إضافة مهمة» on the same
                // line at the end edge, and اليوم and غداً as white buttons under the title. Each
                // button opens the writing field with that day already chosen.
                rv.setInt(R.id.wroot, "setGravity", android.view.Gravity.TOP or android.view.Gravity.START)
                rv.setViewVisibility(R.id.wdate, View.GONE)
                rv.setViewVisibility(R.id.whead, View.VISIBLE)
                rv.setViewVisibility(R.id.wtitle, View.VISIBLE)
                rv.setTextViewText(R.id.wtitle, sectionTitle(ctx, section))
                rv.setViewVisibility(R.id.wadd, View.VISIBLE)
                rv.setViewVisibility(R.id.wtitle1, View.GONE)
                rv.setViewVisibility(R.id.wdots, View.GONE)
                rv.setViewVisibility(R.id.wundo, View.GONE)
                rv.setViewVisibility(R.id.wcount, View.GONE)
                rv.setViewVisibility(R.id.wempty, View.GONE)
                rv.setViewPadding(R.id.wroot, dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10))
                // Stacked when there is height for two buttons, side by side when there is not,
                // so neither button is ever cut off.
                val stacked = hDp >= 95
                rv.setViewVisibility(R.id.wpills, if (stacked) View.VISIBLE else View.GONE)
                rv.setViewVisibility(R.id.wpillsrow, if (stacked) View.GONE else View.VISIBLE)
                val pillIds =
                    if (stacked) intArrayOf(R.id.wpill1, R.id.wpill2)
                    else intArrayOf(R.id.wpill3, R.id.wpill4)
                // Only غداً is left: اليوم is gone from the widget's display.
                for (i in 0..1) {
                    rv.setTextViewText(pillIds[i], w(ctx, "غداً", "Tomorrow"))
                    rv.setTextColor(pillIds[i], 0xFF0F1420.toInt())
                    val qa = Intent(ctx, QuickAddActivity::class.java)
                    qa.putExtra("day", 1)
                    qa.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    rv.setOnClickPendingIntent(
                        pillIds[i],
                        PendingIntent.getActivity(
                            ctx, 911, qa,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                }
                rv.setViewVisibility(
                    if (stacked) R.id.wpill2 else R.id.wpill4, View.GONE
                )
            } else if (rows == 0) {
                // A narrow, short widget: the section name at the start edge and the add link
                // at the end edge, on one line, like the header of every other size.
                rv.setViewVisibility(R.id.wpills, View.GONE)
                rv.setViewVisibility(R.id.wpillsrow, View.GONE)
                rv.setInt(R.id.wroot, "setGravity", android.view.Gravity.CENTER_VERTICAL)
                rv.setViewVisibility(R.id.wdate, View.GONE)
                rv.setViewVisibility(R.id.whead, View.VISIBLE)
                rv.setViewVisibility(R.id.wtitle, View.VISIBLE)
                rv.setTextViewText(R.id.wtitle, sectionTitle(ctx, section))
                rv.setViewVisibility(R.id.wadd, View.VISIBLE)
                rv.setViewVisibility(R.id.wtitle1, View.GONE)
                rv.setViewVisibility(R.id.wdots, View.GONE)
                rv.setViewVisibility(R.id.wundo, View.GONE)
                rv.setViewVisibility(R.id.wcount, View.GONE)
                rv.setViewVisibility(R.id.wempty, View.GONE)
                rv.setViewPadding(R.id.wroot, dp(ctx, 12), dp(ctx, 4), dp(ctx, 12), dp(ctx, 4))
            } else {
                rv.setViewVisibility(R.id.wpills, View.GONE)
                rv.setViewVisibility(R.id.wpillsrow, View.GONE)
                rv.setInt(R.id.wroot, "setGravity", android.view.Gravity.TOP)
                rv.setViewVisibility(R.id.wdate, View.GONE)
                rv.setViewVisibility(R.id.whead, View.VISIBLE)
                rv.setViewVisibility(R.id.wtitle1, View.GONE)
                rv.setViewVisibility(R.id.wtitle, View.VISIBLE)
                rv.setTextViewText(R.id.wtitle, sectionTitle(ctx, section))
                rv.setViewVisibility(R.id.wadd, View.VISIBLE)
                rv.setViewVisibility(R.id.wdots, View.GONE)
                // Text only: no count pill. The header shows the section name and the add
                // button, and nothing else.
                rv.setViewVisibility(R.id.wcount, View.GONE)
                rv.setViewPadding(R.id.wroot, dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 14))
            }

            val db = Db(ctx)
            val all = db.tasks()
            val tomorrow = addDays(now, 1)
            val dayAfter = dayStart(addDays(now, 2))
            val weekEnd = dayStart(addDays(now, 8))
            val inSection = all.filter { sameDay(it.dueAt, tomorrow) }
            val shown = inSection.sortedWith(compareBy({ it.done }, { it.id })).take(rows)
            rv.setTextViewText(R.id.wcount, "" + inSection.count { !it.done })
            // An empty section says so, so the widget never looks broken.
            rv.setViewVisibility(
                R.id.wempty,
                if (rows > 0 && shown.isEmpty() && !undoLive) View.VISIBLE else View.GONE
            )

            val openIntent = Intent(ctx, MainActivity::class.java)
            openIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            val openPi = PendingIntent.getActivity(
                ctx, 900, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val addIntent = Intent(ctx, QuickAddActivity::class.java)
            addIntent.putExtra("day", 1)
            addIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            val addPi = PendingIntent.getActivity(
                ctx, 901, addIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.wroot, openPi)
            // The header moves to the next section; the dots below still jump straight
            // to any section.
            val nextIntent = Intent(ctx, WidgetProvider::class.java)
            nextIntent.action = ACTION_NEXT
            rv.setOnClickPendingIntent(
                R.id.wtitle,
                PendingIntent.getBroadcast(
                    ctx, 4200, nextIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            rv.setOnClickPendingIntent(R.id.wadd, addPi)

            // The section dots: the current one is filled, tapping another one switches.
            val dotIds = intArrayOf(R.id.wd0, R.id.wd1, R.id.wd2, R.id.wd3)
            for (i in 0 until 4) {
                rv.setImageViewResource(dotIds[i], if (i == section) R.drawable.wdot_on else R.drawable.wdot_off)
                val si = Intent(ctx, WidgetProvider::class.java)
                si.action = ACTION_SECTION
                si.putExtra("section", i)
                rv.setOnClickPendingIntent(
                    dotIds[i],
                    PendingIntent.getBroadcast(
                        ctx, 4000 + i, si,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }

            if (undoLive) {
                rv.setViewVisibility(R.id.wundo, View.VISIBLE)
                rv.setTextViewText(
                    R.id.wundotext,
                    w(ctx, "تم حذف «", "Deleted «") + prefs.undoTaskTitle + "»"
                )
                val ui = Intent(ctx, WidgetProvider::class.java)
                ui.action = ACTION_UNDO
                rv.setOnClickPendingIntent(
                    R.id.wundobtn,
                    PendingIntent.getBroadcast(
                        ctx, 4100, ui,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            } else {
                rv.setViewVisibility(R.id.wundo, View.GONE)
            }

            val rowIds = intArrayOf(R.id.wrow1, R.id.wrow2, R.id.wrow3, R.id.wrow4)
            val circIds = intArrayOf(R.id.wc1, R.id.wc2, R.id.wc3, R.id.wc4)
            val txtIds = intArrayOf(R.id.wt1, R.id.wt2, R.id.wt3, R.id.wt4)
            val timeIds = intArrayOf(R.id.wtime1, R.id.wtime2, R.id.wtime3, R.id.wtime4)
            val delIds = intArrayOf(R.id.wdel1, R.id.wdel2, R.id.wdel3, R.id.wdel4)
            for (i in 0 until 4) {
                // While «تراجع» is on screen it takes the place of the rows.
                // While «تراجع» is up it takes the place of the rows, the way his video does it.
                if (i < shown.size && i < rows && !undoLive) {
                    val t = shown[i]
                    rv.setViewVisibility(rowIds[i], View.VISIBLE)
                    rv.setTextViewText(txtIds[i], t.title)
                    rv.setTextViewText(timeIds[i], fmtClock(t.dueAt))
                    rv.setTextColor(timeIds[i], inkTime)
                    // No circle: the row is text. A done task reads as struck-through text.
                    rv.setViewVisibility(circIds[i], View.GONE)
                    if (t.done) {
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
                    // marks it done; the × deletes it and offers «تراجع».
                    val openOne = Intent(ctx, MainActivity::class.java)
                    openOne.action = ACTION_OPEN
                    openOne.putExtra("task", t.id)
                    openOne.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    rv.setOnClickPendingIntent(
                        rowIds[i],
                        PendingIntent.getActivity(
                            ctx, (3000 + t.id).toInt(), openOne,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                    val bi = Intent(ctx, WidgetProvider::class.java)
                    bi.action = ACTION_DONE
                    bi.putExtra("task", t.id)
                    rv.setOnClickPendingIntent(
                        circIds[i],
                        PendingIntent.getBroadcast(
                            ctx, (2000 + t.id).toInt(), bi,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                    val di = Intent(ctx, WidgetProvider::class.java)
                    di.action = ACTION_DELETE
                    di.putExtra("task", t.id)
                    rv.setOnClickPendingIntent(
                        delIds[i],
                        PendingIntent.getBroadcast(
                            ctx, (5000 + t.id).toInt(), di,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                } else {
                    rv.setViewVisibility(rowIds[i], View.GONE)
                }
            }
            return rv
        }
    }
}

// One line of the wide panel: what it says, which task it opens, and when it is due (0 for
// the note he pinned, which has no time).
data class WItem(val title: String, val id: Long, val due: Long)
