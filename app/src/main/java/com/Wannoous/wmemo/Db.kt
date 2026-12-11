package com.Wannoous.wmemo

import android.content.ContentValues
import android.content.Context
import java.util.Calendar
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
    val read: Boolean = false,
    val pinTs: Long = 0L
)

class Db(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "wnotes.db", null, 2) {

    companion object {
        // ready categories: name and colour, in the order they appear
        val CAT_NAMES = listOf(
            s("شغل", "Work"), s("شخصي", "Personal"), s("دراسة", "Study"), s("فلوس", "Money"), s("صحة", "Health"),
            s("بيت", "Home"), s("مكالمات", "Calls"), s("عائلة", "Family"), s("مشاوير", "Errands")
        )
        val CAT_COLORS = listOf(
            0xFF2F5BE0.toInt(), 0xFF12A150.toInt(), 0xFFE0A11B.toInt(),
            0xFF0B7A5B.toInt(), 0xFFD6336C.toInt(), 0xFF7C5CE0.toInt(),
            0xFF0E7490.toInt(), 0xFFB45309.toInt(), 0xFF5B6472.toInt()
        )
    }

    private fun catNames(db: SQLiteDatabase): Set<String> {
        val out = HashSet<String>()
        val c = db.rawQuery("SELECT name FROM cats", null)
        try {
            while (c.moveToNext()) out.add(c.getString(0) ?: "")
        } finally {
            c.close()
        }
        return out
    }

    private fun seedCats(db: SQLiteDatabase) {
        val have = catNames(db)
        var sort = have.size
        for (i in CAT_NAMES.indices) {
            if (have.contains(CAT_NAMES[i])) continue
            val v = ContentValues()
            v.put("name", CAT_NAMES[i])
            v.put("color", CAT_COLORS[i])
            v.put("sort", sort)
            db.insert("cats", null, v)
            sort++
        }
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS task_done (" +
                "task_id INTEGER NOT NULL, occ_at INTEGER NOT NULL, PRIMARY KEY(task_id, occ_at))"
        )
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, due_at INTEGER, " +
                "repeat TEXT, cat_id INTEGER, pre_min INTEGER, alarm INTEGER, done INTEGER, created_at INTEGER)"
        )
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, body TEXT, pinned INTEGER, updated_at INTEGER)")
        db.execSQL("CREATE TABLE cats(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, color INTEGER, sort INTEGER)")
        seedCats(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // version 2 adds the newer ready categories once; anything already there,
        // including categories the user deleted or renamed, is left alone
        if (oldVersion < 2) seedCats(db)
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

    fun tasks(): List<Task> = query("SELECT " + taskCols + " FROM tasks ORDER BY done ASC, id ASC") { taskOf(it) }

    fun task(id: Long): Task? =
        query("SELECT " + taskCols + " FROM tasks WHERE id = ?", arrayOf(id.toString())) { taskOf(it) }.firstOrNull()

    fun saveTask(t0: Task): Long {
        // A weekday-repeating task is only ever saved on one of its own days.
        val t = alignRepeatDays(t0)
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

    // Puts a deleted task back exactly as it was, keeping its id so the reminder and any
    // repeating series it belongs to carry on instead of starting over.
    fun restoreTask(t: Task): Long {
        val v = ContentValues()
        v.put("id", t.id)
        v.put("title", t.title)
        v.put("due_at", t.dueAt)
        v.put("repeat", t.repeat)
        v.put("cat_id", t.catId)
        v.put("pre_min", t.preMin)
        v.put("alarm", if (t.alarm) 1 else 0)
        v.put("done", if (t.done) 1 else 0)
        v.put("created_at", System.currentTimeMillis())
        return writableDatabase.insertWithOnConflict("tasks", null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteTask(id: Long) {
        writableDatabase.delete("tasks", "id = ?", arrayOf(id.toString()))
    }

    // A repeating task is done occurrence by occurrence: the row for this Thursday is
    // ticked, and next Thursday comes back open on its own.
    fun occDone(taskId: Long, occAt: Long): Boolean = query(
        "SELECT 1 FROM task_done WHERE task_id = ? AND occ_at = ?",
        arrayOf(taskId.toString(), occAt.toString())
    ) { 1 }.isNotEmpty()

    fun setOccDone(taskId: Long, occAt: Long, done: Boolean) {
        if (done) {
            writableDatabase.execSQL(
                "INSERT OR IGNORE INTO task_done (task_id, occ_at) VALUES (?, ?)",
                arrayOf<Any>(taskId, occAt)
            )
        } else {
            writableDatabase.delete("task_done", "task_id = ? AND occ_at = ?", arrayOf(taskId.toString(), occAt.toString()))
        }
    }

    // Occurrences that belong to a day already gone move on to the next one, so a
    // repeating task never sits on a stale date and its new occurrence starts open.
    fun rollForward(): List<Task> {
        val start = dayStart(System.currentTimeMillis())
        val moved = mutableListOf<Task>()
        for (t in tasks()) {
            if (!isRepeating(t.repeat)) continue
            if (repeatIsDays(t.repeat)) {
                val aligned = alignRepeatDays(t)
                if (aligned.dueAt != t.dueAt) {
                    saveTask(aligned)
                    moved += aligned
                }
                continue
            }
            if (t.dueAt >= start) continue
            var cur = t
            var guard = 0
            while (cur.dueAt < start && guard < 400) {
                cur = advance(cur)
                guard++
            }
            if (cur.dueAt != t.dueAt) {
                saveTask(cur)
                moved += cur
            }
        }
        return moved
    }

    fun setDone(id: Long, done: Boolean) {
        writableDatabase.execSQL("UPDATE tasks SET done = ? WHERE id = ?", arrayOf<Any>(if (done) 1 else 0, id))
    }

    fun advance(t: Task): Task {
        if (repeatIsDays(t.repeat)) {
            val days = parseRepeatDays(t.repeat)
            return if (days.isEmpty()) t else t.copy(dueAt = nextOnChosenDays(t.dueAt, days), done = false)
        }
        if (t.repeat.startsWith("monthly")) {
            val day = monthlyDayOf(t.repeat)
            val c = cal(t.dueAt)
            c.set(Calendar.DAY_OF_MONTH, 1)
            c.add(Calendar.MONTH, 1)
            c.set(Calendar.DAY_OF_MONTH, minOf(day, c.getActualMaximum(Calendar.DAY_OF_MONTH)))
            return t.copy(dueAt = c.timeInMillis, done = false)
        }
        if (t.repeat.startsWith("yearly")) {
            val m = yearlyMonthOf(t.repeat)
            val d = yearlyDayOf(t.repeat)
            val c = cal(t.dueAt)
            c.set(Calendar.DAY_OF_MONTH, 1)
            c.set(Calendar.MONTH, (m - 1).coerceIn(0, 11))
            c.add(Calendar.YEAR, 1)
            c.set(Calendar.DAY_OF_MONTH, minOf(d, c.getActualMaximum(Calendar.DAY_OF_MONTH)))
            return t.copy(dueAt = c.timeInMillis, done = false)
        }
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

    fun reorderCats(ids: List<Long>) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            ids.forEachIndexed { i, id ->
                d.execSQL("UPDATE cats SET sort = ? WHERE id = ?", arrayOf<Any>(i, id))
            }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
    }

    fun deleteCat(id: Long) {
        writableDatabase.delete("cats", "id = ?", arrayOf(id.toString()))
        writableDatabase.execSQL("UPDATE tasks SET cat_id = 0 WHERE cat_id = ?", arrayOf<Any>(id))
    }

    fun catTaskCount(id: Long): Int =
        query("SELECT COUNT(*) FROM tasks WHERE cat_id = ?", arrayOf(id.toString())) { it.getInt(0) }.firstOrNull() ?: 0

}
