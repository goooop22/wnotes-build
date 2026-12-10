package com.Wannoous.wnotes

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val AR = Locale("ar", "EG")

fun western(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) {
        val i = "٠١٢٣٤٥٦٧٨٩".indexOf(ch)
        if (i >= 0) sb.append(i) else sb.append(ch)
    }
    return sb.toString()
}

fun cal(millis: Long): Calendar = Calendar.getInstance().apply { timeInMillis = millis }

fun dayStart(millis: Long): Long {
    val c = cal(millis)
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun sameDay(a: Long, b: Long): Boolean = dayStart(a) == dayStart(b)

fun fmtDate(millis: Long): String {
    val f = SimpleDateFormat("EEEE d MMMM yyyy", AR)
    return western(f.format(Date(millis)))
}

fun fmtDateShort(millis: Long): String {
    val f = SimpleDateFormat("d MMMM yyyy", AR)
    return western(f.format(Date(millis)))
}

fun fmtWeekday(millis: Long): String {
    val f = SimpleDateFormat("EEEE", AR)
    return western(f.format(Date(millis)))
}

fun fmtClock(millis: Long): String {
    val c = cal(millis)
    val h = c.get(Calendar.HOUR)
    val hh = if (h == 0) 12 else h
    val m = c.get(Calendar.MINUTE)
    return String.format(Locale.US, "%02d:%02d", hh, m)
}

fun fmtTime(millis: Long): String {
    val c = cal(millis)
    val pm = c.get(Calendar.AM_PM) == Calendar.PM
    return fmtClock(millis) + (if (pm) " مساءً" else " صباحاً")
}

fun fmtDayLabel(millis: Long): String {
    val now = System.currentTimeMillis()
    return when {
        sameDay(millis, now) -> "اليوم"
        sameDay(millis, now + 86400000L) -> "غداً"
        sameDay(millis, now - 86400000L) -> "أمس"
        else -> fmtDate(millis)
    }
}

fun fmtWhen(t: Task): String {
    val now = System.currentTimeMillis()
    return if (sameDay(t.dueAt, now)) fmtClock(t.dueAt) else fmtDayLabel(t.dueAt) + " · " + fmtClock(t.dueAt)
}

fun combine(dateMillis: Long, hour: Int, minute: Int): Long {
    val c = cal(dateMillis)
    c.set(Calendar.HOUR_OF_DAY, hour)
    c.set(Calendar.MINUTE, minute)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun setDate(millis: Long, year: Int, month: Int, day: Int): Long {
    val c = cal(millis)
    c.set(Calendar.YEAR, year)
    c.set(Calendar.MONTH, month)
    c.set(Calendar.DAY_OF_MONTH, day)
    return c.timeInMillis
}

fun setTime(millis: Long, hour: Int, minute: Int): Long {
    val c = cal(millis)
    c.set(Calendar.HOUR_OF_DAY, hour)
    c.set(Calendar.MINUTE, minute)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun addDays(millis: Long, days: Int): Long = millis + days * 86400000L
