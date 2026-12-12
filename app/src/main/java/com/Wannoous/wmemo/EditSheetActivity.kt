package com.Wannoous.wmemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// The small box the widget's lines open: the item's text ready to edit, its time under it,
// and nothing else. It floats in the middle of the home screen with a see-through window,
// so the launcher stays behind it and no app screen opens underneath.
class EditSheetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // super first, always: returning before it is what crashed the app when the widget's
        // «إضافة» or undo row was tapped (SuperNotCalledException).
        super.onCreate(savedInstanceState)
        // The widget's undo row: put the task he just deleted back and close.
        if (intent?.getBooleanExtra("undo", false) == true) {
            val id = Undo.id(this)
            val title = Undo.title(this)
            if (id != 0L && title.isNotEmpty()) {
                val back = Db(this).saveTask(
                    Task(title = title, dueAt = Undo.due(this))
                )
                Db(this).task(back)?.let { Alarms.schedule(this, it) }
            }
            Undo.clear(this)
            // Rows only: a full rebuild makes the launcher drop its adapter and sit on
            // «جارى التحميل...» for a few seconds, right where the task should reappear.
            WidgetProvider.rowsChanged(this)
            WidgetProvider.pulseUndo(this)
            finish()
            return
        }
        // The widget's «إضافة» row comes through the same template as a task row: it is the add
        // flow, not an editor.
        if (intent?.getBooleanExtra("add", false) == true) {
            startActivity(
                android.content.Intent(this, QuickAddActivity::class.java).apply {
                    putExtra("day", 1)
                }
            )
            finish()
            return
        }
        // No second super call here: calling it twice throws, which is why the editor opened
        // for nobody and the widget tap looked dead.
        val prefs = Prefs(this)
        uiLang.value = resolveLang(prefs.lang)
        val taskId = intent?.getLongExtra("task", 0L) ?: 0L
        val isNote = intent?.getBooleanExtra("note", false) ?: false
        val dark = isDarkNow(this)
        setContent {
            WNotesTheme(dark, isBlackNow(this), prefs.accent) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides
                        if (isEn()) LayoutDirection.Ltr else LayoutDirection.Rtl
                ) {
                    EditSheet(taskId, isNote, intent?.getStringExtra("title")) { finish() }
                }
            }
        }
    }
}

@Composable
private fun EditSheet(taskId: Long, isNote: Boolean, seedTitle: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val db = remember { Db(ctx) }
    val prefs = remember { Prefs(ctx) }
    val original = remember { if (isNote) null else db.task(taskId) }
    // The word he tapped always comes up in the field, even if the row hands over only its
    // text and not a live task id.
    // The field owns its text, its caret and the keyboard's composing region. A plain
    // String here let the Arabic keyboard's word composition be thrown away on every
    // keystroke, so backspace looked like it did nothing.
    var textV by remember {
        mutableStateOf(
            androidx.compose.ui.text.input.TextFieldValue(
                if (isNote) prefs.pinnedNote.trim()
                else original?.title ?: seedTitle ?: ""
            )
        )
    }
    val text = textV.text
    var gone by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(UndoSeconds) }
    val focus = remember { FocusRequester() }
    val blank = text.trim().isEmpty()
    val card = Card
    val ink = Ink
    val grey = Grey2

    fun save() {
        val t = text.trim()
        if (t.isEmpty()) return
        if (isNote) {
            prefs.pinnedNote = t
        } else {
            original?.let { o ->
                db.saveTask(o.copy(title = t))
                Alarms.schedule(ctx, o.copy(title = t))
            }
        }
        WidgetProvider.refreshAll(ctx)
        onClose()
    }

    fun del() {
        if (isNote) {
            prefs.pinnedNote = ""
            WidgetProvider.refreshAll(ctx)
            left = UndoSeconds
            gone = true
        } else {
            // The sheet closes and the task's own row carries the undo: no card left over the
            // screen.
            val o = original
            android.util.Log.i(
                "WMEMO_UNDO",
                "del taskId=" + taskId + " original=" + (o != null) + " isNote=" + isNote
            )
            db.deleteTask(taskId)
            Alarms.cancel(ctx, taskId)
            if (o != null) Undo.put(ctx, o)
            android.util.Log.i(
                "WMEMO_UNDO",
                "after put undoId=" + Undo.id(ctx) + " left=" + Undo.secondsLeft(ctx) +
                    " title=" + Undo.title(ctx)
            )
            // Rows only. A full redraw here was the wrong fix: it rebuilds the RemoteViews,
            // the launcher drops the bound adapter, sits on «جارى التحميل...» for seconds, and
            // the undo row's window was gone before it drew. The list is already bound at this
            // point, so asking it for rows shows the undo row straight away.
            WidgetProvider.rowsChanged(ctx)
            WidgetProvider.pulseUndo(ctx)
            onClose()
        }
    }

    fun undo() {
        if (isNote) {
            prefs.pinnedNote = text.trim()
        } else {
            original?.let { o ->
                db.restoreTask(o)
                Alarms.schedule(ctx, o)
            }
        }
        WidgetProvider.refreshAll(ctx)
        gone = false
    }

    // The same three seconds he asked for everywhere else: the box goes away on its own,
    // and «تراجع» puts the item back while it is still up.
    LaunchedEffect(gone) {
        if (!gone) return@LaunchedEffect
        var n = UndoSeconds
        left = n
        while (n > 0) {
            delay(1000)
            n -= 1
            left = n
        }
        onClose()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() },
        contentAlignment = Alignment.Center
    ) {
        // Every size comes from the screen width, in the proportions of the image he
        // approved: card 92% wide, inner padding and gaps 6.4%, buttons 8.7% high.
        // Fixed dp numbers made the buttons twice his size on a real phone.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val cw = maxWidth
            val side = cw * 0.039f
            val cardR = cw * 0.034f
            val pad = cw * 0.064f
            val gap = cw * 0.064f
            val btnH = cw * 0.087f
            val btnR = btnH / 2
            val fieldR = cw * 0.029f
            val fField = (cw.value * 0.045f).sp
            val fBtn = (cw.value * 0.034f).sp
            val fSmall = (cw.value * 0.031f).sp
            Column(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = side)
                    .clip(RoundedCornerShape(cardR))
                    .background(card)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { }
                    .padding(horizontal = pad, vertical = pad)
            ) {
                if (gone) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isNote) s("تم مسح الملاحظة", "Note cleared") else s("تم حذف المهمة", "Task deleted"),
                            fontSize = fSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = grey
                        )
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { undo() }
                                .padding(horizontal = pad * 0.5f, vertical = pad * 0.35f)
                        ) {
                            Text(
                                s("تراجع", "Undo"),
                                fontSize = fSmall,
                                fontWeight = FontWeight.Bold,
                                color = Blue
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = textV,
                        onValueChange = { textV = it },
                        singleLine = !isNote,
                        maxLines = if (isNote) 4 else 1,
                        shape = RoundedCornerShape(fieldR),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = fField,
                            color = ink,
                            textDirection = if (isEn()) androidx.compose.ui.text.style.TextDirection.Ltr
                            else androidx.compose.ui.text.style.TextDirection.Rtl
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus)
                    )
                    // The shape he picked: «حفظ» full width on top, then «إلغاء» and «حذف»
                    // side by side under it, all pill shaped.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = gap)
                            .height(btnH)
                            .clip(RoundedCornerShape(btnR))
                            .background(if (blank) Blue.copy(alpha = 0.45f) else Blue)
                            .clickable { if (!blank) save() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            s("حفظ", "Save"),
                            fontSize = fBtn,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = gap),
                        horizontalArrangement = Arrangement.spacedBy(gap * 0.7f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(btnH)
                                .clip(RoundedCornerShape(btnR))
                                .border(1.5.dp, Line, RoundedCornerShape(btnR))
                                .clickable { onClose() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                s("إلغاء", "Cancel"),
                                fontSize = fSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = grey
                            )
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(btnH)
                                .clip(RoundedCornerShape(btnR))
                                .border(1.5.dp, RedInk.copy(alpha = 0.55f), RoundedCornerShape(btnR))
                                .clickable { del() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                s("حذف", "Delete"),
                                fontSize = fSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = RedInk
                            )
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!isNote) focus.requestFocus()
    }
}
