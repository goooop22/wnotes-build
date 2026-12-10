package com.Wannoous.wnotes

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Task(
    val id: Long = 0L,
    val title: String = "",
    val dueAt: Long = System.currentTimeMillis(),
    val repeat: String = "none",
    val catId: Long = 0L,
    val preMin: Int = 0,
    val alarm: Boolean = true,
    val done: Boolean = false
)

data class Note(
    val id: Long = 0L,
    val title: String = "",
    val body: String = "",
    val pinned: Boolean = false,
    val updatedAt: Long = 0L
)

data class Cat(
    val id: Long = 0L,
    val name: String = "",
    val color: Int = 0xFF2F5BE0.toInt(),
    val sort: Int = 0
)

data class Logged(
    val id: Long = 0L,
    val pkg: String = "",
    val appLabel: String = "",
    val title: String = "",
    val text: String = "",
    val ts: Long = 0L,
    val read: Boolean = false
)

class Db(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "wnotes.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, due_at INTEGER, " +
                "repeat TEXT, cat_id INTEGER, pre_min INTEGER, alarm INTEGER, done INTEGER, created_at INTEGER)"
        )
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, body TEXT, pinned INTEGER, updated_at INTEGER)")
        db.execSQL("CREATE TABLE cats(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, color INTEGER, sort INTEGER)")
        db.execSQL(
            "CREATE TABLE notif_log(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT, app_label TEXT, " +
                "title TEXT, body TEXT, ts INTEGER, read INTEGER)"
        )
        val names = listOf("شغل", "شخصي", "دراسة")
        val colors = listOf(0xFF2F5BE0.toInt(), 0xFF12A150.toInt(), 0xFFE0A11B.toInt())
        for (i in names.indices) {
            val v = ContentValues()
            v.put("name", names[i])
            v.put("color", colors[i])
            v.put("sort", i)
            db.insert("cats", null, v)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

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

    private fun taskOf(c: Cursor) = Task(
        id = c.getLong(0),
        title = c.getString(1) ?: "",
        dueAt = c.getLong(2),
        repeat = c.getString(3) ?: "none",
        catId = c.getLong(4),
        preMin = c.getInt(5),
        alarm = c.getInt(6) != 0,
        done = c.getInt(7) != 0
    )

    private val taskCols = "id, title, due_at, repeat, cat_id, pre_min, alarm, done"

    fun tasks(): List<Task> = query("SELECT " + taskCols + " FROM tasks ORDER BY done ASC, due_at ASC") { taskOf(it) }

    fun task(id: Long): Task? =
        query("SELECT " + taskCols + " FROM tasks WHERE id = ?", arrayOf(id.toString())) { taskOf(it) }.firstOrNull()

    fun saveTask(t: Task): Long {
        val v = ContentValues()
        v.put("title", t.title)
        v.put("due_at", t.dueAt)
        v.put("repeat", t.repeat)
        v.put("cat_id", t.catId)
        v.put("pre_min", t.preMin)
        v.put("alarm", if (t.alarm) 1 else 0)
        v.put("done", if (t.done) 1 else 0)
        return if (t.id == 0L) {
            v.put("created_at", System.currentTimeMillis())
            writableDatabase.insert("tasks", null, v)
        } else {
            writableDatabase.update("tasks", v, "id = ?", arrayOf(t.id.toString()))
            t.id
        }
    }

    fun deleteTask(id: Long) {
        writableDatabase.delete("tasks", "id = ?", arrayOf(id.toString()))
    }

    fun setDone(id: Long, done: Boolean) {
        writableDatabase.execSQL("UPDATE tasks SET done = ? WHERE id = ?", arrayOf<Any>(if (done) 1 else 0, id))
    }

    fun advance(t: Task): Task {
        val step = when (t.repeat) {
            "daily" -> 86400000L
            "weekly" -> 604800000L
            else -> 0L
        }
        return if (step == 0L) t else t.copy(dueAt = t.dueAt + step, done = false)
    }

    fun notes(): List<Note> = query(
        "SELECT id, title, body, pinned, updated_at FROM notes ORDER BY pinned DESC, updated_at DESC"
    ) { c -> Note(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getInt(3) != 0, c.getLong(4)) }

    fun note(id: Long): Note? = query(
        "SELECT id, title, body, pinned, updated_at FROM notes WHERE id = ?", arrayOf(id.toString())
    ) { c -> Note(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getInt(3) != 0, c.getLong(4)) }.firstOrNull()

    fun saveNote(n: Note): Long {
        val v = ContentValues()
        v.put("title", n.title)
        v.put("body", n.body)
        v.put("pinned", if (n.pinned) 1 else 0)
        v.put("updated_at", System.currentTimeMillis())
        return if (n.id == 0L) writableDatabase.insert("notes", null, v) else {
            writableDatabase.update("notes", v, "id = ?", arrayOf(n.id.toString()))
            n.id
        }
    }

    fun deleteNote(id: Long) {
        writableDatabase.delete("notes", "id = ?", arrayOf(id.toString()))
    }

    fun setPinned(id: Long, pinned: Boolean) {
        writableDatabase.execSQL("UPDATE notes SET pinned = ? WHERE id = ?", arrayOf<Any>(if (pinned) 1 else 0, id))
    }

    fun cats(): List<Cat> = query("SELECT id, name, color, sort FROM cats ORDER BY sort ASC, id ASC") { c ->
        Cat(c.getLong(0), c.getString(1) ?: "", c.getInt(2), c.getInt(3))
    }

    fun saveCat(c: Cat): Long {
        val v = ContentValues()
        v.put("name", c.name)
        v.put("color", c.color)
        v.put("sort", c.sort)
        return if (c.id == 0L) writableDatabase.insert("cats", null, v) else {
            writableDatabase.update("cats", v, "id = ?", arrayOf(c.id.toString()))
            c.id
        }
    }

    fun deleteCat(id: Long) {
        writableDatabase.delete("cats", "id = ?", arrayOf(id.toString()))
        writableDatabase.execSQL("UPDATE tasks SET cat_id = 0 WHERE cat_id = ?", arrayOf<Any>(id))
    }

    fun catTaskCount(id: Long): Int =
        query("SELECT COUNT(*) FROM tasks WHERE cat_id = ?", arrayOf(id.toString())) { it.getInt(0) }.firstOrNull() ?: 0

    fun logInsert(pkg: String, label: String, title: String, text: String, ts: Long) {
        val v = ContentValues()
        v.put("pkg", pkg)
        v.put("app_label", label)
        v.put("title", title)
        v.put("body", text)
        v.put("ts", ts)
        v.put("read", 0)
        writableDatabase.insert("notif_log", null, v)
    }

    fun logTrim(keep: Int) {
        writableDatabase.execSQL(
            "DELETE FROM notif_log WHERE id NOT IN (SELECT id FROM notif_log ORDER BY ts DESC LIMIT " + keep + ")"
        )
    }

    fun log(): List<Logged> = query(
        "SELECT id, pkg, app_label, title, body, ts, read FROM notif_log ORDER BY ts DESC LIMIT 400"
    ) { c ->
        Logged(
            c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "",
            c.getString(3) ?: "", c.getString(4) ?: "", c.getLong(5), c.getInt(6) != 0
        )
    }

    fun logCount(): Int = query("SELECT COUNT(*) FROM notif_log") { it.getInt(0) }.firstOrNull() ?: 0

    fun logUnread(): Int = query("SELECT COUNT(*) FROM notif_log WHERE read = 0") { it.getInt(0) }.firstOrNull() ?: 0

    fun logMarkRead(id: Long) {
        writableDatabase.execSQL("UPDATE notif_log SET read = 1 WHERE id = ?", arrayOf<Any>(id))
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
