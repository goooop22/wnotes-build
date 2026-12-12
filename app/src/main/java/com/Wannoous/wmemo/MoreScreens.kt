package com.Wannoous.wmemo

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex

@Composable
fun SettingsScreen(
    db: Db,
    prefs: Prefs,
    fontPct: Int,
    onFontPct: (Int) -> Unit,
    langMode: Int,
    onLang: (Int) -> Unit,
    onBack: () -> Unit,
    nav: (Dest) -> Unit
) {
    val ctx = LocalContext.current
    // The permission rows only exist while something is actually missing. Coming back
    // from the Android screen refreshes them, so a granted permission removes its row
    // and a revoked one brings it back.
    var tick by remember { mutableStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val notifAccess = remember(tick) { hasNotifAccess(ctx) }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("الإعدادات", "Settings"), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("settings"))
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Text(s("المظهر", "Appearance"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Grey2, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            SettingRow(Icons.Filled.Palette, s("المظهر", "Appearance"), null, tint = Purple, onClick = { nav(Dest.Appearance) })

            Spacer(Modifier.height(9.dp))
            SettingRow(
                Icons.Filled.Translate,
                s("اللغة", "Language"),
                null,
                tint = Blue,
                onClick = { nav(Dest.Language) }
            )

            Spacer(Modifier.height(16.dp))
            Text(s("إعدادات التطبيق", "App settings"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Grey2, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            SettingRow(Icons.Filled.Category, s("التصنيفات", "Categories"), null, tint = Purple, onClick = { nav(Dest.Cats) })
            Spacer(Modifier.height(9.dp))
            SettingRow(Icons.Filled.Backup, s("النسخ الاحتياطي", "Backup"), null, tint = Green, onClick = { nav(Dest.Backup) })

            Spacer(Modifier.height(20.dp))
            Text(s("الإشعارات", "Notifications"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Grey2, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            SettingRow(Icons.Filled.NotificationsActive, s("إعدادات الإشعارات", "Notification settings"), null, tint = Blue, onClick = { nav(Dest.LogSettings) })
            if (!notifAccess) {
                Spacer(Modifier.height(9.dp))
                SettingRow(Icons.Filled.Notifications, s("السماح بقراءة الإشعارات", "Allow reading notifications"), null, tint = Amber, onClick = { nav(Dest.NotifAccess) })
            }
            Spacer(Modifier.height(9.dp))
            WidgetPinRow()

            Spacer(Modifier.height(16.dp))
            SettingRow(Icons.Filled.Person, s("عن المطور", "About the developer"), null, tint = Blue, onClick = { nav(Dest.Dev) })
            Spacer(Modifier.height(30.dp))
        }
    }
}

/**
 * «المظهر»: its own page, because the theme and the colour are the two things he changes
 * together. Each choice applies the moment it is tapped, all the way through the app.
 */
@Composable
fun AppearanceScreen(
    themeMode: Int,
    onTheme: (Int) -> Unit,
    accent: Int,
    onAccent: (Int) -> Unit,
    fontPct: Int,
    onFontPct: (Int) -> Unit,
    onBack: () -> Unit
) {
    val black = themeMode == 3
    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("المظهر", "Appearance"), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("appearance"))
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Text(s("الوضع", "Mode"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Grey2, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            SegRow(
                listOf(s("النظام", "System"), s("فاتح", "Light"), s("داكن", "Dark"), s("أسود", "Black")),
                themeMode.coerceIn(0, 3)
            ) { onTheme(it) }
            Text(
                when (themeMode) {
                    1 -> s("التطبيق فاتح دائمًا.", "The app is always light.")
                    2 -> s("التطبيق داكن دائمًا.", "The app is always dark.")
                    3 -> s("أسود كامل، لشاشات الأوموليد.", "True black, for OLED screens.")
                    else -> s("التطبيق يتبع وضع الهاتف.", "The app follows the phone theme.")
                },
                fontSize = 11.sp,
                color = Grey2,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
            )

            Spacer(Modifier.height(20.dp))
            Text(s("اللون", "Colour"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Grey2, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            Surface(shape = RoundedCornerShape(16.dp), color = Card, shadowElevation = 1.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    accentSwatches(black).forEachIndexed { i, c ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c)
                                .clickable { onAccent(i) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (i == accent) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            Text(
                s("اللون بيتطبق على كل التطبيق فورًا.", "The colour applies across the app at once."),
                fontSize = 11.sp,
                color = Grey2,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
            )

            Spacer(Modifier.height(20.dp))
            Text(s("حجم الخط", "Text size"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Grey2, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            FontSizeBar(fontPct, onFontPct)

            Spacer(Modifier.height(30.dp))
        }
    }
}

/**
 * The one control that puts the widget on the home screen from inside the app, so he never
 * has to hunt for it in the launcher: it opens the system's own widget sheet, the same one a
 * long press on the home screen opens. A launcher that cannot do that gets a one-line
 * instruction under the row instead of nothing happening.
 */
@Composable
private fun WidgetPinRow() {
    val ctx = LocalContext.current
    var note by remember { mutableStateOf<String?>(null) }
    val supported = remember {
        try {
            AppWidgetManager.getInstance(ctx).isRequestPinAppWidgetSupported
        } catch (e: Exception) {
            false
        }
    }
    val ask = {
        val asked = if (!supported) {
            false
        } else {
            try {
                AppWidgetManager.getInstance(ctx).requestPinAppWidget(
                    ComponentName(ctx, WidgetProvider::class.java),
                    null,
                    null
                )
            } catch (e: Exception) {
                false
            }
        }
        if (!asked) {
            note = s(
                "اللانشر مش بيدعم الإضافة من جوه التطبيق. اضغط مطولاً على الشاشة الرئيسية واختار الودجت.",
                "This launcher cannot add a widget from inside an app. Long-press the home screen and pick the widget."
            )
        }
    }
    SettingRow(
        Icons.Filled.Widgets,
        s("الودجت", "Widget"),
        null,
        tint = Blue,
        onClick = { ask() },
        trailing = {
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .background(Blue, RoundedCornerShape(50))
                    .clickable { ask() }
                    .padding(horizontal = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    s("إضافة", "Add"),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
    )
    // The row has no subtitle now, so the one thing it ever needs to say (that this
    // launcher cannot add the widget from inside an app) gets its own line when it happens.
    note?.let { msg ->
        Text(
            msg,
            fontSize = 11.sp,
            color = WarnIcon,
            lineHeight = 17.sp,
            modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp)
        )
    }
}

/**
 * The text size control: one continuous bar from 85% to 130%, with the current
 * percentage beside it. The app's text scales relatively as it moves, and the value
 * is kept, so the size he settles on is the size he gets back.
 */
@Composable
private fun FontSizeBar(pct: Int, onChange: (Int) -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Card,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "$pct%",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Blue,
                maxLines = 1,
                modifier = Modifier.width(46.dp)
            )
            Slider(
                value = pct.toFloat(),
                onValueChange = { onChange(it.roundToInt()) },
                valueRange = 85f..130f,
                steps = 44,
                colors = SliderDefaults.colors(
                    thumbColor = Blue,
                    activeTrackColor = Blue,
                    inactiveTrackColor = BlueSoft,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

val swatches = listOf(
    0xFF2F5BE0.toInt(), 0xFF12A150.toInt(), 0xFFE0A11B.toInt(),
    0xFF7C5CE0.toInt(), 0xFFD6336C.toInt(), 0xFF0B7A5B.toInt()
)

@Composable
fun CatsScreen(db: Db, onBack: () -> Unit, onChange: () -> Unit) {
    var ver by remember { mutableStateOf(0) }
    var order by remember(ver) { mutableStateOf(db.cats()) }
    var editing by remember { mutableStateOf<Cat?>(null) }
    var adding by remember { mutableStateOf(false) }
    // Owned as a text field value, so the caret and the keyboard's composition survive.
    var nameV by remember {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(""))
    }
    val name = nameV.text
    var color by remember { mutableStateOf(swatches[0]) }

    var dragId by remember { mutableLongStateOf(0L) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val rowH = 62.dp
    val gap = 9.dp
    val stepPx = with(LocalDensity.current) { (rowH + gap).toPx() }

    fun endDrag() {
        if (dragId != 0L) {
            db.reorderCats(order.map { it.id })
            onChange()
        }
        dragId = 0L
        dragY = 0f
    }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("التصنيفات", "Categories"), onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberedScroll("cats"))
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            order.forEachIndexed { i, c ->
                key(c.id) {
                    val dragged = c.id == dragId
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Card,
                        shadowElevation = if (dragged) 6.dp else 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowH + gap)
                            .padding(bottom = gap)
                            .graphicsLayer { translationY = if (dragged) dragY else 0f }
                            .zIndex(if (dragged) 1f else 0f)
                            .clickable {
                                nameV = androidx.compose.ui.text.input.TextFieldValue(c.name)
                                color = c.color
                                editing = c
                            }
                    ) {
                        Row(
                            Modifier.fillMaxSize().padding(start = 14.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .background(Color(c.color).copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .background(Color(c.color), CircleShape)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    c.name,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(46.dp)
                                    .pointerInput(Unit) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                dragId = c.id
                                                dragY = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragY += amount.y
                                                val idx = order.indexOfFirst { it.id == dragId }
                                                if (idx < 0) return@detectDragGesturesAfterLongPress
                                                if (dragY > stepPx && idx < order.lastIndex) {
                                                    order = order.toMutableList().also {
                                                        it.add(idx + 1, it.removeAt(idx))
                                                    }
                                                    dragY -= stepPx
                                                } else if (dragY < -stepPx && idx > 0) {
                                                    order = order.toMutableList().also {
                                                        it.add(idx - 1, it.removeAt(idx))
                                                    }
                                                    dragY += stepPx
                                                }
                                            },
                                            onDragEnd = { endDrag() },
                                            onDragCancel = { endDrag() }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.DragHandle,
                                    contentDescription = s("مقبض ترتيب التصنيف", "Category reorder handle"),
                                    tint = if (dragged) Blue else Grey2,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Card2, RoundedCornerShape(16.dp))
                    .clickable {
                        nameV = androidx.compose.ui.text.input.TextFieldValue("")
                        color = swatches[0]
                        adding = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s("إضافة تصنيف", "Add category"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Blue)
                }
            }
            Text(
                s("اسحب المقبض لترتيب التصنيفات، والترتيب نفسه يظهر في المحرر وفي كل مكان.", "Drag the handle to reorder categories; the same order shows in the editor and everywhere else."),
                fontSize = 11.5.sp,
                color = Grey2,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 10.dp)
            )
        }
    }


    if (adding || editing != null) {
        val target = editing
        AlertDialog(
            onDismissRequest = {
                adding = false
                editing = null
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        if (target != null) {
                            db.saveCat(target.copy(name = name.trim(), color = color))
                        } else {
                            db.saveCat(Cat(0L, name.trim(), color, db.cats().size))
                        }
                        adding = false
                        editing = null
                        ver++
                        onChange()
                    }
                }) { Text(s("حفظ", "Save"), color = Blue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row {
                    if (target != null) {
                        TextButton(onClick = {
                            db.deleteCat(target.id)
                            editing = null
                            ver++
                            onChange()
                        }) { Text(s("حذف", "Delete"), color = RedInk, fontWeight = FontWeight.Bold) }
                    }
                    TextButton(onClick = {
                        adding = false
                        editing = null
                    }) { Text(s("إلغاء", "Cancel"), color = Grey) }
                }
            },
            title = { DlgTitle(if (target == null) s("إضافة تصنيف", "Add category") else s("تعديل التصنيف", "Edit category")) },
            text = {
                Column {
                    OutlinedTextField(
                        value = nameV,
                        onValueChange = { nameV = it },
                        textStyle = androidx.compose.material3.LocalTextStyle.current.copy(
                            textDirection = if (isEn()) androidx.compose.ui.text.style.TextDirection.Ltr
                            else androidx.compose.ui.text.style.TextDirection.Rtl
                        ),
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
                                    .clickable { color = c },
                                contentAlignment = Alignment.Center
                            ) {
                                if (color == c) {
                                    Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun BackupScreen(db: Db, prefs: Prefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var info by remember { mutableStateOf("") }
    var ver by remember { mutableStateOf(0) }
    var confirmExport by remember { mutableStateOf(false) }
    val log = remember { Log(ctx) }
    val catCount = remember(ver) { db.cats().size }

    val doExport: () -> Unit = {
        val json = exportJson(db, log, prefs)
        val name = "WMemo-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date()) + ".json"
        try {
            val values = ContentValues()
            values.put(MediaStore.Downloads.DISPLAY_NAME, name)
            values.put(MediaStore.Downloads.MIME_TYPE, "application/json")
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/W Memo")
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                prefs.lastBackup = System.currentTimeMillis()
                info = s("تم الحفظ في مجلد التنزيلات: ", "Saved to the Downloads folder: ") + name
                ver++
            } else {
                info = s("تعذر الحفظ.", "Saving failed.")
            }
        } catch (e: Exception) {
            info = s("تعذر الحفظ.", "Saving failed.")
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (text != null) {
                    val n = importJson(db, log, prefs, text)
                    WidgetProvider.refreshAll(ctx)
                    ver++
                    info = s("تم استيراد $n عنصراً.", "Imported $n items.")
                }
            } catch (e: Exception) {
                info = s("تعذر الاستيراد.", "Import failed.")
            }
        }
    }

    val taskCount = remember(ver) { db.tasks().size }
    val noteCount = remember(ver) { db.notes().size }
    val logCount = remember(ver) { log.logCount() }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("النسخ الاحتياطي", "Backup"), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("backup"))
                .padding(horizontal = 16.dp)
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = Blue, shadowElevation = 2.dp) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .background(Color(0x33FFFFFF), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.CloudDone, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                if (prefs.lastBackup == 0L) s("لا نسخة بعد", "No backup yet") else s("آخر نسخة · ", "Last backup · ") + fmtDateShort(prefs.lastBackup),
                                fontSize = 11.5.sp,
                                color = Color(0xCCFFFFFF)
                            )
                            Text(
                                s("$taskCount مهام · $noteCount مذكرات · $logCount إشعار", "$taskCount tasks · $noteCount notes · $logCount notifications"),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .background(Card, RoundedCornerShape(12.dp))
                            .clickable { confirmExport = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Backup, contentDescription = null, tint = Blue, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s("نسخ احتياطي الآن", "Back up now"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Blue)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(Icons.Filled.Restore, s("استعادة من نسخة", "Restore from a backup"), s("من ملف في هاتفك", "From a file on your phone"), tint = Purple, onClick = {
                importer.launch(arrayOf("application/json", "text/plain", "*/*"))
            })
            if (info.isNotBlank()) {
                Text(info, fontSize = 12.sp, color = Green, modifier = Modifier.padding(start = 6.dp, top = 10.dp))
            }
            Text(
                s("النسخة تشمل المهام والمذكرات والتصنيفات وسجل الإشعارات والملاحظة المثبتة. تسألك عن المحتوى ومكان الحفظ قبل الكتابة.", "The backup includes tasks, notes, categories, the notification log and the pinned note. It asks about the content and the save location before writing."),
                fontSize = 11.5.sp,
                color = Grey2,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 6.dp, top = 10.dp)
            )
            Spacer(Modifier.height(30.dp))
        }
    }

    if (confirmExport) {
        AlertDialog(
            onDismissRequest = { confirmExport = false },
            confirmButton = {
                TextButton(onClick = {
                    confirmExport = false
                    doExport()
                }) { Text(s("نسخ الآن", "Back up now"), color = Blue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExport = false }) { Text(s("إلغاء", "Cancel"), color = Grey) }
            },
            title = { DlgTitle(s("نسخ احتياطي", "Backup")) },
            text = {
                Column {
                    Text(
                        s("تشمل النسخة: $taskCount مهمة، $noteCount مذكرة، $catCount تصنيفاً، $logCount إشعاراً.", "The backup has: $taskCount tasks, $noteCount notes, $catCount categories, $logCount notifications."),
                        fontSize = 13.sp,
                        color = Ink2,
                        lineHeight = 21.sp
                    )
                    Text(
                        s("مكان الحفظ: مجلد التنزيلات › W Memo › WMemo-<التاريخ>.json", "Save location: Downloads › W Memo › WMemo-<date>.json"),
                        fontSize = 12.5.sp,
                        color = Grey,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        )
    }
}

private fun exportJson(db: Db, log: Log, prefs: Prefs): String {
    val root = JSONObject()
    val tasks = JSONArray()
    db.tasks().forEach { t ->
        val o = JSONObject()
        o.put("title", t.title)
        o.put("dueAt", t.dueAt)
        o.put("repeat", t.repeat)
        o.put("catId", t.catId)
        o.put("preMin", t.preMin)
        o.put("alarm", t.alarm)
        o.put("done", t.done)
        tasks.put(o)
    }
    root.put("tasks", tasks)
    val notes = JSONArray()
    db.notes().forEach { n ->
        val o = JSONObject()
        o.put("title", n.title)
        o.put("body", n.body)
        o.put("pinned", n.pinned)
        notes.put(o)
    }
    root.put("notes", notes)
    val cats = JSONArray()
    db.cats().forEach { c ->
        val o = JSONObject()
        o.put("name", c.name)
        o.put("color", c.color)
        cats.put(o)
    }
    root.put("cats", cats)
    val logs = JSONArray()
    log.log().forEach { l ->
        val o = JSONObject()
        o.put("pkg", l.pkg)
        o.put("label", l.appLabel)
        o.put("title", l.title)
        o.put("text", l.text)
        o.put("ts", l.ts)
        logs.put(o)
    }
    root.put("notifications", logs)
    root.put("pinnedNote", prefs.pinnedNote)
    return root.toString()
}

private fun importJson(db: Db, log: Log, prefs: Prefs, text: String): Int {
    var count = 0
    val root = JSONObject(text)
    val tasks = root.optJSONArray("tasks")
    if (tasks != null) {
        for (i in 0 until tasks.length()) {
            val o = tasks.getJSONObject(i)
            db.saveTask(
                Task(
                    0L,
                    o.optString("title"),
                    o.optLong("dueAt", System.currentTimeMillis()),
                    o.optString("repeat", "none"),
                    o.optLong("catId", 0L),
                    o.optInt("preMin", 0),
                    o.optBoolean("alarm", true),
                    o.optBoolean("done", false)
                )
            )
            count++
        }
    }
    val notes = root.optJSONArray("notes")
    if (notes != null) {
        for (i in 0 until notes.length()) {
            val o = notes.getJSONObject(i)
            db.saveNote(Note(0L, o.optString("title"), o.optString("body"), o.optBoolean("pinned", false), System.currentTimeMillis()))
            count++
        }
    }
    val cats = root.optJSONArray("cats")
    if (cats != null) {
        for (i in 0 until cats.length()) {
            val o = cats.getJSONObject(i)
            db.saveCat(Cat(0L, o.optString("name"), o.optInt("color", 0xFF2F5BE0.toInt()), i))
            count++
        }
    }
    if (root.has("pinnedNote")) {
        val pv = root.optString("pinnedNote").trim()
        if (pv.isNotBlank()) prefs.pinnedNote = pv
    }
    val logs = root.optJSONArray("notifications")
    if (logs != null) {
        for (i in 0 until logs.length()) {
            val o = logs.getJSONObject(i)
            log.logInsert(o.optString("pkg"), o.optString("label"), o.optString("title"), o.optString("text"), o.optLong("ts", System.currentTimeMillis()))
            count++
        }
    }
    return count
}

@Composable
fun SearchScreen(db: Db, onBack: () -> Unit, nav: (Dest) -> Unit) {
    var q by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(0) }
    var qd by remember { mutableStateOf("") }
    LaunchedEffect(q) {
        if (q.isBlank()) {
            qd = ""
        } else {
            kotlinx.coroutines.delay(140)
            qd = q
        }
    }
    val tokens = remember(qd) { queryTokens(qd) }
    val tasks = remember(tokens) {
        if (tokens.isEmpty()) emptyList() else db.tasks().filter { matchesAll(normAr(it.title), tokens) }
    }
    val notes = remember(tokens) {
        if (tokens.isEmpty()) emptyList() else db.notes().filter { matchesAll(normAr(it.title + " " + it.body), tokens) }
    }
    val listState = rememberLazyListState()
    val cats = remember { db.cats() }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("البحث", "Search"), onBack)
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = Card,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = Blue, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(9.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = q,
                    onValueChange = { q = it },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = Cairo, fontSize = 13.5.sp, color = Ink, fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (q.isEmpty()) Text(s("ابحث في المهام والمذكرات", "Search tasks and notes"), color = Grey2, fontSize = 12.5.sp)
                        inner()
                    }
                )
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PillChip(s("الكل", "All"), mode == 0) { mode = 0 }
            PillChip(s("المهام", "Tasks"), mode == 1) { mode = 1 }
            PillChip(s("المذكرات", "Notes"), mode == 2) { mode = 2 }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (tokens.isNotEmpty() && mode != 2 && tasks.isNotEmpty()) {
                item { SectHeader(s("المهام", "Tasks"), tasks.size) }
                items(tasks) { t ->
                    TaskCard(t, cats.firstOrNull { it.id == t.catId }, {}, { nav(Dest.TaskDetail(t.id)) })
                }
            }
            if (tokens.isNotEmpty() && mode != 1 && notes.isNotEmpty()) {
                item { SectHeader(s("المذكرات", "Notes"), notes.size) }
                items(notes) { n ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Card,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { nav(Dest.NoteEdit(n.id)) }
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                if (n.title.isBlank()) s("بلا عنوان", "Untitled") else n.title,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                n.body,
                                fontSize = 12.5.sp,
                                color = ChipInk,
                                lineHeight = 20.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
            if (tokens.isNotEmpty() && tasks.isEmpty() && notes.isEmpty()) {
                item { EmptyLine(s("لا نتائج", "No results")) }
            }
        }
    }
}

/**
 * «اللغة»: its own page, reached from a row in settings, the same way «المظهر» is. The choice
 * applies the moment it is tapped.
 */
@Composable
fun LanguageScreen(langMode: Int, onLang: (Int) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("اللغة", "Language"), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("language"))
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Text(s("لغة التطبيق", "App language"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Grey2, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            SegRow(listOf(s("تلقائي", "Auto"), "العربية", "English"), langIndex(langMode)) { onLang(it) }
            Text(
                when (langMode) {
                    LANG_AR -> s("التطبيق بالعربية دائمًا.", "The app is always in Arabic.")
                    LANG_EN -> s("التطبيق بالإنجليزية دائمًا، من اليسار إلى اليمين.", "The app is always in English, left to right.")
                    else -> s("التطبيق يتبع لغة الهاتف.", "The app follows the phone language.")
                },
                fontSize = 11.sp,
                color = Grey2,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
            )
            Spacer(Modifier.height(30.dp))
        }
    }
}
