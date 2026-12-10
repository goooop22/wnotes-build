package com.Wannoous.wnotes

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Captured notifications live in their own database file (notif_log.db) so that
 * Android's automatic backup and device-to-device transfer can exclude exactly
 * this store while the user's own tasks and notes stay backed up.
 */
class Log(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "notif_log.db", null, 3) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE notif_log(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT, app_label TEXT, " +
                "title TEXT, body TEXT, ts INTEGER, read INTEGER, pinTs INTEGER NOT NULL DEFAULT 0, nkey TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE notif_log ADD COLUMN pinTs INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE notif_log ADD COLUMN nkey TEXT")
        }
    }

    private fun <T> query(sql: String, args: Array<String> = emptyArray(), map: (Cursor) -> T): List<T> {
        val out = ArrayList<T>()
        val c = readableDatabase.rawQuery(sql, args)
        try {
            while (c.moveToNext()) out.add(map(c))
        } finally {
            c.close()
        }
        return out
    }

    /**
     * One row per notification, not one per post. Android re-posts a notification
     * when it updates, so a matching key updates the row it already has: same id,
     * same read state, same pin.
     */
    fun logInsert(pkg: String, label: String, title: String, text: String, ts: Long, nkey: String = "") {
        if (nkey.isNotEmpty()) {
            val id = query("SELECT id FROM notif_log WHERE nkey = ? ORDER BY id DESC LIMIT 1", arrayOf(nkey)) { it.getLong(0) }.firstOrNull()
            if (id != null) {
                val u = ContentValues()
                u.put("app_label", label)
                u.put("title", title)
                u.put("body", text)
                u.put("ts", ts)
                writableDatabase.update("notif_log", u, "id = ?", arrayOf(id.toString()))
                return
            }
        }
        val v = ContentValues()
        v.put("pkg", pkg)
        v.put("app_label", label)
        v.put("title", title)
        v.put("body", text)
        v.put("ts", ts)
        v.put("read", 0)
        if (nkey.isNotEmpty()) v.put("nkey", nkey)
        writableDatabase.insert("notif_log", null, v)
    }

    fun logTrim(keep: Int) {
        writableDatabase.execSQL(
            "DELETE FROM notif_log WHERE id NOT IN (SELECT id FROM notif_log ORDER BY ts DESC LIMIT " + keep + ")"
        )
    }

    fun log(): List<Logged> = query(
        "SELECT id, pkg, app_label, title, body, ts, read, pinTs FROM (" +
            "SELECT *, ROW_NUMBER() OVER (PARTITION BY pkg, title, body, CAST(ts / 60000 AS INTEGER) " +
            "ORDER BY pinTs DESC, ts DESC) AS rn FROM notif_log" +
            ") WHERE rn = 1 ORDER BY ts DESC LIMIT 400"
    ) { c ->
        Logged(
            c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "",
            c.getString(3) ?: "", c.getString(4) ?: "", c.getLong(5), c.getInt(6) != 0, c.getLong(7)
        )
    }

    fun logItem(id: Long): Logged? = query(
        "SELECT id, pkg, app_label, title, body, ts, read, pinTs FROM notif_log WHERE id = ?",
        arrayOf(id.toString())
    ) { c ->
        Logged(
            c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "",
            c.getString(3) ?: "", c.getString(4) ?: "", c.getLong(5), c.getInt(6) != 0, c.getLong(7)
        )
    }.firstOrNull()

    fun logCount(): Int = query("SELECT COUNT(*) FROM notif_log") { it.getInt(0) }.firstOrNull() ?: 0

    fun logUnread(): Int = query("SELECT COUNT(*) FROM notif_log WHERE read = 0") { it.getInt(0) }.firstOrNull() ?: 0

    fun logSetPin(id: Long, pinTs: Long) {
        writableDatabase.execSQL("UPDATE notif_log SET pinTs = ? WHERE id = ?", arrayOf<Any>(pinTs, id))
    }

    fun logMarkRead(id: Long) {
        writableDatabase.execSQL("UPDATE notif_log SET read = 1 WHERE id = ?", arrayOf<Any>(id))
    }

    fun logDelete(id: Long) {
        writableDatabase.execSQL("DELETE FROM notif_log WHERE id = ?", arrayOf<Any>(id))
    }

    fun logRestore(pkg: String, label: String, title: String, text: String, ts: Long, read: Boolean) {
        val v = ContentValues()
        v.put("pkg", pkg)
        v.put("app_label", label)
        v.put("title", title)
        v.put("body", text)
        v.put("ts", ts)
        v.put("read", if (read) 1 else 0)
        writableDatabase.insert("notif_log", null, v)
    }

    fun logClear() {
        writableDatabase.execSQL("DELETE FROM notif_log")
    }

    fun logAutoClear(days: Int) {
        val cut = System.currentTimeMillis() - days * 86400000L
        writableDatabase.execSQL("DELETE FROM notif_log WHERE ts < ?", arrayOf<Any>(cut))
    }

    fun logApps(): List<Pair<String, String>> = query(
        "SELECT pkg, app_label FROM notif_log GROUP BY pkg ORDER BY COUNT(*) DESC"
    ) { c -> (c.getString(0) ?: "") to (c.getString(1) ?: "") }
}
