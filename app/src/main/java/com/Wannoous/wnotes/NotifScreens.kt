package com.Wannoous.wnotes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap

fun hasNotifAccess(ctx: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

@Composable
fun PillChip(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (on) Blue else TrackOff, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 6.dp)
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (on) Color.White else ChipInk
        )
    }
}

@Composable
fun AppIcon(pkg: String, label: String) {
    val ctx = LocalContext.current
    val bmp = remember(pkg) {
        try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(Card2, RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
            )
        } else {
            Text(label.take(1), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Grey)
        }
    }
}

@Composable
fun NotifTab(db: Db, prefs: Prefs, ver: Int, bump: () -> Unit, nav: (Dest) -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var onlyUnread by remember { mutableStateOf(false) }
    var appFilter by remember { mutableStateOf<String?>(null) }
    var appMenu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var lastDeleted by remember { mutableStateOf<Logged?>(null) }
    var undoLeft by remember { mutableIntStateOf(0) }
    val log = remember { Log(ctx) }
    val access = remember(ver) { hasNotifAccess(ctx) }
    val all = remember(ver) { log.log() }
    val apps = remember(ver) { log.logApps() }
    val filtered = all.filter { r ->
        (appFilter == null || r.pkg == appFilter) &&
            (!onlyUnread || !r.read) &&
            (q.isBlank() || r.title.contains(q, true) || r.text.contains(q, true) || r.appLabel.contains(q, true))
    }
    val appName = apps.firstOrNull { it.first == appFilter }?.second ?: "كل التطبيقات"

    Column(Modifier.fillMaxSize()) {
        BrandBar({ nav(Dest.Search) }, { nav(Dest.LogSettings) }, extra = {
            if (all.isNotEmpty()) {
                Text(
                    "مسح الكل",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Grey,
                    modifier = Modifier
                        .clickable { confirm = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        })
        BigTitle("الإشعارات", "كل إشعارات تطبيقاتك في مكان واحد")
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = Color.White,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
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
                        fontFamily = Cairo, fontSize = 13.sp, color = Ink, fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (q.isEmpty()) Text("ابحث في الإشعارات", color = Grey2, fontSize = 12.5.sp)
                        inner()
                    }
                )
            }
        }
        Row(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillChip("الكل", appFilter == null && !onlyUnread) {
                onlyUnread = false
                appFilter = null
            }
            PillChip("غير مقروء", onlyUnread) { onlyUnread = true }
            Box {
                PillChip(appName, appFilter != null) { appMenu = true }
                DropdownMenu(expanded = appMenu, onDismissRequest = { appMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("كل التطبيقات", fontSize = 13.sp) },
                        onClick = { appFilter = null; appMenu = false }
                    )
                    apps.forEach { pair ->
                        DropdownMenuItem(
                            text = { Text(pair.second, fontSize = 13.sp) },
                            onClick = { appFilter = pair.first; appMenu = false }
                        )
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (filtered.isEmpty()) {
                item { EmptyLine(if (all.isEmpty()) "لا إشعارات في السجل بعد" else "لا نتائج") }
            }
            items(filtered, key = { it.id }) { r ->
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { v ->
                        if (v != SwipeToDismissBoxValue.Settled) {
                            log.logDelete(r.id)
                            lastDeleted = r
                            undoLeft = 5
                            bump()
                            true
                        } else false
                    }
                )
                SwipeToDismissBox(
                    state = dismissState,
                    backgroundContent = {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(RedBg, RoundedCornerShape(15.dp))
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = RedInk,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text("مسح", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = RedInk)
                            }
                        }
                    }
                ) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = Card,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            log.logMarkRead(r.id)
                            bump()
                        }
                ) {
                    Row(Modifier.padding(11.dp), verticalAlignment = Alignment.Top) {
                        AppIcon(r.pkg, r.appLabel)
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    r.appLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Ink2,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(fmtClock(r.ts), fontSize = 10.5.sp, color = Grey2)
                            }
                            if (r.title.isNotBlank()) {
                                Text(
                                    r.title,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (r.read) FontWeight.Normal else FontWeight.Bold,
                                    color = Ink2,
                                    modifier = Modifier.padding(top = 2.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (r.text.isNotBlank()) {
                                Text(
                                    r.text,
                                    fontSize = 12.5.sp,
                                    color = Ink2,
                                    lineHeight = 19.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 1.dp)
                                )
                            }
                        }
                        if (!r.read) {
                            Box(
                                Modifier
                                    .padding(start = 6.dp, top = 5.dp)
                                    .size(6.dp)
                                    .background(Blue, CircleShape)
                            )
                        }
                    }
                }
                }
            }
        }
        if (!access) {
            PermissionBanner("اسمح بقراءة الإشعارات ليظهر السجل") { nav(Dest.NotifAccess) }
        }
        val del = lastDeleted
        if (del != null && undoLeft > 0) {
            LaunchedEffect(del.id, undoLeft) {
                if (undoLeft > 0) {
                    kotlinx.coroutines.delay(1000)
                    undoLeft = undoLeft - 1
                    if (undoLeft == 0) lastDeleted = null
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .background(Card2, RoundedCornerShape(13.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "تم مسح الإشعار",
                    fontSize = 12.sp,
                    color = Ink2,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "تراجع",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .clickable {
                            log.logRestore(del.pkg, del.appLabel, del.title, del.text, del.ts, del.read)
                            lastDeleted = null
                            undoLeft = 0
                            bump()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            confirmButton = {
                TextButton(onClick = {
                    log.logClear()
                    confirm = false
                    bump()
                }) { Text("مسح الكل", color = RedInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text("إلغاء", color = Grey) }
            },
            title = { Text("مسح كل الإشعارات؟", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "" + all.size + " إشعاراً ستُحذف من السجل نهائياً، ولا يمكن استرجاعها.",
                    fontSize = 13.sp,
                    color = Grey,
                    lineHeight = 21.sp
                )
            }
        )
    }
}

@Composable
fun LogSettingsScreen(prefs: Prefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val log = remember { Log(ctx) }
    var auto by remember { mutableStateOf(prefs.autoClear) }
    var days by remember { mutableIntStateOf(prefs.autoClearDays) }
    var showDays by remember { mutableStateOf(false) }
    var showExcl by remember { mutableStateOf(false) }
    var excluded by remember { mutableStateOf(prefs.excluded()) }
    val apps = remember { log.logApps() }

    Column(Modifier.fillMaxSize()) {
        TopBackBar("إعدادات السجل", onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            SettingRow(Icons.Filled.Timer, "مسح تلقائي", if (auto) "مفعّل" else "غير مفعّل") {
                Switch(checked = auto, onCheckedChange = {
                    auto = it
                    prefs.autoClear = it
                    if (it) log.logAutoClear(days)
                })
            }
            Spacer(Modifier.height(9.dp))
            SettingRow(Icons.Filled.Timer, "المدة", "بعد " + days + " أيام", tint = Grey2, onClick = { showDays = true })
            Spacer(Modifier.height(9.dp))
            SettingRow(
                Icons.Filled.Block,
                "استثناء تطبيق",
                if (excluded.isEmpty()) "لا يوجد" else "" + excluded.size + " تطبيقات",
                tint = Purple,
                onClick = { showExcl = true }
            )
            Text(
                "المسح التلقائي والاستثناء اختياريان، ولا يعملان إلا بعد ضبطهما.",
                fontSize = 11.5.sp,
                color = Grey2,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 6.dp, top = 10.dp)
            )
            val ready = readiness(ctx)
            if (!ready.ok) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "ناقص: " + ready.issues().joinToString("، "),
                        fontSize = 11.sp,
                        color = WarnIcon,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "إصلاح",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Blue,
                        modifier = Modifier
                            .clickable { openFix(ctx, ready) }
                            .padding(4.dp)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDays) {
        AlertDialog(
            onDismissRequest = { showDays = false },
            confirmButton = {
                TextButton(onClick = { showDays = false }) { Text("تم", color = Blue, fontWeight = FontWeight.Bold) }
            },
            title = { Text("مسح تلقائي بعد", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    listOf(3, 7, 14, 30).forEach { d ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    days = d
                                    prefs.autoClearDays = d
                                    showDays = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "" + d + " أيام",
                                fontSize = 14.sp,
                                color = if (days == d) Blue else Ink2,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        )
    }

    if (showExcl) {
        AlertDialog(
            onDismissRequest = { showExcl = false },
            confirmButton = {
                TextButton(onClick = {
                    prefs.setExcluded(excluded)
                    showExcl = false
                }) { Text("تم", color = Blue, fontWeight = FontWeight.Bold) }
            },
            title = { Text("استثناء تطبيقات من السجل", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (apps.isEmpty()) {
                        Text("لا تطبيقات في السجل بعد.", fontSize = 13.sp, color = Grey)
                    }
                    apps.forEach { pair ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val set = HashSet(excluded)
                                    if (set.contains(pair.first)) set.remove(pair.first) else set.add(pair.first)
                                    excluded = set
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = excluded.contains(pair.first),
                                onCheckedChange = { v ->
                                    val set = HashSet(excluded)
                                    if (v) set.add(pair.first) else set.remove(pair.first)
                                    excluded = set
                                }
                            )
                            Text(pair.second, fontSize = 13.sp, color = Ink2)
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun NotifAccessScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        TopBackBar("السماح بقراءة الإشعارات", onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = Card, shadowElevation = 1.dp) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(62.dp)
                            .background(BlueSoft, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = Blue, modifier = Modifier.size(31.dp))
                    }
                    Text(
                        "السماح بقراءة الإشعارات",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        "ليعرض التطبيق إشعارات تطبيقاتك في سجل واحد، يحتاج إذناً واحداً من إعدادات الهاتف.",
                        fontSize = 12.5.sp,
                        color = Grey,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(top = 7.dp)
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .background(Card2, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("1  اضغط «فتح الإعدادات».", fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                        Text("2  اختر «W Notes» من قائمة التطبيقات.", fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                        Text("3  فعّل «السماح بالوصول إلى الإشعارات».", fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(Blue, RoundedCornerShape(16.dp))
                    .clickable {
                        try {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } catch (e: Exception) {
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("فتح الإعدادات", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun BatteryScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pm = ctx.getSystemService(PowerManager::class.java)
    val ignoring = pm != null && pm.isIgnoringBatteryOptimizations(ctx.packageName)
    Column(Modifier.fillMaxSize()) {
        TopBackBar("تشغيل التنبيهات في الخلفية", onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = Card, shadowElevation = 1.dp) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(62.dp)
                            .background(BlueSoft, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.BatteryAlert, contentDescription = null, tint = Blue, modifier = Modifier.size(31.dp))
                    }
                    Text(
                        if (ignoring) "التنبيهات غير مقيّدة" else "تشغيل التنبيهات في الخلفية",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        "قد يؤجل أندرويد تنبيهات التطبيق أو يمنعها وهو مغلق. اسمح لـ W Notes بالعمل بلا قيود البطارية ليوصل التنبيه في وقته بالضبط.",
                        fontSize = 12.5.sp,
                        color = Grey,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(top = 7.dp)
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .background(Card2, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("1  اضغط «فتح الإعدادات».", fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                        Text("2  اختر «البطارية».", fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                        Text("3  اختر «بلا قيود».", fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(Blue, RoundedCornerShape(16.dp))
                    .clickable {
                        try {
                            val i = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:" + ctx.packageName)
                            )
                            ctx.startActivity(i)
                        } catch (e: Exception) {
                            try {
                                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            } catch (e2: Exception) {
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (ignoring) "الإعداد مفعّل بالفعل" else "فتح الإعدادات",
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
