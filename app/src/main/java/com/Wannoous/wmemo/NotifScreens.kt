package com.Wannoous.wmemo

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.NotificationsActive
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
fun NotifTab(
    db: Db,
    prefs: Prefs,
    ver: Int,
    bump: () -> Unit,
    nav: (Dest) -> Unit,
    addPin: Boolean = false,
    onPinHandled: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var appFilter by remember { mutableStateOf<String?>(null) }
    var appMenu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var pinned by remember { mutableStateOf(prefs.pinnedNote) }
    var editPin by remember { mutableStateOf(false) }
    // Owned as a text field value, so the caret and the keyboard's composition survive.
    var pinDraftV by remember {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(""))
    }
    val pinDraft = pinDraftV.text
    LaunchedEffect(addPin) {
        if (addPin) {
            pinDraftV = androidx.compose.ui.text.input.TextFieldValue(prefs.pinnedNote)
            editPin = true
            onPinHandled()
        }
    }
    // The widget's pencil lands here: the note editor opens with the note in it.
    LaunchedEffect(NavBus.editPin) {
        if (NavBus.editPin) {
            pinDraftV = androidx.compose.ui.text.input.TextFieldValue(prefs.pinnedNote)
            editPin = true
            NavBus.editPin = false
        }
    }
    var pinAsk by remember { mutableStateOf<Logged?>(null) }
    var lastDeleted by remember { mutableStateOf<Logged?>(null) }
    var undoLeft by remember { mutableIntStateOf(0) }
    var noteUndo by remember { mutableStateOf("") }
    var noteUndoLeft by remember { mutableIntStateOf(0) }
    val log = remember { Log(ctx) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val r = pinAsk
        pinAsk = null
        if (granted && r != null) {
            Pinned.pin(ctx, log, prefs, r)
            bump()
        }
    }
    val access = remember(ver) { hasNotifAccess(ctx) }
    // Reading the log and normalising every row for the search is the heaviest work
    // this screen does, and the log only grows, so it runs off the main thread and
    // the previous list stays on screen until the new one is ready.
    var all by remember { mutableStateOf<List<Logged>>(emptyList()) }
    var apps by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var hay by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(ver) {
        val loaded = withContext(Dispatchers.IO) {
            val rows = log.log()
            Triple(rows, orderedApps(log.logApps(), prefs.appOrder), rows.map { normAr(it.appLabel + " " + it.title + " " + it.text) })
        }
        all = loaded.first
        apps = loaded.second
        hay = loaded.third
    }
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
    // Filtering and sorting the whole log on every recomposition (every keystroke)
    // is what made this screen feel slow; the result is kept until an input changes.
    val shown = remember(all, hay, appFilter, tokens) {
        all.filterIndexed { i, r ->
            (appFilter == null || r.pkg == appFilter) && matchesAll(hay.getOrElse(i) { "" }, tokens)
        }.sortedWith(
            compareByDescending<Logged> { it.pinTs > 0 }
                .thenBy { if (it.pinTs > 0) it.pinTs else 0L }
                .thenByDescending { it.ts }
        )
    }
    val listState = rememberLazyListState()
    val appName = apps.firstOrNull { it.first == appFilter }?.second ?: s("فلتر التطبيقات", "App filter")

    Column(Modifier.fillMaxSize()) {
        // The same gear as the other two tabs, in the same place, with no bell.
        BrandBar({ nav(Dest.Settings) })
        BigTitle(s("الإشعارات", "Notifications"))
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
                        if (q.isEmpty()) Text(s("ابحث في الإشعارات", "Search notifications"), color = Grey2, fontSize = 12.5.sp)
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
                            contentDescription = s("مسح البحث", "Clear the search"),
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
            PillChip(s("الكل", "All"), appFilter == null) { appFilter = null }
            Box {
                PillChip(appName, appFilter != null, caret = true) { appMenu = true }
                DropdownMenu(expanded = appMenu, onDismissRequest = { appMenu = false }) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                s("كل التطبيقات", "All apps"),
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
                                    s("ترتيب التطبيقات", "App order"),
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
                        s("مسح الكل", "Clear all"),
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (pinned.isNotBlank()) {
                item {
                    PinnedCard(
                        pinned,
                        onEdit = {
                            pinDraftV = androidx.compose.ui.text.input.TextFieldValue(pinned)
                            editPin = true
                        },
                        onDelete = {
                            prefs.pinnedNote = ""
                            pinned = ""
                        }
                    )
                }
            }
            if (shown.isEmpty()) {
                item { EmptyLine(if (all.isEmpty()) s("لا إشعارات في السجل بعد", "No notifications in the log yet") else s("لا نتائج", "No results")) }
            }
            items(shown, key = { it.id }) { r ->
                SwipeToDelete(
                    shape = RoundedCornerShape(15.dp),
                    holdOpen = true,
                    onDelete = {
                        log.logDelete(r.id)
                        Pinned.cancel(ctx, r.id)
                        lastDeleted = r
                        undoLeft = UndoSeconds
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
                    // He wants the row to be the app's name with the message, and nothing else:
                    // no app icon on the line.
                    Row(Modifier.padding(11.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                // The name first: the sender on a WhatsApp message, or the app
                                // itself when it is not a person writing.
                                Text(
                                    if (r.title.isNotBlank()) r.title else r.appLabel,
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
                                    if (on) {
                                        Pinned.unpin(ctx, log, prefs, r.id)
                                        bump()
                                    } else if (Pinned.can(ctx)) {
                                        Pinned.pin(ctx, log, prefs, r)
                                        bump()
                                    } else {
                                        // The pin has to put the notification back on the shade,
                                        // so without permission it says why and offers the way.
                                        pinAsk = r
                                    }
                                }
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
            // The floating pin button sits in this corner; the banner keeps clear of it so
            // the permission message is never covered.
            Box(Modifier.padding(bottom = 84.dp)) {
                PermissionBanner(s("اسمح بقراءة الإشعارات ليظهر السجل", "Allow notification access so the log appears")) { nav(Dest.NotifAccess) }
            }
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
            UndoBar(s("تم مسح الإشعار", "Notification deleted")) {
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
                }) { Text(s("حفظ", "Save"), color = Blue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editPin = false }) { Text(s("إلغاء", "Cancel"), color = Grey) }
            },
            title = {
                DlgTitle(if (pinned.isBlank()) s("تثبيت ملاحظة", "Pin a note") else s("تعديل الملاحظة", "Edit the note"))
            },
            text = {
                OutlinedTextField(
                    value = pinDraftV,
                    onValueChange = { pinDraftV = it },
                    textStyle = androidx.compose.material3.LocalTextStyle.current.copy(
                        textDirection = if (isEn()) androidx.compose.ui.text.style.TextDirection.Ltr
                        else androidx.compose.ui.text.style.TextDirection.Rtl
                    ),
                    placeholder = { Text(s("اكتب الملاحظة", "Write the note"), fontSize = 13.sp, color = Grey2) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (pinned.isNotBlank()) {
                    // Deleting the note from its own editor, with the same three seconds of
                    // «تراجع» as everywhere else.
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .background(RedBg, RoundedCornerShape(13.dp))
                            .clickable {
                                noteUndo = prefs.pinnedNote
                                noteUndoLeft = UndoSeconds
                                prefs.pinnedNote = ""
                                pinned = ""
                                pinDraftV = androidx.compose.ui.text.input.TextFieldValue("")
                                editPin = false
                                bump()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            s("حذف الملاحظة", "Delete the note"),
                            color = RedInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        )
    }

    if (noteUndo.isNotBlank() && noteUndoLeft > 0) {
        LaunchedEffect(noteUndoLeft) {
            kotlinx.coroutines.delay(1000)
            noteUndoLeft = noteUndoLeft - 1
            if (noteUndoLeft == 0) noteUndo = ""
        }
        UndoBar(s("تم مسح الملاحظة", "Note deleted")) {
            prefs.pinnedNote = noteUndo
            pinned = noteUndo
            noteUndo = ""
            noteUndoLeft = 0
            bump()
        }
    }

    val ask = pinAsk
    if (ask != null) {
        AlertDialog(
            onDismissRequest = { pinAsk = null },
            containerColor = Card,
            confirmButton = {
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        pinAsk = null
                        try {
                            ctx.startActivity(Pinned.allowIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (e: Exception) {
                        }
                    }
                }) { Text(s("السماح", "Allow"), color = Blue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pinAsk = null }) { Text(s("إلغاء", "Cancel"), color = Grey) }
            },
            title = { DlgTitle(s("الإشعارات موقوفة", "Notifications are off")) },
            text = {
                Text(
                    s(
                        "تثبيت الإشعار يعيده إلى شريط إشعارات الهاتف ويبقيه هناك، وهذا يحتاج السماح للتطبيق بإظهار الإشعارات.",
                        "Pinning puts the notification back on the phone's shade and keeps it there, which needs permission for the app to post notifications."
                    ),
                    fontSize = 13.sp,
                    color = Ink2,
                    lineHeight = 20.sp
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
                    Pinned.sync(ctx, log, prefs)
                    confirm = false
                    bump()
                }) { Text(s("مسح الكل", "Clear all"), color = RedInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(s("إلغاء", "Cancel"), color = Grey) }
            },
            title = { DlgTitle(s("مسح كل الإشعارات؟", "Clear all notifications?")) },
            text = {
                Text(
                    "" + all.size + s(" إشعاراً ستُحذف من السجل نهائياً، ولا يمكن استرجاعها.", " notifications will be deleted from the log for good and cannot be recovered."),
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
    // The screen opens with the handles already out: he wants to see it that way every time,
    // not only after a long press.
    val editMode = true
    var dragPkg by remember { mutableStateOf<String?>(null) }
    var acc by remember { mutableFloatStateOf(0f) }
    val rowH = 58.dp
    val step = with(LocalDensity.current) { rowH.toPx() }
    val handleW by animateDpAsState(if (editMode) 28.dp else 0.dp, tween(170))
    val handleGap by animateDpAsState(if (editMode) 6.dp else 0.dp, tween(170))

    Column(Modifier.fillMaxSize()) {
        TopBackBar(
            s("ترتيب التطبيقات", "App order"),
            onBack,
            action = {
                Text(
                    s("تم", "Done"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .clickable {
                            prefs.appOrder = order.map { it.first }
                            onChanged()
                            onBack()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        )
        Text(
            s("اسحب المقبض لتغيير الترتيب، ثم اضغط «تم».", "Drag the handle to reorder, then tap «Done»."),
            fontSize = 11.5.sp,
            color = Grey2,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("apporder"))
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
        ) {
            if (order.isEmpty()) {
                Text(
                    s("لا تطبيقات في السجل بعد.", "No apps in the log yet."),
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
                                Icon(
                                    Icons.Filled.DragHandle,
                                    contentDescription = s("مقبض الترتيب", "Reorder handle"),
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
            contentDescription = if (pinned) s("إلغاء تثبيت $label", "Unpin $label") else s("تثبيت $label", "Pin $label"),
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
                Text(s("ملاحظة مثبتة", "Pinned note"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Amber)
                Spacer(Modifier.weight(1f))
                Text(
                    s("تعديل", "Edit"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .clickable { onEdit() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
                Text(
                    s("حذف", "Delete"),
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
        !installed -> s("التطبيق غير مثبت على الجهاز، فلا يمكن فتحه ولا عرض معلوماته.", "The app is not installed on this device, so it cannot be opened and its info cannot be shown.")
        launch == null -> s("التطبيق مثبت لكنه لا يوفّر طريقة لفتحه من هنا.", "The app is installed but offers no way to open it from here.")
        else -> ""
    }
    var note by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("الإشعار", "Notification"), onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberedScroll("notifdetail"))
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
                if (item.text.isBlank()) s("لا يوجد نص في هذا الإشعار.", "This notification has no text.") else item.text,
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
                    ActionBtn(s("فتح التطبيق", "Open the app"), Blue, Color.White, launch != null, Modifier.weight(1f)) {
                        val li = launch
                        if (li == null) {
                            note = reason
                        } else {
                            try {
                                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ctx.startActivity(li)
                            } catch (e: Exception) {
                                note = s("تعذّر فتح التطبيق: ", "Could not open the app: ") + (e.message ?: s("خطأ غير معروف", "Unknown error"))
                            }
                        }
                    }
                    ActionBtn(s("معلومات التطبيق", "App info"), Card2, Ink, installed, Modifier.weight(1f)) {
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
                                note = s("تعذّر فتح معلومات التطبيق.", "Could not open the app info.")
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
            TextButton(onClick = onClose) { Text(s("تم", "Done"), color = Blue, fontWeight = FontWeight.Bold) }
        },
        title = { DlgTitle(s("استثناء تطبيقات", "Exclude apps")) },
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
                                if (q.isEmpty()) Text(s("ابحث عن تطبيق", "Search for an app"), color = Grey2, fontSize = 12.5.sp)
                                inner()
                            }
                        )
                        if (q.isNotEmpty()) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = s("مسح البحث", "Clear the search"),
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
                        Text(s("جارٍ تحميل التطبيقات…", "Loading apps…"), fontSize = 13.sp, color = Grey)
                    }
                } else if (shown.isEmpty()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(s("لا نتائج", "No results"), fontSize = 13.sp, color = Grey)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        items(shown, key = { it.pkg }) { app ->
                            val on = excluded.contains(app.pkg)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = s("استثناء ", "Exclude ") + app.label }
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
    // The banner is a live claim about the phone, so it is re-checked every time he comes
    // back to this screen instead of freezing at whatever was true when it opened.
    var readyTick by remember { mutableIntStateOf(0) }
    val lifeOwner = LocalLifecycleOwner.current
    DisposableEffect(lifeOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) readyTick++
        }
        lifeOwner.lifecycle.addObserver(obs)
        onDispose { lifeOwner.lifecycle.removeObserver(obs) }
    }
    val ready = remember(readyTick) { readiness(ctx) }
    // The sound he picks is played straight away, so he hears it before he leaves the page.
    val pickSound = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == android.app.Activity.RESULT_OK) {
            val picked: android.net.Uri? = if (android.os.Build.VERSION.SDK_INT >= 33) {
                res.data?.getParcelableExtra(
                    android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    android.net.Uri::class.java
                )
            } else {
                res.data?.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            prefs.notifSound = picked?.toString() ?: ""
            try {
                val uri = picked ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                android.media.RingtoneManager.getRingtone(ctx, uri)?.play()
            } catch (e: Exception) {
            }
            // A channel's sound cannot change, so the new choice gets a channel of its own.
            Alarms.ensureChannel(ctx)
        }
    }
    val soundName = remember(readyTick) {
        val cur = prefs.notifSound
        if (cur.isEmpty()) s("صوت الهاتف الافتراضي", "The phone default")
        else try {
            val r = android.media.RingtoneManager.getRingtone(ctx, android.net.Uri.parse(cur))
            r?.getTitle(ctx) ?: s("صوت مختار", "A chosen sound")
        } catch (e: Exception) {
            s("صوت مختار", "A chosen sound")
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("إعدادات الإشعارات", "Notification settings"), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("logsettings"))
                .padding(horizontal = 16.dp)
        ) {
            SettingRow(
                Icons.Filled.Timer,
                s("مسح تلقائي", "Auto-clear"),
                if (auto) s("بعد ", "in ") + days + s(" أيام", " days") else s("غير مفعّل", "Off"),
                onClick = { showDays = true }
            )
            Spacer(Modifier.height(9.dp))
            SettingRow(
                Icons.Filled.Block,
                s("استثناء تطبيق", "Exclude an app"),
                if (excluded.isEmpty()) s("لا يوجد", "None") else "" + excluded.size + s(" تطبيقات", " apps"),
                tint = Purple,
                onClick = { showExcl = true }
            )
            Spacer(Modifier.height(9.dp))
            SettingRow(
                Icons.Filled.Notifications,
                s("صوت الإشعار", "Notification sound"),
                soundName,
                tint = Blue,
                trailing = {
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .background(Blue, RoundedCornerShape(50))
                            .clickable { Alarms.testNotification(ctx) }
                            .padding(horizontal = 15.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            s("تجربة", "Try"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                },
                onClick = {
                    val i = android.content.Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER)
                    i.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_NOTIFICATION)
                    i.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    i.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    i.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, s("صوت الإشعار", "Notification sound"))
                    val cur = prefs.notifSound
                    if (cur.isNotEmpty()) {
                        i.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, android.net.Uri.parse(cur))
                    }
                    pickSound.launch(i)
                }
            )

            if (!ready.ok) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        s("ناقص: ", "Missing: ") + ready.issues().joinToString(s("، ", ", ")),
                        fontSize = 11.sp,
                        color = WarnIcon,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        fixLabel(ready),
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
                TextButton(onClick = { showDays = false }) { Text(s("تم", "Done"), color = Blue, fontWeight = FontWeight.Bold) }
            },
            title = { DlgTitle(s("مسح تلقائي", "Auto-clear")) },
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
                            s("إيقاف", "Stop"),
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
                                s("بعد ", "in ") + d + s(" أيام", " days"),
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
        TopBackBar(s("السماح بقراءة الإشعارات", "Allow reading notifications"), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("notifaccess"))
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
                        s("السماح بقراءة الإشعارات", "Allow reading notifications"),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        s("ليعرض التطبيق إشعارات تطبيقاتك في سجل واحد، يحتاج إذناً واحداً من إعدادات الهاتف.", "To show your apps' notifications in one log, the app needs one permission from the phone settings."),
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
                        Text(s("1  اضغط «فتح الإعدادات».", "1  Tap «Open settings»."), fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                        Text(s("2  اختر «W Memo» من قائمة التطبيقات.", "2  Pick «W Memo» from the app list."), fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                        Text(s("3  فعّل «السماح بالوصول إلى الإشعارات».", "3  Turn on «Allow notification access»."), fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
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
                Text(s("فتح الإعدادات", "Open settings"), color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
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
        TopBackBar(s("تشغيل التنبيهات في الخلفية", "Keep reminders running in the background"), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberedScroll("battery"))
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
                        if (ignoring) s("التنبيهات غير مقيّدة", "Reminders are unrestricted") else s("تشغيل التنبيهات في الخلفية", "Keep reminders running in the background"),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        s("قد يؤجل أندرويد تنبيهات التطبيق أو يمنعها وهو مغلق. اسمح لـ W Memo بالعمل بلا قيود البطارية ليوصل التنبيه في وقته بالضبط.", "Android may delay or block the app's reminders while it is closed. Let W Memo run without battery limits so reminders arrive exactly on time."),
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
                        Text(s("1  اضغط «فتح الإعدادات».", "1  Tap «Open settings»."), fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                        Text(s("2  اختر «البطارية».", "2  Tap «Battery»."), fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
                        Text(s("3  اختر «بلا قيود».", "3  Choose «Unrestricted»."), fontSize = 11.5.sp, color = Ink2, lineHeight = 21.sp)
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
                    if (ignoring) s("الإعداد مفعّل بالفعل", "Already enabled") else s("فتح الإعدادات", "Open settings"),
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
