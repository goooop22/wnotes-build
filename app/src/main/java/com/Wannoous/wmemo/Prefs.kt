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

    var themeMode: Int
        get() = sp.getInt("theme_mode", 0)
        set(v) { sp.edit().putInt("theme_mode", v).apply() }


    // 0 صغير, 1 عادي, 2 كبير, 3 أكبر. clamped so an old stored value can never break the layout.
    var fontStep: Int
        get() = sp.getInt("font_step", 1).coerceIn(0, 3)
        set(v) { sp.edit().putInt("font_step", v.coerceIn(0, 3)).apply() }

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) { sp.edit().putBoolean("onboarded", v).apply() }

    var askedExact: Boolean
        get() = sp.getBoolean("asked_exact", false)
        set(v) { sp.edit().putBoolean("asked_exact", v).apply() }

    var lastBackup: Long
        get() = sp.getLong("last_backup", 0L)
        set(v) { sp.edit().putLong("last_backup", v).apply() }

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
