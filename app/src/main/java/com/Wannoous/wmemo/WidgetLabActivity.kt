package com.Wannoous.wmemo

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

// A hidden screen that renders the widget's own RemoteViews at a few sizes, the way a
// launcher would, and can drive the same broadcasts the widget's own buttons send. It
// exists so the widget can be looked at and exercised on a real device without placing it
// on the home screen. Nothing here is part of the app the user sees: it is not exported
// and has no launcher entry, so it is only reachable by an explicit intent.
class WidgetLabActivity : Activity() {

    private val holders = ArrayList<FrameLayout>()
    // The wide, one-cell-high sizes are the ones his home screen uses, and the ones the
    // widget used to draw empty.
    // His wide panel first, then the neighbouring sizes, then the tall ones.
    private var sizes = listOf(368 to 124, 368 to 87, 320 to 110, 320 to 60, 150 to 110)
    private val tick = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 1500)
        }
    }
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A test can ask for a known number of tasks so the panel can be filled for real,
        // then read the count back from the log instead of assuming the taps landed.
        val want = intent?.getIntExtra("seed", 0) ?: 0
        // A test can empty the panel first, so the 0-task and 1-task states can be seen.
        if (intent?.getBooleanExtra("clear", false) == true) {
            val db = Db(this)
            for (t in db.tasks()) db.deleteTask(t.id)
            Prefs(this).pinnedNote = ""
            WidgetProvider.refreshAll(this)
            if (want == 0) {
                finish()
                return
            }
        }
        if (want > 0) {
            val db = Db(this)
            val base = System.currentTimeMillis()
            for (i in 1..want) {
                db.saveTask(
                    Task(
                        title = "Task" + i,
                        dueAt = addDays(base, 1) + i * 60000L,
                        repeat = "none",
                        catId = 0
                    )
                )
            }
            WidgetProvider.refreshAll(this)
            android.util.Log.i("WMEMO_SEED", "tasks now: " + db.tasks().size)
            finish()
            return
        }
        seed()
        // `--ez wideonly true` renders his wide panel alone, so it can be photographed on its own.
        val wideOnly = intent?.getBooleanExtra("wideonly", false) == true
        // His own panel as he dragged it on his home screen, then the 320x170 one,
        // so the tour can show both fits in one picture.
        if (wideOnly) sizes = listOf(370 to 130, 370 to 76, 320 to 170)
        val d = resources.displayMetrics.density
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(if (wideOnly) 0xFF101010.toInt() else 0xFF0B0F17.toInt())
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding((10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt())
        scroll.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.addView(btn("التالي") { send(WidgetProvider.ACTION_NEXT, 0L) })
        bar.addView(btn("حذف") { send(WidgetProvider.ACTION_DELETE, firstTaskId()) })
        bar.addView(btn("تراجع") { send(WidgetProvider.ACTION_UNDO, 0L) })
        bar.addView(btn("تثبيت") { pinNewest() })
        bar.addView(btn("إلغاء التثبيت") { unpinNewest() })
        if (!wideOnly) {
            col.addView(bar)
            stats = TextView(this).apply {
                setTextColor(0xFF9AE6B4.toInt())
                textSize = 11f
            }
            col.addView(stats)
        }

        for ((wDp, hDp) in sizes) {
            col.addView(TextView(this).apply {
                text = "\u200F$wDp x $hDp dp"
                setTextColor(Color.WHITE)
                textSize = 12f
                gravity = Gravity.START
                setPadding(0, (8 * d).toInt(), 0, (4 * d).toInt())
            })
            val holder = FrameLayout(this)
            holder.layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
            holders.add(holder)
            col.addView(
                holder,
                LinearLayout.LayoutParams((wDp * d).toInt(), (hDp * d).toInt()).apply { bottomMargin = (8 * d).toInt() }
            )
        }
        setContentView(scroll)
        render()
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private var stats: TextView? = null

    private fun render() {
        val numbers = StringBuilder()
        for (i in sizes.indices) {
            val holder = holders[i]
            holder.removeAllViews()
            try {
                val rv = WidgetProvider.buildSized(this, sizes[i].first, sizes[i].second)
                holder.addView(rv.apply(this, holder))
            } catch (e: Throwable) {
                holder.addView(TextView(this).apply {
                    text = "FAILED: " + e
                    setTextColor(0xFFFF5555.toInt())
                    textSize = 11f
                })
            }
            val root = if (holder.childCount > 0) holder.getChildAt(0) else null
            val head = (root as? ViewGroup)?.getChildAt(0)
            val loc = IntArray(2)
            holder.getLocationOnScreen(loc)
            numbers.append(
                "${sizes[i].first}: box=" + holder.width + " root=" + (root?.width ?: -1) +
                    " head=" + (head?.width ?: -1) +
                    " at=" + loc[0] + "," + loc[1] + "," + holder.width + "," + holder.height + "\n"
            )
        }
        stats?.text = numbers.toString()
    }

    private fun btn(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            setOnClickListener { action() }
        }

    private fun send(action: String, task: Long) {
        val i = Intent(this, WidgetProvider::class.java).setAction(action)
        if (task != 0L) i.putExtra("task", task)
        sendBroadcast(i)
        handler.postDelayed({ render() }, 400)
    }

    private fun firstTaskId(): Long =
        try {
            Db(this).tasks().firstOrNull()?.id ?: 0L
        } catch (e: Exception) {
            0L
        }

    private fun pinNewest() {
        try {
            val log = Log(this)
            val rows = log.log()
            if (rows.isNotEmpty()) Pinned.pin(this, log, Prefs(this), rows.first())
        } catch (e: Exception) {
        }
    }

    private fun unpinNewest() {
        try {
            val log = Log(this)
            val rows = log.log()
            if (rows.isNotEmpty()) Pinned.unpin(this, log, Prefs(this), rows.first().id)
        } catch (e: Exception) {
        }
    }

    // Three tasks across two sections, so the widget has something real to show.
    private fun seed() {
        try {
            val db = Db(this)
            if (db.tasks().size >= 3) return
            val at = { h: Int, plusDays: Int ->
                val c = Calendar.getInstance()
                c.add(Calendar.DAY_OF_YEAR, plusDays)
                c.set(Calendar.HOUR_OF_DAY, h)
                c.set(Calendar.MINUTE, 0)
                c.set(Calendar.SECOND, 0)
                c.set(Calendar.MILLISECOND, 0)
                c.timeInMillis
            }
            db.saveTask(Task(title = "تسليم المشروع", dueAt = at(9, 1), repeat = "none", catId = 0))
            db.saveTask(Task(title = "مراجعة الفواتير", dueAt = at(11, 1), repeat = "none", catId = 0))
            db.saveTask(Task(title = "اتصال بالبنك", dueAt = at(18, 1), repeat = "none", catId = 0))
        } catch (e: Exception) {
        }
    }
}
