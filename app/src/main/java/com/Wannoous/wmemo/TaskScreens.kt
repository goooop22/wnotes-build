package com.Wannoous.wmemo

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import java.util.Calendar
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.5.sp, color = Grey2, maxLines = 1)
        Text(
            value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}

@Composable
private fun DatePickButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Card,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(9.dp))
            Text(text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TaskEditScreen(db: Db, id: Long, ver: Int, onBack: () -> Unit, onSaved: () -> Unit, nav: (Dest) -> Unit) {
    val ctx = LocalContext.current
    val existing = remember(id) { if (id == 0L) null else db.task(id) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var due by remember { mutableLongStateOf(existing?.dueAt ?: System.currentTimeMillis()) }
    var repeat by remember {
        mutableStateOf(if (repeatIsDays(existing?.repeat ?: "none")) "days" else existing?.repeat ?: "none")
    }
    var repDays by remember { mutableStateOf(parseRepeatDays(existing?.repeat ?: "")) }
    var catId by remember { mutableLongStateOf(existing?.catId ?: 0L) }
    var preMin by remember { mutableIntStateOf(existing?.preMin ?: 0) }
    var alarm by remember { mutableStateOf(existing?.alarm ?: true) }
    var catsVer by remember { mutableIntStateOf(0) }
    val cats = remember(catsVer) { db.cats() }
    val chipRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(catId, catsVer) {
        if (catId != 0L) {
            try { chipRequester.bringIntoView() } catch (e: Exception) { }
        }
    }
    var newCat by remember { mutableStateOf(false) }
    var catName by remember { mutableStateOf("") }
    var catColor by remember { mutableIntStateOf(swatches[0]) }
    var askPerm by remember { mutableStateOf(false) }
    val ready = remember { readiness(ctx) }

    val save = {
        if (title.isNotBlank()) {
            val t = Task(
                id = existing?.id ?: 0L,
                title = title.trim(),
                dueAt = due,
                repeat = if (repeat == "days") {
                    if (repDays.isEmpty()) "none" else encodeRepeatDays(repDays)
                } else repeat,
                catId = catId,
                preMin = preMin,
                alarm = if (ready.notifications) true else alarm,
                done = existing?.done ?: false
            )
            val newId = db.saveTask(t)
            val stored = db.task(newId)
            if (stored != null) Alarms.schedule(ctx, stored)
            WidgetProvider.refreshAll(ctx)
            if (alarm && !readiness(ctx).ok) {
                askPerm = true
            } else {
                onSaved()
            }
        }
    }

    if (askPerm) {
        val ready = readiness(ctx)
        AlertDialog(
            onDismissRequest = { askPerm = false; onSaved() },
            confirmButton = {
                TextButton(onClick = {
                    askPerm = false
                    openFix(ctx, ready)
                    onSaved()
                }) { Text(s("السماح", "Allow"), color = Blue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { askPerm = false; onSaved() }) { Text(s("لاحقاً", "Later"), color = Grey) }
            },
            title = { DlgTitle(s("التنبيه غير مضمون في وقته", "The reminder is not guaranteed on time")) },
            text = {
                Text(
                    s("حُفظت المهمة، لكن التنبيه قد يتأخر: ", "The task was saved, but the reminder may be late: ") + ready.issues().joinToString(s("، ", ", ")) + s(". يمكنك السماح الآن.", ". You can allow it now."),
                    fontSize = 13.sp,
                    color = Grey,
                    lineHeight = 21.sp
                )
            }
        )
    }

    if (newCat) {
        AlertDialog(
            onDismissRequest = { newCat = false },
            confirmButton = {
                TextButton(onClick = {
                    val nm = catName.trim()
                    if (nm.isNotEmpty()) {
                        val newId = db.saveCat(Cat(0L, nm, catColor, cats.size))
                        catsVer++
                        catId = newId
                    }
                    newCat = false
                }) { Text(s("إضافة", "Add"), color = Blue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { newCat = false }) { Text(s("إلغاء", "Cancel"), color = Grey) }
            },
            title = { DlgTitle(s("تصنيف جديد", "New category")) },
            text = {
                Column {
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        placeholder = { Text(s("اسم التصنيف", "Category name"), fontSize = 13.sp, color = Grey2) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        swatches.forEach { c ->
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .background(Color(c), CircleShape)
                                    .clickable { catColor = c },
                                contentAlignment = Alignment.Center
                            ) {
                                if (catColor == c) {
                                    Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        )
    }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(if (existing == null) s("مهمة جديدة", "New task") else s("تعديل المهمة", "Edit the task"), onBack) {
            TextButton(onClick = { save() }) {
                Text(s("حفظ", "Save"), color = Blue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            FieldLabel(s("العنوان", "Title"))
            Surface(shape = RoundedCornerShape(16.dp), color = Card, shadowElevation = 1.dp) {
                androidx.compose.foundation.text.BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = Cairo, fontSize = 14.5.sp, color = Ink,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(s("اكتب عنوان المهمة", "Write the task title"), color = Grey2, fontSize = 14.sp)
                        }
                        inner()
                    }
                )
            }

            FieldLabel(s("التاريخ", "Date"))
            DatePickButton(fmtDate(due), Icons.Filled.Event) {
                val c = cal(due)
                DatePickerDialog(
                    ctx,
                    { _, y, m, d -> due = setDate(due, y, m, d) },
                    c.get(Calendar.YEAR),
                    c.get(Calendar.MONTH),
                    c.get(Calendar.DAY_OF_MONTH)
                ).show()
            }

            FieldLabel(s("الوقت", "Time"))
            DatePickButton(fmtTime(due), Icons.Filled.Schedule) {
                val c = cal(due)
                TimePickerDialog(
                    ctx,
                    { _, h, m -> due = setTime(due, h, m) },
                    c.get(Calendar.HOUR_OF_DAY),
                    c.get(Calendar.MINUTE),
                    false
                ).show()
            }

            FieldLabel(s("التكرار", "Repeat"))
            SegRow(
                listOf(s("مرة واحدة", "Once"), s("يومي", "Daily"), s("أسبوعي", "Weekly"), s("أيام محددة", "Chosen days")),
                when (repeat) {
                    "daily" -> 1
                    "weekly" -> 2
                    "days" -> 3
                    else -> 0
                }
            ) { i ->
                repeat = when (i) {
                    1 -> "daily"
                    2 -> "weekly"
                    3 -> "days"
                    else -> "none"
                }
            }
            val repDaysLabel = WEEK_ORDER.filter { repDays.contains(it) }
                .joinToString(s(" و", " and ")) { weekName(it) }
            val dueWeekday = isoWeekday(cal(due).get(Calendar.DAY_OF_WEEK))
            val firstOcc = if (repeat == "days" && repDays.isNotEmpty() && !repDays.contains(dueWeekday))
                nextOnChosenDays(due, repDays) else due
            val modeName = when {
                repeat == "daily" -> s("كل يوم", "Every day")
                repeat == "weekly" -> s("كل ", "Every ") + fmtWeekday(due)
                repeat == "days" -> if (repDays.isEmpty()) s("مرة واحدة", "Once") else repDaysLabel
                else -> s("مرة واحدة", "Once")
            }
            val modeNote = when {
                repeat == "daily" -> s("كل يوم بداية من ", "Every day starting ") + fmtDayMonth(due) + "."
                repeat == "weekly" -> s("كل ", "Every ") + fmtWeekday(due) + s(" بداية من ", " starting ") + fmtDayMonthOnly(due) + "."
                repeat == "days" -> s("تتكرر المهمة في الأيام المختارة، وإن لم تختر أي يوم فهي مرة واحدة.", "The task repeats on the chosen days; if you pick none, it happens once.")
                else -> s("مرة واحدة: ", "Once: ") + fmtDayMonth(due) + s("، ولا تتكرر.", ", and does not repeat.")
            }
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(16.dp), color = Card, shadowElevation = 1.dp) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    DetailRow(s("البداية", "Start"), if (due > 0L) fmtDate(due) else s("لم يُحدَّد بعد", "Not set yet"))
                    Spacer(Modifier.height(7.dp))
                    DetailRow(s("الوقت", "Time"), if (due > 0L) fmtTime(due) else s("لم يُحدَّد بعد", "Not set yet"))
                    Spacer(Modifier.height(7.dp))
                    DetailRow(s("التكرار", "Repeat"), modeName)
                    Spacer(Modifier.height(11.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .background(Blue.copy(alpha = 0.10f), RoundedCornerShape(11.dp))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            if (due > 0L) s("أول تنبيه: ", "First reminder: ") + fmtDayMonth(firstOcc) + s("، ", ", ") + fmtTime(firstOcc)
                            else s("أول تنبيه: لم يُحدَّد تاريخ بعد", "First reminder: no date set yet"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Blue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = if (repeat == "days") Alignment.TopStart else Alignment.CenterStart
                    ) {
                        if (repeat == "days") {
                            Column(Modifier.fillMaxWidth()) {
                                WEEK_ORDER.chunked(4).forEachIndexed { ri, rowDays ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(top = if (ri == 0) 0.dp else 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        rowDays.forEach { d ->
                                            val on = repDays.contains(d)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp)
                                                    .background(
                                                        if (on) Blue else Card2,
                                                        RoundedCornerShape(50)
                                                    )
                                                    .clickable {
                                                        repDays = if (on) repDays - d else repDays + d
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    weekName(d),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (on) Color.White else ChipInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        repeat(4 - rowDays.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                                Text(
                                    modeNote,
                                    fontSize = 11.5.sp,
                                    color = Grey2,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp)
                                )
                            }
                        } else {
                            Text(
                                modeNote,
                                fontSize = 11.5.sp,
                                color = Grey2,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }

            FieldLabel(s("التصنيف", "Category"))
            Surface(shape = RoundedCornerShape(16.dp), color = Card, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    cats.forEach { c ->
                        val on = c.id == catId
                        Box(
                            modifier = Modifier
                                .then(if (on) Modifier.bringIntoViewRequester(chipRequester) else Modifier)
                                .height(32.dp)
                                .background(
                                    if (on) Color(c.color) else Color.Transparent,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { catId = if (on) 0L else c.id }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                c.name,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (on) Color.White else ChipInk,
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .border(1.dp, Line, RoundedCornerShape(10.dp))
                            .clickable {
                                catName = ""
                                catColor = swatches[0]
                                newCat = true
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = Blue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                s("تصنيف جديد", "New category"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Blue,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            FieldLabel(s("تذكير مبكر", "Early reminder"))
            SegRow(listOf(s("بدون", "None"), s("قبل 5 دقائق", "5 minutes before"), s("قبل 30 دقيقة", "30 minutes before")), when (preMin) {
                5 -> 1
                30 -> 2
                else -> 0
            }) { i ->
                preMin = when (i) {
                    1 -> 5
                    2 -> 30
                    else -> 0
                }
            }

            if (!ready.notifications) {
                Spacer(Modifier.height(10.dp))
                SettingRow(
                    Icons.Filled.NotificationsActive,
                    s("تنبيه في الموعد", "Reminder on time"),
                    s("يصل حتى لو كان التطبيق مغلقاً", "arrives even if the app is closed"),
                    tint = Amber
                ) {
                    Switch(checked = alarm, onCheckedChange = { alarm = it })
                }
                Text(
                    readinessText(ready),
                    fontSize = 11.5.sp,
                    color = WarnIcon,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp)
                )
                Text(
                    s("إصلاح الصلاحيات", "Fix permissions"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .padding(start = 6.dp, top = 4.dp)
                        .clickable { nav(Dest.Settings) }
                )
            }

            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(Blue, RoundedCornerShape(16.dp))
                    .clickable { save() },
                contentAlignment = Alignment.Center
            ) {
                Text(s("حفظ المهمة", "Save the task"), color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
fun TaskDetailScreen(
    db: Db,
    id: Long,
    ver: Int,
    onBack: () -> Unit,
    onChange: () -> Unit,
    nav: (Dest) -> Unit
) {
    val ctx = LocalContext.current
    val task = remember(ver, id) { db.task(id) }
    if (task == null) {
        androidx.compose.runtime.LaunchedEffect(id) { onBack() }
        return
    }
    val cats = remember(ver) { db.cats() }
    val cat = cats.firstOrNull { it.id == task.catId }
    var showDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("المهمة", "Task"), onBack) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { nav(Dest.TaskEdit(id)) }) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = Blue, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(s("تعديل", "Edit"), color = Blue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                task.title,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Ink,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
            Row(Modifier.padding(start = 4.dp, top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    repeatLabel(task.repeat),
                    fontSize = 12.5.sp,
                    color = Grey,
                    fontWeight = FontWeight.SemiBold
                )
                if (cat != null) {
                    Spacer(Modifier.width(8.dp))
                    CatChip(cat)
                }
            }

            FieldLabel(s("التاريخ", "Date"))
            DatePickButton(fmtDate(task.dueAt), Icons.Filled.Event) {
                val c = cal(task.dueAt)
                DatePickerDialog(
                    ctx,
                    { _, y, m, d ->
                        val t = task.copy(dueAt = setDate(task.dueAt, y, m, d))
                        db.saveTask(t)
                        Alarms.schedule(ctx, t)
                        WidgetProvider.refreshAll(ctx)
                        onChange()
                    },
                    c.get(Calendar.YEAR),
                    c.get(Calendar.MONTH),
                    c.get(Calendar.DAY_OF_MONTH)
                ).show()
            }

            FieldLabel(s("تغيير سريع للتاريخ", "Quick date change"))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                QuickDate(s("اليوم", "Today"), Icons.Filled.Today, Modifier.weight(1f)) {
                    val t = task.copy(dueAt = setDate(task.dueAt, cal(System.currentTimeMillis()).get(Calendar.YEAR),
                        cal(System.currentTimeMillis()).get(Calendar.MONTH),
                        cal(System.currentTimeMillis()).get(Calendar.DAY_OF_MONTH)))
                    db.saveTask(t)
                    Alarms.schedule(ctx, t)
                    WidgetProvider.refreshAll(ctx)
                    onChange()
                }
                QuickDate(s("غداً", "Tomorrow"), Icons.Filled.Event, Modifier.weight(1f)) {
                    val tomorrow = addDays(System.currentTimeMillis(), 1)
                    val t = task.copy(dueAt = setDate(task.dueAt, cal(tomorrow).get(Calendar.YEAR),
                        cal(tomorrow).get(Calendar.MONTH), cal(tomorrow).get(Calendar.DAY_OF_MONTH)))
                    db.saveTask(t)
                    Alarms.schedule(ctx, t)
                    WidgetProvider.refreshAll(ctx)
                    onChange()
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                QuickDate(s("الأسبوع القادم", "Next week"), Icons.Filled.Event, Modifier.weight(1f)) {
                    val next = addDays(System.currentTimeMillis(), 7)
                    val t = task.copy(dueAt = setDate(task.dueAt, cal(next).get(Calendar.YEAR),
                        cal(next).get(Calendar.MONTH), cal(next).get(Calendar.DAY_OF_MONTH)))
                    db.saveTask(t)
                    Alarms.schedule(ctx, t)
                    WidgetProvider.refreshAll(ctx)
                    onChange()
                }
                QuickDate(s("تاريخ آخر", "Another date"), Icons.Filled.Edit, Modifier.weight(1f)) {
                    val c = cal(task.dueAt)
                    DatePickerDialog(
                        ctx,
                        { _, y, m, d ->
                            val t = task.copy(dueAt = setDate(task.dueAt, y, m, d))
                            db.saveTask(t)
                            Alarms.schedule(ctx, t)
                            WidgetProvider.refreshAll(ctx)
                            onChange()
                        },
                        c.get(Calendar.YEAR),
                        c.get(Calendar.MONTH),
                        c.get(Calendar.DAY_OF_MONTH)
                    ).show()
                }
            }

            FieldLabel(s("الوقت", "Time"))
            DatePickButton(fmtTime(task.dueAt), Icons.Filled.Schedule) {
                val c = cal(task.dueAt)
                TimePickerDialog(
                    ctx,
                    { _, h, m ->
                        val t = task.copy(dueAt = setTime(task.dueAt, h, m))
                        db.saveTask(t)
                        Alarms.schedule(ctx, t)
                        WidgetProvider.refreshAll(ctx)
                        onChange()
                    },
                    c.get(Calendar.HOUR_OF_DAY),
                    c.get(Calendar.MINUTE),
                    false
                ).show()
            }

            FieldLabel(s("تذكير مبكر", "Early reminder"))
            SegRow(listOf(s("بدون", "None"), s("قبل 5 دقائق", "5 minutes before"), s("قبل 30 دقيقة", "30 minutes before")), when (task.preMin) {
                5 -> 1
                30 -> 2
                else -> 0
            }) { i ->
                val m = when (i) {
                    1 -> 5
                    2 -> 30
                    else -> 0
                }
                val t = task.copy(preMin = m)
                db.saveTask(t)
                Alarms.schedule(ctx, t)
                onChange()
            }

            FieldLabel(s("التصنيف", "Category"))
            Surface(shape = RoundedCornerShape(16.dp), color = Card, shadowElevation = 1.dp) {
                Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    cats.forEach { c ->
                        val on = c.id == task.catId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .background(if (on) Color(c.color) else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable {
                                    val t = task.copy(catId = if (on) 0L else c.id)
                                    db.saveTask(t)
                                    onChange()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                c.name,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (on) Color.White else ChipInk
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            SettingRow(
                Icons.Filled.NotificationsActive,
                s("تنبيه في الموعد", "Reminder on time"),
                s("يصل حتى لو كان التطبيق مغلقاً", "arrives even if the app is closed"),
                tint = Amber
            ) {
                Switch(checked = task.alarm, onCheckedChange = { v ->
                    val t = task.copy(alarm = v)
                    db.saveTask(t)
                    Alarms.schedule(ctx, t)
                    onChange()
                })
            }
            val ready = readiness(ctx)
            Text(
                readinessText(ready),
                fontSize = 11.5.sp,
                color = if (ready.ok) Green else WarnIcon,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp)
            )
            if (!ready.ok) {
                Text(
                    s("إصلاح الصلاحيات", "Fix permissions"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .padding(start = 6.dp, top = 4.dp)
                        .clickable { nav(Dest.Settings) }
                )
            }

            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(Blue, RoundedCornerShape(16.dp))
                    .clickable {
                        completeTask(ctx, db, task)
                        onChange()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (task.done) s("إرجاع المهمة", "Restore the task") else s("تم إنجاز المهمة", "Task marked done"),
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(RedBg, RoundedCornerShape(14.dp))
                    .clickable { showDelete = true },
                contentAlignment = Alignment.Center
            ) {
                Text(s("حذف المهمة", "Delete the task"), color = RedInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            confirmButton = {
                TextButton(onClick = {
                    Alarms.cancel(ctx, task.id)
                    db.deleteTask(task.id)
                    WidgetProvider.refreshAll(ctx)
                    showDelete = false
                    onChange()
                }) { Text(s("حذف", "Delete"), color = RedInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text(s("إلغاء", "Cancel"), color = Grey) }
            },
            title = { DlgTitle(s("حذف المهمة؟", "Delete the task?")) },
            text = { Text(s("سيتم حذف المهمة وتنبيهها نهائياً.", "The task and its reminder will be deleted for good."), fontSize = 13.sp, color = Grey) }
        )
    }
}

@Composable
private fun QuickDate(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Card,
        shadowElevation = 1.dp,
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Ink2)
        }
    }
}
