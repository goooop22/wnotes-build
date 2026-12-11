package com.Wannoous.wmemo

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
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
    var titleError by remember { mutableStateOf(false) }
    var newCat by remember { mutableStateOf(false) }
    var catName by remember { mutableStateOf("") }
    var catColor by remember { mutableIntStateOf(swatches[0]) }
    var askPerm by remember { mutableStateOf(false) }
    // Re-checked on every resume, so the banner goes the moment he grants the permission
    // instead of waiting for a restart.
    var readyTick by remember { mutableIntStateOf(0) }
    val lifeOwner = LocalLifecycleOwner.current
    DisposableEffect(lifeOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                readyTick++
                // He went and granted it: the dialog has done its job, so the save finishes
                // instead of sitting there waiting for a tap.
                if (askPerm && readiness(ctx).ok) {
                    askPerm = false
                    onSaved()
                }
            }
        }
        lifeOwner.lifecycle.addObserver(obs)
        onDispose { lifeOwner.lifecycle.removeObserver(obs) }
    }
    val ready = remember(readyTick) { readiness(ctx) }

    val save = {
        // An empty title is the one thing he cannot see: the field turns red and says
        // what is missing, in place, and it clears the moment he types.
        titleError = title.isBlank()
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

    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try { titleFocus.requestFocus() } catch (e: Exception) { }
    }

    var daysOpen by remember { mutableStateOf(false) }
    var monthOpen by remember { mutableStateOf(false) }
    var yearOpen by remember { mutableStateOf(false) }
    var pickDay by remember {
        mutableIntStateOf(if (repeat.startsWith("monthly")) monthlyDayOf(repeat) else cal(due).get(Calendar.DAY_OF_MONTH))
    }
    var pickMonth by remember {
        mutableIntStateOf(if (repeat.startsWith("yearly")) yearlyMonthOf(repeat) else cal(due).get(Calendar.MONTH) + 1)
    }
    var pickYearDay by remember {
        mutableIntStateOf(if (repeat.startsWith("yearly")) yearlyDayOf(repeat) else cal(due).get(Calendar.DAY_OF_MONTH))
    }
    val repDaysLabel = WEEK_ORDER.filter { repDays.contains(it) }.joinToString(s(" و", " and ")) { weekName(it) }
    val dueWeekday = isoWeekday(cal(due).get(Calendar.DAY_OF_WEEK))
    val firstOcc = if (repeat == "days" && repDays.isNotEmpty() && !repDays.contains(dueWeekday))
        nextOnChosenDays(due, repDays) else due
    // The repeat is always spelled out, so the control, the words and the alarm agree.
    val at = s(" الساعة ", " at ")
    val repeatWords = when {
        repeat == "daily" -> s("كل يوم", "Every day") + at + fmtTime(due)
        repeat == "weekly" -> s("كل ", "Every ") + fmtWeekday(due) + at + fmtTime(due)
        repeat == "days" ->
            if (repDays.isEmpty()) s("كل ", "Every ") + fmtWeekday(due) + at + fmtTime(due)
            else repDaysLabel + at + fmtTime(due)
        repeat.startsWith("monthly") ->
            s("كل شهر يوم ", "Every month on day ") + monthlyDayOf(repeat) + at + fmtTime(due)
        repeat.startsWith("yearly") ->
            s("كل سنة يوم ", "Every year on day ") + yearlyDayOf(repeat) + " " +
                fmtMonthName(yearlyMonthOf(repeat)) + at + fmtTime(due)
        else -> s("مرة واحدة", "Once")
    }

    // أسبوعي opens a bar at the bottom: he ticks the weekdays and the row above reads them back
    // as he picks, then the bar closes.
    if (daysOpen) {
        // Three shapes of the same picker, so he can choose the one he wants before any of it
        // is final. The chosen shape becomes the only one in the next build.
        val wdStyle = remember { Prefs(ctx).wdStyle }
        val toggleDay: (Int) -> Unit = { d ->
            repDays = if (repDays.contains(d)) repDays - d else repDays + d
            repeat = if (repDays.isEmpty()) "weekly" else "days"
        }
        val closeDays: () -> Unit = {
            repeat = if (repDays.isEmpty()) "weekly" else "days"
            daysOpen = false
        }
        val chosen = if (repDays.isEmpty()) s("لم تختر يومًا بعد", "No day picked yet") else repDaysLabel
        when (wdStyle) {
            1 -> BottomSheet(
                title = s("أيام الأسبوع", "Weekdays"),
                onDismiss = { daysOpen = false },
                onDone = closeDays,
                footer = {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            s("إلغاء", "Cancel"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Grey,
                            modifier = Modifier
                                .clickable { daysOpen = false }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        )
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier
                                .width(160.dp)
                                .height(44.dp)
                                .background(Blue, RoundedCornerShape(14.dp))
                                .clickable { closeDays() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(s("تم", "Done"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            ) {
                Text(
                    chosen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (repDays.isEmpty()) Grey2 else Blue,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                WEEK_ORDER.chunked(4).forEach { rowDays ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowDays.forEach { d ->
                            val on = repDays.contains(d)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .background(if (on) Blue else Card2, RoundedCornerShape(50))
                                    .clickable { toggleDay(d) },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (on) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                }
                                Text(
                                    weekName(d),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (on) Color.White else ChipInk,
                                    maxLines = 1
                                )
                            }
                        }
                        repeat(4 - rowDays.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            2 -> BottomSheet(
                title = s("أيام الأسبوع", "Weekdays"),
                onDismiss = { daysOpen = false },
                onDone = closeDays,
                footer = {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .background(Blue, RoundedCornerShape(14.dp))
                                .clickable { closeDays() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(s("تم", "Done"), color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            s("إلغاء", "Cancel"),
                            fontSize = 13.sp,
                            color = Grey,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { daysOpen = false }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            ) {
                Text(
                    chosen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (repDays.isEmpty()) Grey2 else Blue,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                WEEK_ORDER.forEach { d ->
                    val on = repDays.contains(d)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .background(
                                if (on) Blue.copy(alpha = 0.16f) else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { toggleDay(d) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            weekName(d),
                            fontSize = 13.sp,
                            color = if (on) Ink else ChipInk,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (on) Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = Blue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            3 -> BottomSheet(
                title = s("أيام الأسبوع", "Weekdays"),
                onDismiss = { daysOpen = false },
                onDone = closeDays,
                footer = {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(44.dp)
                                .border(1.dp, Blue.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .clickable { daysOpen = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(s("إلغاء", "Cancel"), color = Blue, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(44.dp)
                                .background(Blue, RoundedCornerShape(14.dp))
                                .clickable { closeDays() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(s("تم", "Done"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            ) {
                WEEK_ORDER.chunked(4).forEach { rowDays ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowDays.forEach { d ->
                            val on = repDays.contains(d)
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .background(if (on) Blue else Card2, RoundedCornerShape(14.dp))
                                    .clickable { toggleDay(d) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    weekName(d),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (on) Color.White else ChipInk,
                                    maxLines = 1
                                )
                            }
                        }
                        repeat(4 - rowDays.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            else -> BottomSheet(
                title = s("أيام الأسبوع", "Weekdays"),
                onDismiss = { daysOpen = false },
                onDone = closeDays
            ) {
                WEEK_ORDER.chunked(4).forEach { rowDays ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowDays.forEach { d ->
                            val on = repDays.contains(d)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .background(if (on) Blue else Card2, RoundedCornerShape(50))
                                    .clickable { toggleDay(d) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    weekName(d),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (on) Color.White else ChipInk,
                                    maxLines = 1
                                )
                            }
                        }
                        repeat(4 - rowDays.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    if (monthOpen) {
        BottomSheet(
            title = s("يوم الشهر", "Day of the month"),
            onDismiss = { monthOpen = false },
            onDone = {
                repeat = monthlyRepeat(pickDay)
                due = nextOnDayOfMonth(due, pickDay)
                monthOpen = false
            }
        ) {
            (1..31).chunked(7).forEach { rowDays ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    rowDays.forEach { d ->
                        val on = pickDay == d
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .background(if (on) Blue else Card2, RoundedCornerShape(50))
                                .clickable {
                                    pickDay = d
                                    repeat = monthlyRepeat(d)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "" + d,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (on) Color.White else ChipInk
                            )
                        }
                    }
                }
            }
        }
    }

    if (yearOpen) {
        val maxDay = cal(System.currentTimeMillis()).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.MONTH, (pickMonth - 1).coerceIn(0, 11))
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
        BottomSheet(
            title = s("الشهر واليوم", "Month and day"),
            onDismiss = { yearOpen = false },
            onDone = {
                val d = minOf(pickYearDay, maxDay)
                repeat = yearlyRepeat(pickMonth, d)
                due = nextOnMonthDay(due, pickMonth, d)
                yearOpen = false
            }
        ) {
            (1..12).chunked(4).forEach { rowMonths ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    rowMonths.forEach { m ->
                        val on = pickMonth == m
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .background(if (on) Blue else Card2, RoundedCornerShape(50))
                                .clickable {
                                    pickMonth = m
                                    repeat = yearlyRepeat(m, minOf(pickYearDay, maxDay))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                fmtMonthName(m),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (on) Color.White else ChipInk,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            (1..maxDay).chunked(7).forEach { rowDays ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    rowDays.forEach { d ->
                        val on = pickYearDay == d
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .background(if (on) Blue else Card2, RoundedCornerShape(50))
                                .clickable {
                                    pickYearDay = d
                                    repeat = yearlyRepeat(pickMonth, d)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "" + d,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (on) Color.White else ChipInk
                            )
                        }
                    }
                }
            }
        }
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
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            // The title is the first thing on the screen: a plain field with no box and
            // no label, ready to type the moment the screen opens.
            androidx.compose.foundation.text.BasicTextField(
                value = title,
                onValueChange = { title = it; if (it.isNotBlank()) titleError = false },
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = Cairo,
                    fontSize = 21.sp,
                    color = if (titleError) RedInk else Ink,
                    fontWeight = FontWeight.ExtraBold
                ),
                cursorBrush = SolidColor(Blue),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(titleFocus)
                    .padding(vertical = 6.dp),
                decorationBox = { inner ->
                    if (title.isEmpty()) {
                        Text(
                            s("عنوان المهمة", "Task title"),
                            color = if (titleError) RedInk else Grey2,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    inner()
                }
            )
            if (titleError) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(RedSolid, RoundedCornerShape(2.dp))
                )
                Text(
                    s("اكتب عنوان المهمة", "Write the task title"),
                    color = RedInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(Modifier.height(14.dp))

            // What the task needs, one short row each, the current value in place. The
            // date and the time speak for themselves, so they carry an icon and no label.
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Card,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    TaskPickRow(Icons.Filled.Event, fmtDate(due)) {
                        val c = cal(due)
                        DatePickerDialog(
                            ctx,
                            { _, y, m, d -> due = setDate(due, y, m, d) },
                            c.get(Calendar.YEAR),
                            c.get(Calendar.MONTH),
                            c.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }
                    TaskDivider()
                    TaskPickRow(Icons.Filled.Schedule, fmtTime(due)) {
                        val c = cal(due)
                        TimePickerDialog(
                            ctx,
                            { _, h, m -> due = setTime(due, h, m) },
                            c.get(Calendar.HOUR_OF_DAY),
                            c.get(Calendar.MINUTE),
                            false
                        ).show()
                    }
                    TaskDivider()
                    TaskSegRow(
                        s("التكرار", "Repeat"),
                        repeatWords,
                        listOf(
                            s("مرة", "Once"),
                            s("يومي", "Daily"),
                            s("أسبوعي", "Weekly"),
                            s("شهري", "Monthly"),
                            s("سنوي", "Yearly")
                        ),
                        when {
                            repeat == "daily" -> 1
                            repeat == "weekly" || repeat == "days" -> 2
                            repeat.startsWith("monthly") -> 3
                            repeat.startsWith("yearly") -> 4
                            else -> 0
                        }
                    ) { i ->
                        when (i) {
                            1 -> repeat = "daily"
                            // أسبوعي asks which days, then keeps them.
                            2 -> { if (repeat != "days" && repeat != "weekly") repeat = "weekly"; daysOpen = true }
                            // شهري asks which day of the month, سنوي asks the month and the day.
                            3 -> { pickDay = cal(due).get(Calendar.DAY_OF_MONTH); monthOpen = true }
                            4 -> { yearOpen = true }
                            else -> repeat = "none"
                        }
                    }
                    TaskDivider()
                    TaskSegRow(
                        s("تذكير مبكر", "Early reminder"),
                        null,
                        listOf(s("بدون", "None"), s("قبل 5 دقائق", "5 min before"), s("قبل 30 دقيقة", "30 min before")),
                        when (preMin) {
                            5 -> 1
                            30 -> 2
                            else -> 0
                        }
                    ) { i ->
                        preMin = when (i) {
                            1 -> 5
                            2 -> 30
                            else -> 0
                        }
                    }
                }
            }

            // One line, once: when the first alarm actually is.
            Spacer(Modifier.height(12.dp))
            Text(
                s("أول تنبيه: ", "First reminder: ") + fmtDayMonth(firstOcc) + s("، ", ", ") + fmtTime(firstOcc),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Blue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp)
            )

            // The category is the last thing he touches before saving.
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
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
                                if (on) Color(c.color) else Card2,
                                RoundedCornerShape(50)
                            )
                            .clickable { catId = if (on) 0L else c.id }
                            .padding(horizontal = 13.dp),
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
                        .border(1.dp, Line, RoundedCornerShape(50))
                        .clickable {
                            catName = ""
                            catColor = swatches[0]
                            newCat = true
                        }
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Blue, modifier = Modifier.size(14.dp))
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

            // Only when something is actually missing, so it is never noise.
            if (!ready.notifications) {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { openFix(ctx, ready) }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = Amber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        readinessText(ready),
                        fontSize = 11.5.sp,
                        color = WarnIcon,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        fixLabel(ready),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Blue
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun TaskDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 44.dp)
            .height(1.dp)
            .background(Line)
    )
}

@Composable
private fun TaskPickRow(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TaskSegRow(
    label: String,
    value: String? = null,
    options: List<String>,
    selected: Int,
    onPick: (Int) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Grey2)
            if (value != null) {
                Spacer(Modifier.weight(1f))
                Text(
                    value,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .background(TrackOff, RoundedCornerShape(50))
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEachIndexed { i, t ->
                val on = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .height(28.dp)
                        .background(if (on) Blue else Color.Transparent, RoundedCornerShape(50))
                        .clickable { onPick(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        t,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (on) Color.White else ChipInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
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
                    fixLabel(ready),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .padding(start = 6.dp, top = 4.dp)
                        .clickable { openFix(ctx, ready) }
                )
            }

            Spacer(Modifier.height(16.dp))
            // Same rule as the list: a repeating task is done for this occurrence only.
            val isDone = if (isRepeating(task.repeat)) db.occDone(task.id, task.dueAt) else task.done
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(Blue, RoundedCornerShape(16.dp))
                    .clickable {
                        if (isDone) {
                            if (isRepeating(task.repeat)) {
                                db.setOccDone(task.id, task.dueAt, false)
                                Alarms.schedule(ctx, task)
                            } else {
                                db.setDone(task.id, false)
                                Alarms.schedule(ctx, task.copy(done = false))
                            }
                        } else {
                            completeTask(ctx, db, task)
                        }
                        onChange()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isDone) s("إرجاع المهمة", "Restore the task") else s("تم إنجاز المهمة", "Task marked done"),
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
