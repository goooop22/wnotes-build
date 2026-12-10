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

fun fmtDayMonth(millis: Long): String {
    val f = SimpleDateFormat("EEEE d MMMM", AR)
    return western(f.format(Date(millis)))
}

fun fmtDayMonthOnly(millis: Long): String {
    val f = SimpleDateFormat("d MMMM", AR)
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


// Arabic-aware search helpers: strip diacritics and tatweel, unify the letter
// forms people type (alef variants, ya/alef maqsura, ta marbuta), lower-case
// Latin, then require every token of the query to appear in the text.
fun normAr(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) {
        when (ch) {
            '\u064B', '\u064C', '\u064D', '\u064E', '\u064F', '\u0650',
            '\u0651', '\u0652', '\u0653', '\u0654', '\u0655', '\u0640' -> {}
            '\u0623', '\u0625', '\u0622', '\u0671' -> sb.append('\u0627')
            '\u0649' -> sb.append('\u064A')
            '\u0629' -> sb.append('\u0647')
            '\u0624' -> sb.append('\u0648')
            '\u0626' -> sb.append('\u064A')
            else -> sb.append(ch)
        }
    }
    return sb.toString().lowercase().trim()
}

fun queryTokens(q: String): List<String> =
    normAr(q).split(' ', '\u00A0', '\n', '\t').filter { it.isNotBlank() }

fun matchesAll(haystackNormalised: String, tokens: List<String>): Boolean {
    if (tokens.isEmpty()) return true
    for (t in tokens) if (!haystackNormalised.contains(t)) return false
    return true
}


// ---- repeat on chosen weekdays (ISO: 1 = Monday ... 7 = Sunday) ----
val WEEK_ORDER = listOf(6, 7, 1, 2, 3, 4, 5) // السبت first
val WEEK_NAME = mapOf(
    6 to "السبت", 7 to "الأحد", 1 to "الاثنين", 2 to "الثلاثاء",
    3 to "الأربعاء", 4 to "الخميس", 5 to "الجمعة"
)
val WEEK_SHORT = mapOf(
    6 to "سبت", 7 to "أحد", 1 to "اثنين", 2 to "ثلاثاء",
    3 to "أربعاء", 4 to "خميس", 5 to "جمعة"
)

fun isoWeekday(calendarDay: Int): Int = when (calendarDay) {
    Calendar.MONDAY -> 1
    Calendar.TUESDAY -> 2
    Calendar.WEDNESDAY -> 3
    Calendar.THURSDAY -> 4
    Calendar.FRIDAY -> 5
    Calendar.SATURDAY -> 6
    else -> 7
}

fun repeatIsDays(r: String): Boolean = r.startsWith("days:")

fun parseRepeatDays(r: String): Set<Int> =
    if (!repeatIsDays(r)) emptySet()
    else r.removePrefix("days:").split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSet()

fun encodeRepeatDays(days: Set<Int>): String = "days:" + days.sorted().joinToString(",")

fun isRepeating(r: String): Boolean = r == "daily" || r == "weekly" || parseRepeatDays(r).isNotEmpty()

fun repeatLabel(r: String): String = when {
    r == "daily" -> "كل يوم"
    r == "weekly" -> "كل أسبوع"
    repeatIsDays(r) -> {
        val d = parseRepeatDays(r)
        when {
            d.isEmpty() -> "مرة واحدة"
            d.size == 7 -> "كل يوم"
            else -> WEEK_ORDER.filter { d.contains(it) }.joinToString("، ") { WEEK_SHORT[it] ?: "" }
        }
    }
    else -> "مرة واحدة"
}

/** Next occurrence at the same time of day on one of the chosen weekdays. */
fun nextOnChosenDays(dueAt: Long, days: Set<Int>): Long {
    if (days.isEmpty()) return dueAt
    val c = cal(dueAt)
    val h = c.get(Calendar.HOUR_OF_DAY)
    val m = c.get(Calendar.MINUTE)
    for (i in 1..7) {
        c.add(Calendar.DAY_OF_MONTH, 1)
        if (days.contains(isoWeekday(c.get(Calendar.DAY_OF_WEEK)))) {
            c.set(Calendar.HOUR_OF_DAY, h)
            c.set(Calendar.MINUTE, m)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            return c.timeInMillis
        }
    }
    return dueAt + 7 * 86400000L
}
