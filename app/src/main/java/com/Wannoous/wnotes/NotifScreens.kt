package com.Wannoous.wnotes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.PushPin as PinOn
import androidx.compose.material.icons.outlined.PushPin as PinOff
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap

fun hasNotifAccess(ctx: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

@Composable
fun PillChip(text: String, on: Boolean, caret: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .background(if (on) Blue else TrackOff, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (on) Color.White else ChipInk
        )
        if (caret) {
            Spacer(Modifier.width(2.dp))
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = if (on) Color.White else ChipInk,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun AllAppsBadge() {
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(Card2, RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.Apps, contentDescription = null, tint = Grey2, modifier = Modifier.size(18.dp))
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
    var appFilter by remember { mutableStateOf<String?>(null) }
    var appMenu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var pinned by remember { mutableStateOf(prefs.pinnedNote) }
    var editPin by remember { mutableStateOf(false) }
    var pinDraft by remember { mutableStateOf("") }
    var lastDeleted by remember { mutableStateOf<Logged?>(null) }
    var undoLeft by remember { mutableIntStateOf(0) }
    val log = remember { Log(ctx) }
    val access = remember(ver) { hasNotifAccess(ctx) }
    val all = remember(ver) { log.log() }
    val apps = remember(ver) { orderedApps(log.logApps(), prefs.appOrder) }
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
    val hay = remember(all) { all.map { normAr(it.appLabel + " " + it.title + " " + it.text) } }
    val filtered = all.filterIndexed { i, r ->
        (appFilter == null || r.pkg == appFilter) && matchesAll(hay[i], tokens)
    }
    val shown = filtered.sortedWith(
        compareByDescending<Logged> { it.pinTs > 0 }
            .thenBy { if (it.pinTs > 0) it.pinTs else 0L }
            .thenByDescending { it.ts }
    )
    val listState = rememberLazyListState()
    val appName = apps.firstOrNull { it.first == appFilter }?.second ?: "كل التطبيقات"

    Column(Modifier.fillMaxSize()) {
        BrandBar({ nav(Dest.Search) }, { nav(Dest.LogSettings) })
        BigTitle("الإشعارات", "كل إشعارات تطبيقاتك في مكان واحد")
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = Card,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                Modifier
                    .height(46.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = Blue, modifier = Modifier.size(20.dp))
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
                if (q.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Card2)
                            .clickable { q = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "مسح البحث",
                            tint = Grey2,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Row(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillChip("الكل", appFilter == null) { appFilter = null }
            Box {
                PillChip(appName, appFilter != null, caret = true) { appMenu = true }
                DropdownMenu(expanded = appMenu, onDismissRequest = { appMenu = false }) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                "كل التطبيقات",
                                fontSize = 13.sp,
                                color = Ink2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { AllAppsBadge() },
                        onClick = { appFilter = null; appMenu = false }
                    )
                    apps.forEach { pair ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    pair.second,
                                    fontSize = 13.sp,
                                    color = Ink2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = { AppIcon(pair.first, pair.second) },
                            onClick = { appFilter = pair.first; appMenu = false }
                        )
                    }
                    if (apps.isNotEmpty()) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "ترتيب التطبيقات",
                                    fontSize = 13.sp,
                                    color = Ink2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Card2, RoundedCornerShape(11.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.DragHandle,
                                        contentDescription = null,
                                        tint = Grey2,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            onClick = { appMenu = false; nav(Dest.AppOrder) }
                        )
                    }
                }
            }
            if (all.isNotEmpty()) {
                Box(
                    Modifier
                        .height(34.dp)
                        .border(1.dp, Line, RoundedCornerShape(50))
                        .clickable { confirm = true }
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "مسح الكل",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink2
                    )
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                if (pinned.isNotBlank()) {
                    PinnedCard(
                        pinned,
                        onEdit = { pinDraft = pinned; editPin = true },
                        onDelete = {
                            prefs.pinnedNote = ""
                            pinned = ""
                        }
                    )
                } else {
                    PinAddRow {
                        pinDraft = ""
                        editPin = true
                    }
                }
            }
            if (filtered.isEmpty()) {
                item { EmptyLine(if (all.isEmpty()) "لا إشعارات في السجل بعد" else "لا نتائج") }
            }
            items(shown, key = { it.id }) { r ->
                SwipeToDelete(
                    shape = RoundedCornerShape(15.dp),
                    onDelete = {
                        log.logDelete(r.id)
                        lastDeleted = r
                        undoLeft = 5
                        bump()
                    }
                ) {
                    val on = r.pinTs > 0
                    Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = if (on) lerp(Card, Amber, 0.10f) else Card,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (on) Modifier.border(1.dp, Amber.copy(alpha = 0.35f), RoundedCornerShape(15.dp))
                            else Modifier
                        )
                        .clickable {
                            log.logMarkRead(r.id)
                            bump()
                            nav(Dest.NotifDetail(r.id))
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
                                Spacer(Modifier.width(3.dp))
                                RowPin(
                                    on,
                                    if (r.title.isNotBlank()) r.title else r.appLabel
                                ) {
                                    log.logSetPin(r.id, if (on) 0L else System.currentTimeMillis())
                                    bump()
                                }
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
            UndoBar("تم مسح الإشعار") {
                log.logRestore(del.pkg, del.appLabel, del.title, del.text, del.ts, del.read)
                lastDeleted = null
                undoLeft = 0
                bump()
            }
        }
    }

    if (editPin) {
        AlertDialog(
            onDismissRequest = { editPin = false },
            confirmButton = {
                TextButton(onClick = {
                    val v = pinDraft.trim()
                    prefs.pinnedNote = v
                    pinned = v
                    editPin = false
                }) { Text("حفظ", color = Blue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editPin = false }) { Text("إلغاء", color = Grey) }
            },
            title = {
                Text(
                    if (pinned.isBlank()) "تثبيت ملاحظة" else "تعديل الملاحظة",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = { pinDraft = it },
                    placeholder = { Text("اكتب الملاحظة", fontSize = 13.sp, color = Grey2) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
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

fun orderedApps(apps: List<Pair<String, String>>, saved: List<String>): List<Pair<String, String>> {
    if (saved.isEmpty()) return apps
    val out = ArrayList<Pair<String, String>>(apps.size)
    saved.forEach { p -> apps.firstOrNull { it.first == p }?.let { out.add(it) } }
    apps.forEach { a -> if (out.none { it.first == a.first }) out.add(a) }
    return out
}

@Composable
fun AppOrderScreen(prefs: Prefs, onBack: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val log = remember { Log(ctx) }
    val apps = remember { orderedApps(log.logApps(), prefs.appOrder) }
    var order by remember { mutableStateOf(apps) }
    var editMode by remember { mutableStateOf(false) }
    var dragPkg by remember { mutableStateOf<String?>(null) }
    var acc by remember { mutableFloatStateOf(0f) }
    val rowH = 58.dp
    val step = with(LocalDensity.current) { rowH.toPx() }
    val handleW by animateDpAsState(if (editMode) 28.dp else 0.dp, tween(170))
    val handleGap by animateDpAsState(if (editMode) 6.dp else 0.dp, tween(170))

    BackHandler(enabled = editMode) { editMode = false }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(
            "ترتيب التطبيقات",
            onBack,
            action = {
                if (editMode) {
                    Text(
                        "تم",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Blue,
                        modifier = Modifier
                            .clickable { editMode = false }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        )
        Text(
            if (editMode) "اسحب المقبض لتغيير الترتيب، ثم اضغط «تم»."
            else "اضغط مطولاً على أي تطبيق لإظهار مقابض الترتيب.",
            fontSize = 11.5.sp,
            color = Grey2,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
        ) {
            if (order.isEmpty()) {
                Text(
                    "لا تطبيقات في السجل بعد.",
                    fontSize = 13.sp,
                    color = Grey,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            order.forEach { pair ->
                key(pair.first) {
                    val on = dragPkg == pair.first
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = if (on) Card2 else Card,
                        shadowElevation = if (on) 6.dp else 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .pointerInput(editMode) {
                                if (!editMode) {
                                    detectTapGestures(onLongPress = { editMode = true })
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowH)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(pair.first, pair.second)
                            Spacer(Modifier.width(11.dp))
                            Text(
                                pair.second,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Ink2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(handleGap))
                            Box(
                                modifier = Modifier
                                    .width(handleW)
                                    .height(rowH)
                                    .pointerInput(editMode, pair.first) {
                                        if (editMode) {
                                            detectDragGestures(
                                                onDragStart = { dragPkg = pair.first; acc = 0f },
                                                onDragEnd = {
                                                    dragPkg = null
                                                    acc = 0f
                                                    prefs.appOrder = order.map { it.first }
                                                    onChanged()
                                                },
                                                onDragCancel = { dragPkg = null; acc = 0f },
                                                onDrag = { change, d ->
                                                    change.consume()
                                                    acc += d.y
                                                    val cur = order.indexOfFirst { it.first == pair.first }
                                                    if (cur >= 0) {
                                                        if (acc > step / 2f && cur < order.size - 1) {
                                                            val l = order.toMutableList()
                                                            l.add(cur + 1, l.removeAt(cur))
                                                            order = l
                                                            acc -= step
                                                        } else if (acc < -step / 2f && cur > 0) {
                                                            val l = order.toMutableList()
                                                            l.add(cur - 1, l.removeAt(cur))
                                                            order = l
                                                            acc += step
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (editMode || handleW > 0.dp) {
                                    Icon(
                                        Icons.Filled.DragHandle,
                                        contentDescription = "مقبض الترتيب",
                                        tint = if (on) Blue else Grey2,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowPin(pinned: Boolean, label: String, onToggle: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable { onToggle() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (pinned) Icons.Filled.PinOn else Icons.Outlined.PinOff,
            contentDescription = if (pinned) "إلغاء تثبيت $label" else "تثبيت $label",
            tint = if (pinned) Amber else Grey2.copy(alpha = 0.5f),
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
fun PinnedCard(text: String, onEdit: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = Amber.copy(alpha = 0.10f),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Amber.copy(alpha = 0.35f), RoundedCornerShape(15.dp))
    ) {
        Column(Modifier.padding(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.PinOn,
                    contentDescription = null,
                    tint = Amber,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text("ملاحظة مثبتة", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Amber)
                Spacer(Modifier.weight(1f))
                Text(
                    "تعديل",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .clickable { onEdit() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
                Text(
                    "حذف",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = RedInk,
                    modifier = Modifier
                        .clickable { onDelete() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            Text(
                text,
                fontSize = 13.sp,
                color = Ink,
                lineHeight = 21.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun PinAddRow(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .border(1.dp, Line, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.PinOn,
                contentDescription = null,
                tint = Grey2,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                "تثبيت ملاحظة",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Grey2,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActionBtn(
    text: String,
    bg: Color,
    fg: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(46.dp)
            .background(if (enabled) bg else TrackOff, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) fg else Grey2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NotifDetailScreen(id: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val log = remember { Log(ctx) }
    val item = remember(id) { log.logItem(id) }
    if (item == null) {
        LaunchedEffect(id) { onBack() }
        return
    }
    val pm = ctx.packageManager
    val launch = remember(item.pkg) {
        try {
            pm.getLaunchIntentForPackage(item.pkg)
        } catch (e: Exception) {
            null
        }
    }
    val installed = remember(item.pkg) {
        try {
            pm.getApplicationInfo(item.pkg, 0)
            true
        } catch (e: Exception) {
            false
        }
    }
    val reason = when {
        !installed -> "التطبيق غير مثبت على الجهاز، فلا يمكن فتحه ولا عرض معلوماته."
        launch == null -> "التطبيق مثبت لكنه لا يوفّر طريقة لفتحه من هنا."
        else -> ""
    }
    var note by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        TopBackBar("الإشعار", onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Card,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(item.pkg, item.appLabel)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.appLabel,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            fmtDate(item.ts) + " · " + fmtClock(item.ts),
                            fontSize = 11.5.sp,
                            color = Grey2,
                            modifier = Modifier.padding(top = 1.dp)
                        )
                    }
                }
            }
            if (item.title.isNotBlank()) {
                Text(
                    item.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink,
                    lineHeight = 25.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp)
                )
            }
            Text(
                if (item.text.isBlank()) "لا يوجد نص في هذا الإشعار." else item.text,
                fontSize = 13.5.sp,
                color = Ink2,
                lineHeight = 23.sp,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 18.dp)
            )
        }
        Surface(color = Card) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                val msg = if (note.isNotBlank()) note else reason
                if (msg.isNotBlank()) {
                    Text(
                        msg,
                        fontSize = 11.5.sp,
                        color = WarnIcon,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionBtn("فتح التطبيق", Blue, Color.White, launch != null, Modifier.weight(1f)) {
                        val li = launch
                        if (li == null) {
                            note = reason
                        } else {
                            try {
                                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ctx.startActivity(li)
                            } catch (e: Exception) {
                                note = "ما قدرنا نفتح التطبيق: " + (e.message ?: "خطأ غير معروف")
                            }
                        }
                    }
                    ActionBtn("معلومات التطبيق", Card2, Ink, installed, Modifier.weight(1f)) {
                        if (!installed) {
                            note = reason
                        } else {
                            try {
                                ctx.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:" + item.pkg)
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (e: Exception) {
                                note = "ما قدرنا نفتح معلومات التطبيق."
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class InstApp(val pkg: String, val label: String)

@Composable
private fun ExcludeDialog(prefs: Prefs, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var excluded by remember { mutableStateOf(prefs.excluded()) }
    var all by remember { mutableStateOf<List<InstApp>?>(null) }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val list = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val pm = ctx.packageManager
            val self = ctx.packageName
            val out = ArrayList<InstApp>()
            for (ai in pm.getInstalledApplications(0)) {
                if (ai.packageName == self) continue
                val launcher = try { pm.getLaunchIntentForPackage(ai.packageName) } catch (e: Exception) { null }
                val system = (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                if (launcher == null && system) continue
                val label = try { pm.getApplicationLabel(ai).toString() } catch (e: Exception) { ai.packageName }
                if (label.isBlank()) continue
                out.add(InstApp(ai.packageName, label))
            }
            val col = java.text.Collator.getInstance(java.util.Locale("ar", "EG"))
            out.sortWith(compareBy(col) { it.label })
            out
        }
        all = list
    }
    val tokens = remember(q) { queryTokens(q) }
    val shown = remember(all, tokens) {
        val base = all ?: emptyList()
        if (tokens.isEmpty()) base else base.filter { matchesAll(normAr(it.label), tokens) }
    }
    val toggle: (String, Boolean) -> Unit = { pkg, on ->
        val set = HashSet(excluded)
        if (on) set.add(pkg) else set.remove(pkg)
        excluded = set
        prefs.setExcluded(set)
    }

    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = onClose) { Text("تم", color = Blue, fontWeight = FontWeight.Bold) }
        },
        title = { Text("استثناء تطبيقات من السجل", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.height(430.dp)) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = Card2,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier
                            .height(42.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = Blue,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.foundation.text.BasicTextField(
                            value = q,
                            onValueChange = { q = it },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = Cairo,
                                fontSize = 13.sp,
                                color = Ink,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (q.isEmpty()) Text("ابحث عن تطبيق", color = Grey2, fontSize = 12.5.sp)
                                inner()
                            }
                        )
                        if (q.isNotEmpty()) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "مسح البحث",
                                tint = Grey2,
                                modifier = Modifier
                                    .size(17.dp)
                                    .clickable { q = "" }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (all == null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("جارٍ تحميل التطبيقات…", fontSize = 13.sp, color = Grey)
                    }
                } else if (shown.isEmpty()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("لا نتائج", fontSize = 13.sp, color = Grey)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        items(shown, key = { it.pkg }) { app ->
                            val on = excluded.contains(app.pkg)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "استثناء " + app.label }
                                    .clickable { toggle(app.pkg, !on) }
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = on, onCheckedChange = { v -> toggle(app.pkg, v) })
                                AppIcon(app.pkg, app.label)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    app.label,
                                    fontSize = 13.sp,
                                    color = Ink2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    )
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

    Column(Modifier.fillMaxSize()) {
        TopBackBar("إعدادات السجل", onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            SettingRow(
                Icons.Filled.Timer,
                "مسح تلقائي",
                if (auto) "بعد " + days + " أيام" else "غير مفعّل",
                onClick = { showDays = true }
            )
            Spacer(Modifier.height(9.dp))
            SettingRow(
                Icons.Filled.Block,
                "استثناء تطبيق",
                if (excluded.isEmpty()) "لا يوجد" else "" + excluded.size + " تطبيقات",
                tint = Purple,
                onClick = { showExcl = true }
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
            title = { Text("مسح تلقائي", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                auto = false
                                prefs.autoClear = false
                                showDays = false
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "إيقاف",
                            fontSize = 14.sp,
                            color = if (!auto) Blue else Ink2,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (!auto) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
                        }
                    }
                    listOf(3, 7, 14, 30).forEach { d ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    days = d
                                    auto = true
                                    prefs.autoClearDays = d
                                    prefs.autoClear = true
                                    log.logAutoClear(d)
                                    showDays = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "بعد " + d + " أيام",
                                fontSize = 14.sp,
                                color = if (auto && days == d) Blue else Ink2,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (auto && days == d) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        )
    }

    if (showExcl) {
        ExcludeDialog(prefs) {
            excluded = prefs.excluded()
            showExcl = false
        }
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
