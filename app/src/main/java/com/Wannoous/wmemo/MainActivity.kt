package com.Wannoous.wmemo

import android.Manifest
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat

object NavBus {
    var addTask by mutableStateOf(false)
    // Set when a task row in the widget is tapped: the app lands on that task itself.
    var openTask by mutableStateOf(0L)
    // Set when the widget's pencil is tapped: the note editor opens straight away.
    var editPin by mutableStateOf(false)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Alarms.ensureChannel(this)
        if (intent?.action == WidgetProvider.ACTION_ADD) NavBus.addTask = true
        if (intent?.action == WidgetProvider.ACTION_OPEN) {
            val t = intent.getLongExtra("task", 0L)
            if (t > 0L) NavBus.openTask = t
        }
        if (intent?.getBooleanExtra("editpin", false) == true) NavBus.editPin = true
        setContent {
            AppRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == WidgetProvider.ACTION_ADD) NavBus.addTask = true
        if (intent.action == WidgetProvider.ACTION_OPEN) {
            val t = intent.getLongExtra("task", 0L)
            if (t > 0L) NavBus.openTask = t
        }
        if (intent.getBooleanExtra("editpin", false)) NavBus.editPin = true
    }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var themeMode by remember { mutableIntStateOf(prefs.themeMode) }
    var accent by remember { mutableIntStateOf(prefs.accent) }
    var fontPct by remember { mutableIntStateOf(prefs.fontPct) }
    var langMode by remember { mutableIntStateOf(prefs.lang) }
    val resolvedLang = resolveLang(langMode)
    if (uiLang.value != resolvedLang) uiLang.value = resolvedLang
    val dark = when (themeMode) {
        1 -> false
        2, 3 -> true
        else -> isSystemInDarkTheme()
    }
    val black = themeMode == 3
    val view = LocalView.current
    LaunchedEffect(dark, black) {
        val win = (ctx as? Activity)?.window ?: return@LaunchedEffect
        val bg = when {
            black -> 0xFF000000.toInt()
            dark -> 0xFF0D1117.toInt()
            else -> 0xFFF4F6FB.toInt()
        }
        win.setBackgroundDrawable(ColorDrawable(bg))
        win.statusBarColor = bg
        win.navigationBarColor = bg
        val c = WindowCompat.getInsetsController(win, view)
        c.isAppearanceLightStatusBars = !dark
        c.isAppearanceLightNavigationBars = !dark
    }
    val base = LocalDensity.current
    val scale = fontPct / 100f
    WNotesTheme(dark, black, accent) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (resolvedLang == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, base.fontScale * scale)
            ) {
                AppContent(
                    themeMode,
                    onTheme = { mode ->
                        themeMode = mode
                        prefs.themeMode = mode
                        WidgetProvider.refreshAll(ctx)
                    },
                    accent = accent,
                    onAccent = { a ->
                        accent = a
                        prefs.accent = a
                        // A widget already on the home screen takes the new colour at once.
                        WidgetProvider.refreshAll(ctx)
                    },
                    fontPct = fontPct,
                    onFontPct = { pct ->
                        fontPct = pct
                        prefs.fontPct = pct
                    },
                    langMode = langMode,
                    onLang = { mode ->
                        langMode = mode
                        prefs.lang = mode
                        uiLang.value = resolveLang(mode)
                        WidgetProvider.refreshAll(ctx)
                        Alarms.ensureChannel(ctx)
                    }
                )
            }
        }
    }
}

@Composable
fun AppContent(
    themeMode: Int,
    onTheme: (Int) -> Unit,
    accent: Int,
    onAccent: (Int) -> Unit,
    fontPct: Int,
    onFontPct: (Int) -> Unit,
    langMode: Int,
    onLang: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val db = remember { Db(ctx) }
    val prefs = remember { Prefs(ctx) }
    var dest by remember { mutableStateOf<Dest>(Dest.Root) }
    var tab by remember { mutableStateOf(0) }
    var ver by remember { mutableIntStateOf(0) }
    val bump: () -> Unit = { ver = ver + 1 }

    var onboarded by remember { mutableStateOf(prefs.onboarded) }
    LaunchedEffect(Unit) {
        if (prefs.autoClear) Log(ctx).logAutoClear(prefs.autoClearDays)
        // A pinned notification is meant to stay on the shade, so it is put back when
        // the app opens, including after a reboot or a system clear.
        Pinned.sync(ctx, Log(ctx), prefs)
        // A task that repeats on chosen weekdays is pulled onto one of its own days whenever
        // the app opens, whatever tab it opens on, and its reminder is set again for the new day.
        run {
            val moved = db.rollForward()
            moved.forEach { Alarms.schedule(ctx, it) }
        }
        // A widget already on the home screen is redrawn on launch, so a theme or colour
        // change made earlier is on it without re-pinning.
        WidgetProvider.refreshAll(ctx)
        bump()
    }

    if (!onboarded) {
        OnboardingScreen {
            onboarded = true
            bump()
        }
        return
    }

    // Back stack: every screen is pushed, and back pops to where it came from.
    val hist = remember { mutableStateListOf<Dest>() }
    val go: (Dest) -> Unit = { d ->
        if (d != dest) hist.add(dest)
        dest = d
    }
    val back: () -> Unit = {
        dest = if (hist.isNotEmpty()) hist.removeAt(hist.lastIndex) else Dest.Root
    }

    LaunchedEffect(NavBus.addTask) {
        if (NavBus.addTask) {
            NavBus.addTask = false
            go(Dest.TaskEdit(0L))
        }
    }

    // A task tapped in the widget opens on its own detail screen, not on the list.
    LaunchedEffect(NavBus.openTask) {
        val t = NavBus.openTask
        if (t > 0L) {
            NavBus.openTask = 0L
            go(Dest.TaskDetail(t))
        }
    }

    BackHandler(enabled = dest != Dest.Root || tab != 0) {
        if (dest != Dest.Root) back() else tab = 0
    }

    when (val d = dest) {
        Dest.Root -> RootScaffold(db, prefs, tab, { tab = it }, ver, bump, go)
        is Dest.TaskEdit -> TaskEditScreen(db, d.id, ver, back, { bump(); dest = Dest.Root }, go)
        is Dest.TaskDetail -> TaskDetailScreen(db, d.id, ver, back, { bump(); dest = Dest.Root }, go)
        is Dest.NoteEdit -> NoteEditScreen(db, d.id, back, { bump(); dest = Dest.Root })
        Dest.Search -> SearchScreen(db, back, go)
        Dest.Cats -> CatsScreen(db, back) { bump() }
        Dest.LogSettings -> LogSettingsScreen(prefs, back)
        Dest.Backup -> BackupScreen(db, prefs, back)
        Dest.Settings -> SettingsScreen(db, prefs, fontPct, onFontPct, langMode, onLang, back, go)
        Dest.Appearance -> AppearanceScreen(themeMode, onTheme, accent, onAccent, fontPct, onFontPct, back)
        Dest.Language -> LanguageScreen(langMode, onLang, back)
        Dest.AppOrder -> AppOrderScreen(prefs, back) { bump() }
        is Dest.NotifDetail -> NotifDetailScreen(d.id, back)
        Dest.NotifAccess -> NotifAccessScreen(back)
        Dest.Battery -> BatteryScreen(back)
        Dest.Dev -> DevScreen(back)
    }
}

@Composable
fun RootScaffold(
    db: Db,
    prefs: Prefs,
    tab: Int,
    onTab: (Int) -> Unit,
    ver: Int,
    bump: () -> Unit,
    nav: (Dest) -> Unit
) {
    // One-shot request: the tab opens the pin sheet once and clears it, so coming back to
    // the tab later does not open it again.
    var pinRequest by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = Bg,
        bottomBar = { BottomBar(tab, onTab) },
        floatingActionButton = {
            if (tab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { nav(Dest.TaskEdit(0L)) },
                    containerColor = Blue,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(s("مهمة جديدة", "New task"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                )
            } else if (tab == 1) {
                ExtendedFloatingActionButton(
                    onClick = { nav(Dest.NoteEdit(0L)) },
                    containerColor = Blue,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(s("مذكرة جديدة", "New note"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                )
            } else {
                ExtendedFloatingActionButton(
                    onClick = { pinRequest = true },
                    containerColor = Blue,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                    text = { Text(s("تثبيت ملاحظة", "Pin a note"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { inner ->
        Column(Modifier.padding(inner).fillMaxSize()) {
            when (tab) {
                0 -> TasksTab(db, ver, bump, nav)
                1 -> NotesTab(db, ver, nav, bump)
                else -> NotifTab(db, prefs, ver, bump, nav, pinRequest) { pinRequest = false }
            }
        }
    }
}

@Composable
fun TasksTab(db: Db, ver: Int, bump: () -> Unit, nav: (Dest) -> Unit) {
    val ctx = LocalContext.current
    val tasks = remember(ver) { db.tasks() }
    val cats = remember(ver) { db.cats() }
    val now = System.currentTimeMillis()
    // A repeating task carries one done mark per occurrence; a one-time task just has done.
    val doneOf: (Task) -> Boolean = { t ->
        if (isRepeating(t.repeat)) db.occDone(t.id, t.dueAt) else t.done
    }
    val overdue = tasks.filter { !doneOf(it) && it.dueAt < now }
    val today = tasks.filter { !(!doneOf(it) && it.dueAt < now) && sameDay(it.dueAt, now) }
    val upcoming = tasks.filter { !doneOf(it) && dayStart(it.dueAt) > dayStart(now) }
    val catOf = { t: Task -> cats.firstOrNull { it.id == t.catId } }
    val toggle: (Task) -> Unit = { t ->
        if (doneOf(t)) {
            if (isRepeating(t.repeat)) {
                db.setOccDone(t.id, t.dueAt, false)
                Alarms.schedule(ctx, t)
            } else {
                db.setDone(t.id, false)
                Alarms.schedule(ctx, t.copy(done = false))
            }
        } else {
            completeTask(ctx, db, t)
        }
        bump()
    }
    // Occurrences left behind on an earlier day move to the next one when the tab opens.
    LaunchedEffect(Unit) {
        val moved = db.rollForward()
        if (moved.isNotEmpty()) {
            moved.forEach { Alarms.schedule(ctx, it) }
            bump()
        }
    }
    var delTask by remember { mutableStateOf<Task?>(null) }
    val dt0 = delTask
    var taskMenu by remember { mutableStateOf(0L) }
    var undoLeft by remember { mutableIntStateOf(0) }
    // Puts the deleted task back, wherever the delete came from.
    val restoreUndo: () -> Unit = {
        val d = dt0
        if (d != null) {
            val back = db.saveTask(d.copy(id = 0L))
            Alarms.schedule(ctx, d.copy(id = back))
        }
        Undo.clear(ctx)
        WidgetProvider.rowsChanged(ctx)
        WidgetProvider.pulseUndo(ctx)
        delTask = null
        undoLeft = 0
        bump()
    }
    val removeTask: (Task) -> Unit = { t ->
        Alarms.cancel(ctx, t.id)
        db.deleteTask(t.id)
        Undo.put(ctx, t)
        // Rows only, for the same reason as the widget's own delete: a rebuild parks the
        // launcher on its loading placeholder while the undo window is running.
        WidgetProvider.rowsChanged(ctx)
        WidgetProvider.pulseUndo(ctx)
        delTask = t
        undoLeft = UndoSeconds
        bump()
    }
    Column(Modifier.fillMaxSize()) {
        BrandBar({ nav(Dest.Settings) })
        // The date does not sit under the title any more: it lives under the اليوم divider,
        // on the same line as the empty text when there is nothing to show.
        BigTitle(s("المهام", "Tasks"))
        // Where the deleted task sat, so its row turns into the undo row in place.
        val undoSection = when {
            dt0 == null -> -1
            !doneOf(dt0) && dt0.dueAt < now -> 0
            sameDay(dt0.dueAt, now) -> 1
            else -> 2
        }
        fun undoAt(section: Int, list: List<Task>, i: Int): Boolean {
            val d = dt0 ?: return false
            if (undoLeft <= 0 || undoSection != section) return false
            val first = list.indexOfFirst { it.dueAt > d.dueAt }
            return (if (first < 0) list.size else first) == i
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (overdue.isNotEmpty()) {
                item { SectHeader(s("فات ميعادها", "Overdue"), overdue.size, true) }
                itemsIndexed(overdue) { i, t ->
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (undoAt(0, overdue, i)) UndoRow(dt0?.title ?: "", undoLeft, UndoSeconds) { restoreUndo() }
                    SwipeToDelete(onDelete = { removeTask(t) }) {
                        Box {
                            TaskCard(t, catOf(t), { toggle(t) }, { nav(Dest.TaskDetail(t.id)) }, { taskMenu = t.id }, doneOf(t))
                            RowMenu(open = taskMenu == t.id, onDismiss = { taskMenu = 0L }) {
                                taskMenu = 0L
                                removeTask(t)
                            }
                        }
                    }
                  }
                }
            }
            item { SectHeader(s("اليوم", "Today"), today.size) }
            item {
                EmptyLine(
                    if (today.isEmpty()) s("لا مهام اليوم: ", "No tasks today: ") + fmtDate(now)
                    else fmtDate(now),
                    single = true
                )
            }
            itemsIndexed(today) { i, t ->
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (undoAt(1, today, i)) UndoRow(dt0?.title ?: "", undoLeft, UndoSeconds) { restoreUndo() }
                SwipeToDelete(onDelete = { removeTask(t) }) {
                    Box {
                        TaskCard(t, catOf(t), { toggle(t) }, { nav(Dest.TaskDetail(t.id)) }, { taskMenu = t.id }, doneOf(t))
                        RowMenu(open = taskMenu == t.id, onDismiss = { taskMenu = 0L }) {
                            taskMenu = 0L
                            removeTask(t)
                        }
                    }
                }
              }
            }
            if (upcoming.isNotEmpty()) {
                item { SectHeader(s("قادم", "Upcoming"), upcoming.size) }
                itemsIndexed(upcoming) { i, t ->
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (undoAt(2, upcoming, i)) UndoRow(dt0?.title ?: "", undoLeft, UndoSeconds) { restoreUndo() }
                    SwipeToDelete(onDelete = { removeTask(t) }) {
                        Box {
                            TaskCard(t, catOf(t), { toggle(t) }, { nav(Dest.TaskDetail(t.id)) }, { taskMenu = t.id }, doneOf(t))
                            RowMenu(open = taskMenu == t.id, onDismiss = { taskMenu = 0L }) {
                                taskMenu = 0L
                                removeTask(t)
                            }
                        }
                    }
                  }
                }
            }
        }
        // A task deleted inside its editor shows the same undo bar here.
        LaunchedEffect(UndoBus.stamp) {
            val t = UndoBus.task
            if (t != null) {
                delTask = t
                undoLeft = UndoSeconds
                UndoBus.task = null
            }
        }
        // The undo lives in the deleted task's row; the bar over the screen is gone.
        val dt = delTask
        if (dt != null && undoLeft > 0) {
            LaunchedEffect(dt.id, undoLeft) {
                kotlinx.coroutines.delay(1000)
                undoLeft = undoLeft - 1
                if (undoLeft == 0) {
                    delTask = null
                    Undo.clear(ctx)
                    bump()
                }
            }
        }
    }
}

// A long press on a row opens this: one «حذف» action, nothing happens until he taps it.
@Composable
fun RowMenu(open: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit) {
    DropdownMenu(expanded = open, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(s("حذف", "Delete"), color = RedInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = RedInk) },
            onClick = { onDelete() }
        )
    }
}

@Composable
fun EmptyLine(text: String, single: Boolean = false) {
    Text(
        text,
        fontSize = 12.5.sp,
        color = Grey2,
        maxLines = if (single) 1 else Int.MAX_VALUE,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 4.dp)
    )
}

@Composable
fun NotesTab(db: Db, ver: Int, nav: (Dest) -> Unit, bump: () -> Unit) {
    val notes = remember(ver) { db.notes() }
    var delNote by remember { mutableStateOf<Note?>(null) }
    var noteMenu by remember { mutableStateOf(0L) }
    var undoLeft by remember { mutableIntStateOf(0) }
    // Search stays out of the way until he asks for it, so the tab opens on the notes.
    var searching by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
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
    val hay = remember(notes) { notes.map { normAr(it.title + " " + it.body) } }
    val shown = if (qd.isBlank()) notes else notes.filterIndexed { i, _ -> matchesAll(hay[i], tokens) }
    BackHandler(enabled = searching) {
        if (q.isNotEmpty()) q = "" else searching = false
    }
    Column(Modifier.fillMaxSize()) {
        BrandBar({ nav(Dest.Settings) }, extra = {
            if (!searching) {
                RoundIconBtn(Icons.Filled.Search, s("بحث في المذكرات", "Search notes")) { searching = true }
            }
        })
        BigTitle(s("المذكرات", "Notes"))
        if (searching) {
            NoteSearchBar(q, { q = it }) {
                if (q.isNotEmpty()) q = "" else searching = false
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (shown.isEmpty()) {
                item {
                    EmptyLine(
                        if (qd.isNotBlank()) s("لا نتائج", "No results") else s("لا مذكرات بعد", "No notes yet")
                    )
                }
            }
            items(shown) { n ->
              val remove = {
                  db.deleteNote(n.id)
                  delNote = n
                  undoLeft = UndoSeconds
                  bump()
              }
              SwipeToDelete(
                shape = RoundedCornerShape(16.dp),
                onDelete = { remove() }
              ) {
                Box {
                RowMenu(open = noteMenu == n.id, onDismiss = { noteMenu = 0L }) {
                    noteMenu = 0L
                    remove()
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Card,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { nav(Dest.NoteEdit(n.id)) },
                                onLongPress = { noteMenu = n.id }
                            )
                        }
                ) {
                    Box(Modifier.padding(15.dp)) {
                        Column(Modifier.fillMaxWidth()) {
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
                                lineHeight = 21.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                        if (n.pinned) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                tint = Line2,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                            )
                        }
                    }
                }
                }
              }
            }
        }
        val dn = delNote
        if (dn != null && undoLeft > 0) {
            LaunchedEffect(dn.id, undoLeft) {
                kotlinx.coroutines.delay(1000)
                undoLeft = undoLeft - 1
                if (undoLeft == 0) delNote = null
            }
            UndoBar(s("تم مسح المذكرة", "Note deleted")) {
                db.saveNote(dn.copy(id = 0L))
                delNote = null
                undoLeft = 0
                bump()
            }
        }
    }
}

@Composable
fun NoteSearchBar(value: String, onChange: (String) -> Unit, onClose: () -> Unit) {
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        try { fr.requestFocus() } catch (e: Exception) { }
        try { keyboard?.show() } catch (e: Exception) { }
    }
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = Card,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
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
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = Cairo,
                    fontSize = 13.sp,
                    color = Ink,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier.weight(1f).focusRequester(fr),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(
                            s("ابحث في المذكرات", "Search the notes"),
                            color = Grey2,
                            fontSize = 12.5.sp
                        )
                    }
                    inner()
                }
            )
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Card2)
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = s("إغلاق البحث", "Close the search"),
                    tint = Grey2,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun PermissionBanner(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(WarnBg, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = WarnIcon, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(9.dp))
        Text(text, fontSize = 12.sp, color = WarnInk, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun TopBackBar(title: String, onBack: () -> Unit, action: @Composable (() -> Unit)? = null) {
    FixedType {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 18.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundIconBtn(Icons.AutoMirrored.Filled.ArrowBack, s("رجوع", "Back"), onBack)
        Spacer(Modifier.width(2.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        Spacer(Modifier.weight(1f))
        if (action != null) action()
    }
    }
}
