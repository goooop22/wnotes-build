package com.Wannoous.wmemo

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val AR = Locale("ar", "EG")
private fun loc(): Locale = if (isEn()) Locale.US else AR

/** The context the system date and time pickers are built from: Arabic words, Latin digits,
 *  whatever the phone's own locale does. */
fun pickerContext(ctx: android.content.Context): android.content.Context {
    val tag = if (isEn()) "en" else "ar-EG-u-nu-latn"
    val cfg = android.content.res.Configuration(ctx.resources.configuration)
    cfg.setLocale(Locale.forLanguageTag(tag))
    return ctx.createConfigurationContext(cfg)
}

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
    val f = SimpleDateFormat("EEEE d MMMM yyyy", loc())
    return western(f.format(Date(millis)))
}

fun fmtDayMonth(millis: Long): String {
    val f = SimpleDateFormat("EEEE d MMMM", loc())
    return western(f.format(Date(millis)))
}

fun fmtDayMonthOnly(millis: Long): String {
    val f = SimpleDateFormat("d MMMM", loc())
    return western(f.format(Date(millis)))
}

fun fmtDateShort(millis: Long): String {
    val f = SimpleDateFormat("d MMMM yyyy", loc())
    return western(f.format(Date(millis)))
}

fun fmtWeekday(millis: Long): String {
    val f = SimpleDateFormat("EEEE", loc())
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
    return fmtClock(millis) + (if (pm) s(" مساءً", " PM") else s(" صباحاً", " AM"))
}

fun fmtDayLabel(millis: Long): String {
    val now = System.currentTimeMillis()
    return when {
        sameDay(millis, now) -> s("اليوم", "Today")
        sameDay(millis, now + 86400000L) -> s("غداً", "Tomorrow")
        sameDay(millis, now - 86400000L) -> s("أمس", "Yesterday")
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
val WEEK_NAME_EN = mapOf(
    6 to "Saturday", 7 to "Sunday", 1 to "Monday", 2 to "Tuesday",
    3 to "Wednesday", 4 to "Thursday", 5 to "Friday"
)

fun weekName(d: Int): String = if (isEn()) WEEK_NAME_EN[d] ?: "" else WEEK_NAME[d] ?: ""
val WEEK_SHORT = mapOf(
    6 to "سبت", 7 to "أحد", 1 to "اثنين", 2 to "ثلاثاء",
    3 to "أربعاء", 4 to "خميس", 5 to "جمعة"
)
val WEEK_SHORT_EN = mapOf(
    6 to "Sat", 7 to "Sun", 1 to "Mon", 2 to "Tue",
    3 to "Wed", 4 to "Thu", 5 to "Fri"
)

fun weekShort(d: Int): String = if (isEn()) WEEK_SHORT_EN[d] ?: "" else WEEK_SHORT[d] ?: ""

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

fun isRepeating(r: String): Boolean =
    r == "daily" || r == "weekly" || r.startsWith("monthly") || r.startsWith("yearly") ||
        parseRepeatDays(r).isNotEmpty()

// شهري and سنوي carry the day he picked: monthly:15 , yearly:3-15 (month-day).
fun monthlyDayOf(r: String): Int = r.removePrefix("monthly:").toIntOrNull() ?: 1
fun yearlyMonthOf(r: String): Int = r.removePrefix("yearly:").substringBefore("-").toIntOrNull() ?: 1
fun yearlyDayOf(r: String): Int =
    r.removePrefix("yearly:").substringAfter("-", "1").toIntOrNull() ?: 1

fun monthlyRepeat(day: Int): String = "monthly:" + day
fun yearlyRepeat(month: Int, day: Int): String = "yearly:" + month + "-" + day

fun fmtMonthName(month: Int): String {
    val c = cal(System.currentTimeMillis())
    c.set(Calendar.DAY_OF_MONTH, 1)
    c.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
    return western(SimpleDateFormat("MMMM", loc()).format(Date(c.timeInMillis)))
}

// A day that does not exist in a month falls back to that month's last day, and the
// chosen day comes back in the months that have it.
fun nextOnDayOfMonth(from: Long, day: Int): Long {
    val c = cal(from)
    c.set(Calendar.DAY_OF_MONTH, 1)
    var i = 0
    while (i < 40) {
        val cand = cal(c.timeInMillis)
        cand.set(Calendar.DAY_OF_MONTH, minOf(day, c.getActualMaximum(Calendar.DAY_OF_MONTH)))
        if (cand.timeInMillis >= from) return cand.timeInMillis
        c.add(Calendar.MONTH, 1)
        i++
    }
    return from
}

fun nextOnMonthDay(from: Long, month: Int, day: Int): Long {
    val c = cal(from)
    c.set(Calendar.DAY_OF_MONTH, 1)
    c.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
    var i = 0
    while (i < 9) {
        val cand = cal(c.timeInMillis)
        cand.set(Calendar.DAY_OF_MONTH, minOf(day, c.getActualMaximum(Calendar.DAY_OF_MONTH)))
        if (cand.timeInMillis >= from) return cand.timeInMillis
        c.add(Calendar.YEAR, 1)
        i++
    }
    return from
}

fun repeatLabel(r: String): String = when {
    r == "daily" -> s("كل يوم", "Every day")
    r == "weekly" -> s("كل أسبوع", "Every week")
    r.startsWith("monthly") -> s("كل شهر يوم ", "Every month on day ") + monthlyDayOf(r)
    r.startsWith("yearly") ->
        s("كل سنة يوم ", "Every year on day ") + yearlyDayOf(r) + " " + fmtMonthName(yearlyMonthOf(r))
    repeatIsDays(r) -> {
        val d = parseRepeatDays(r)
        when {
            d.isEmpty() -> s("مرة واحدة", "Once")
            d.size == 7 -> s("كل يوم", "Every day")
            else -> WEEK_ORDER.filter { d.contains(it) }.joinToString(s("، ", ", ")) { weekShort(it) }
        }
    }
    else -> s("مرة واحدة", "Once")
}

/**
 * A task that repeats on chosen weekdays belongs on one of those days, never on a day he did
 * not pick. This pulls the task onto the first chosen day at or after max(its date, today),
 * keeping its clock time, so a Sunday-and-Thursday task can never sit on a Friday.
 */
fun alignRepeatDays(t: Task): Task {
    if (!repeatIsDays(t.repeat)) return t
    val days = parseRepeatDays(t.repeat)
    if (days.isEmpty()) return t
    val todayStart = dayStart(System.currentTimeMillis())
    val floor = maxOf(t.dueAt, todayStart)
    val src = cal(t.dueAt)
    val h = src.get(Calendar.HOUR_OF_DAY)
    val m = src.get(Calendar.MINUTE)
    for (i in 0..14) {
        val d = cal(floor)
        d.add(Calendar.DAY_OF_MONTH, i)
        d.set(Calendar.HOUR_OF_DAY, h)
        d.set(Calendar.MINUTE, m)
        d.set(Calendar.SECOND, 0)
        d.set(Calendar.MILLISECOND, 0)
        if (d.timeInMillis < floor) continue
        if (!days.contains(isoWeekday(d.get(Calendar.DAY_OF_WEEK)))) continue
        return if (d.timeInMillis == t.dueAt) t else t.copy(dueAt = d.timeInMillis, done = false)
    }
    return t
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
