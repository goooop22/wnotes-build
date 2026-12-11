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
import androidx.compose.foundation.layout.width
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
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        uiLang.value = resolveLang(prefs.lang)
        val taskId = intent?.getLongExtra("task", 0L) ?: 0L
        val isNote = intent?.getBooleanExtra("note", false) ?: false
        val dark = isDarkNow(this)
        setContent {
            WNotesTheme(dark) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides
                        if (isEn()) LayoutDirection.Ltr else LayoutDirection.Rtl
                ) {
                    EditSheet(taskId, isNote) { finish() }
                }
            }
        }
    }
}

@Composable
private fun EditSheet(taskId: Long, isNote: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val db = remember { Db(ctx) }
    val prefs = remember { Prefs(ctx) }
    val original = remember { if (isNote) null else db.task(taskId) }
    var text by remember {
        mutableStateOf(if (isNote) prefs.pinnedNote.trim() else original?.title ?: "")
    }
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
        } else {
            db.deleteTask(taskId)
            Alarms.cancel(ctx, taskId)
        }
        WidgetProvider.refreshAll(ctx)
        left = UndoSeconds
        gone = true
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
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 34.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(card)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            if (gone) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isNote) s("تم مسح الملاحظة", "Note cleared") else s("تم حذف المهمة", "Task deleted"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = grey
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { undo() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            s("تراجع", "Undo"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blue
                        )
                    }
                }
            } else {
                // The × in the corner: the same way out as «إلغاء», for a thumb that looks up.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onClose() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("✕", fontSize = 15.sp, color = Grey)
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = !isNote,
                    maxLines = if (isNote) 4 else 1,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = LocalTextStyle.current.copy(fontSize = 15.sp, color = ink),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                )
                if (!isNote && original != null) {
                    Text(
                        fmtWhen(original),
                        fontSize = 12.sp,
                        color = grey,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                    )
                }
                // His shape: «إلغاء» outlined and «حفظ» filled side by side, and «حذف» in its
                // own red box centred under them, on its own.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.5.dp, Line, RoundedCornerShape(22.dp))
                            .clickable { onClose() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            s("إلغاء", "Cancel"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = grey
                        )
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (blank) Blue.copy(alpha = 0.45f) else Blue)
                            .clickable { if (!blank) save() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            s("حفظ", "Save"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                // The delete box is exactly the size of «حفظ» and «إلغاء»: same height, and
                // half the row minus the gap, so the three read as one set.
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    val half = (maxWidth - 8.dp) / 2
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            Modifier
                                .width(half)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .border(1.5.dp, RedInk.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                                .clickable { del() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                s("حذف", "Delete"),
                                fontSize = 13.sp,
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
