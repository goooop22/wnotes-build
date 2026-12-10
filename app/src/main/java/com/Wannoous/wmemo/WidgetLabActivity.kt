package com.Wannoous.wmemo

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// A hidden screen that renders the widget's own RemoteViews at a few sizes, the way a
// launcher would, so the widget can be looked at on a real device without placing it on
// the home screen. Nothing here is part of the app the user sees; it is only reachable
// by an explicit intent from the test harness.
class WidgetLabActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(0xFF0B0F17.toInt())
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding((14 * d).toInt(), (14 * d).toInt(), (14 * d).toInt(), (14 * d).toInt())
        scroll.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val sizes = listOf(150 to 110, 150 to 160, 250 to 160, 250 to 260)
        for ((wDp, hDp) in sizes) {
            col.addView(TextView(this).apply {
                text = "\u200F$wDp x $hDp dp"
                setTextColor(Color.WHITE)
                textSize = 12f
                gravity = Gravity.START
                setPadding(0, (10 * d).toInt(), 0, (4 * d).toInt())
            })
            val holder = FrameLayout(this)
            col.addView(
                holder,
                LinearLayout.LayoutParams((wDp * d).toInt(), (hDp * d).toInt()).apply { bottomMargin = (10 * d).toInt() }
            )
            try {
                val rv = WidgetProvider.buildSized(this, wDp, hDp)
                holder.addView(rv.apply(this, holder))
            } catch (e: Throwable) {
                col.addView(TextView(this).apply {
                    text = "FAILED $wDp x $hDp: " + e
                    setTextColor(0xFFFF5555.toInt())
                    textSize = 11f
                })
            }
        }
        setContentView(scroll)
    }
}
