package com.Wannoous.wmemo

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("wnotes", Context.MODE_PRIVATE)

    var autoClear: Boolean
        get() = sp.getBoolean("auto_clear", false)
        set(v) { sp.edit().putBoolean("auto_clear", v).apply() }

    var autoClearDays: Int
        get() = sp.getInt("auto_clear_days", 7)
        set(v) { sp.edit().putInt("auto_clear_days", v).apply() }

    /** 0 = follow the device, 1 = العربية, 2 = English. */
    var lang: Int
        get() = sp.getInt("lang", 0).coerceIn(0, 2)
        set(v) { sp.edit().putInt("lang", v.coerceIn(0, 2)).apply() }

    /** 0 follows the phone, 1 light, 2 dark, 3 true black. */
    var themeMode: Int
        get() = sp.getInt("theme_mode", 0).coerceIn(0, 3)
        set(v) { sp.edit().putInt("theme_mode", v.coerceIn(0, 3)).apply() }

    /** The notification sound he picked, as a uri. Empty means the phone's default. */
    var notifSound: String
        get() = sp.getString("notifSound", "") ?: ""
        set(v) { sp.edit().putString("notifSound", v).apply() }

    /** Which accent colour he picked: 0 is the app's own blue. */
    var accent: Int
        get() = sp.getInt("accent", 0).coerceIn(0, 4)
        set(v) { sp.edit().putInt("accent", v.coerceIn(0, 4)).apply() }


    // Text scale in percent, 85..130. The four old steps map to the nearest percentage
    // once, so an update keeps whatever size he had chosen before.
    var fontPct: Int
        get() = if (sp.contains("font_pct")) {
            sp.getInt("font_pct", 100).coerceIn(85, 130)
        } else {
            when (sp.getInt("font_step", 1)) {
                0 -> 90
                2 -> 115
                3 -> 130
                else -> 100
            }
        }
        set(v) { sp.edit().putInt("font_pct", v.coerceIn(85, 130)).apply() }

    /** Which wide widget shape to draw: 1, 2 or 3. Only the lab and the tour change it. */
    var wideStyle: Int
        get() = sp.getInt("wide_style", 1).coerceIn(1, 3)
        set(v) { sp.edit().putInt("wide_style", v.coerceIn(1, 3)).apply() }

    /** Log ids whose pinned notification is currently posted, as a comma list. */
    var pinPosted: String
        get() = sp.getString("pin_posted", "") ?: ""
        set(v) { sp.edit().putString("pin_posted", v).apply() }

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) { sp.edit().putBoolean("onboarded", v).apply() }

    var askedExact: Boolean
        get() = sp.getBoolean("asked_exact", false)
        set(v) { sp.edit().putBoolean("asked_exact", v).apply() }

    var lastBackup: Long
        get() = sp.getLong("last_backup", 0L)
        set(v) { sp.edit().putLong("last_backup", v).apply() }

    /** Which section the widget is showing: 0 اليوم, 1 غداً, 2 القادم, 3 لاحقاً. */
    var widgetSection: Int
        get() = sp.getInt("widget_section", 0).coerceIn(0, 3)
        set(v) { sp.edit().putInt("widget_section", v.coerceIn(0, 3)).apply() }

    /** The task the widget just deleted, so «تراجع» can bring it back. */
    var undoTaskId: Long
        get() = sp.getLong("widget_undo_id", 0L)
        set(v) { sp.edit().putLong("widget_undo_id", v).apply() }

    var undoTaskTitle: String
        get() = sp.getString("widget_undo_title", "") ?: ""
        set(v) { sp.edit().putString("widget_undo_title", v).apply() }

    var undoTaskDue: Long
        get() = sp.getLong("widget_undo_due", 0L)
        set(v) { sp.edit().putLong("widget_undo_due", v).apply() }

    var undoTaskRepeat: String
        get() = sp.getString("widget_undo_repeat", "none") ?: "none"
        set(v) { sp.edit().putString("widget_undo_repeat", v).apply() }

    var undoTaskCat: Long
        get() = sp.getLong("widget_undo_cat", 0L)
        set(v) { sp.edit().putLong("widget_undo_cat", v).apply() }

    var undoTaskAlarm: Boolean
        get() = sp.getBoolean("widget_undo_alarm", false)
        set(v) { sp.edit().putBoolean("widget_undo_alarm", v).apply() }

    var undoTaskPreMin: Int
        get() = sp.getInt("widget_undo_pre", 0)
        set(v) { sp.edit().putInt("widget_undo_pre", v).apply() }

    var undoAt: Long
        get() = sp.getLong("widget_undo_at", 0L)
        set(v) { sp.edit().putLong("widget_undo_at", v).apply() }

    var appOrder: List<String>
        get() = (sp.getString("app_order", "") ?: "").split(",").filter { it.isNotBlank() }
        set(v) { sp.edit().putString("app_order", v.joinToString(",")).apply() }

    var pinnedNote: String
        get() = sp.getString("pinned_note", "") ?: ""
        set(v) { sp.edit().putString("pinned_note", v).apply() }

    fun excluded(): MutableSet<String> {
        val s = sp.getStringSet("excluded", null) ?: return mutableSetOf()
        return HashSet(s)
    }

    fun setExcluded(set: Set<String>) {
        sp.edit().putStringSet("excluded", HashSet(set)).apply()
    }
}
