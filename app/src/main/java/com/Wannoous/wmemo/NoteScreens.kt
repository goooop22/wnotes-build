package com.Wannoous.wmemo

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun countMatches(text: String, q: String): Int {
    if (q.isBlank()) return 0
    var i = 0
    var n = 0
    while (true) {
        val k = text.indexOf(q, i, ignoreCase = true)
        if (k < 0) break
        n++
        i = k + q.length
    }
    return n
}

private fun highlight(text: String, q: String, active: Int, hl: Color, hlActive: Color): AnnotatedString {
    if (q.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var i = 0
        var n = 0
        while (true) {
            val k = text.indexOf(q, i, ignoreCase = true)
            if (k < 0) break
            addStyle(
                SpanStyle(background = if (n == active) hlActive else hl),
                k,
                k + q.length
            )
            n++
            i = k + q.length
        }
    }
}

@Composable
fun NoteEditScreen(db: Db, id: Long, onBack: () -> Unit, onSaved: () -> Unit) {
    val existing = remember(id) { if (id == 0L) null else db.note(id) }
    // The fields own their text, caret and the keyboard's composing region.
    var titleV by remember {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(existing?.title ?: ""))
    }
    var bodyV by remember {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(existing?.body ?: ""))
    }
    val title = titleV.text
    val body = bodyV.text
    var pinned by remember { mutableStateOf(existing?.pinned ?: false) }
    var showDelete by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }
    var findOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var hit by remember { mutableIntStateOf(0) }
    val total = countMatches(body, query)
    // One tap on the search icon is the whole gesture: the field takes focus and the
    // keyboard comes up by itself, so the search starts on the next letter he types.
    val findFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(findOpen) {
        if (findOpen) {
            try { findFocus.requestFocus() } catch (e: Exception) { }
            try { keyboard?.show() } catch (e: Exception) { }
        } else {
            try { keyboard?.hide() } catch (e: Exception) { }
        }
    }

    // Saving from the حفظ button needs a title, and says so on the field when it is
    // missing. Leaving the editor is not a save attempt: it keeps what he typed and goes.
    val store = {
        if (title.isNotBlank()) db.saveNote(Note(existing?.id ?: 0L, title.trim(), body, pinned))
    }
    val save = {
        titleError = title.isBlank()
        if (title.isNotBlank()) {
            store()
            onSaved()
        }
    }
    val leave = {
        store()
        onSaved()
    }

    Column(Modifier.fillMaxSize()) {
        TopBackBar(s("المذكرة", "Note"), { leave() }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconBtn(Icons.Filled.Search, s("بحث داخل المذكرة", "Search in the note")) { findOpen = !findOpen }
                TextButton(onClick = { save() }) {
                    Text(s("حفظ", "Save"), color = Blue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }

        if (findOpen) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Card,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    androidx.compose.foundation.text.BasicTextField(
                        value = query,
                        onValueChange = { query = it; hit = 0 },
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = Cairo, fontSize = 13.sp, color = Ink,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.weight(1f).focusRequester(findFocus),
                        decorationBox = { inner ->
                            if (query.isEmpty()) Text(s("ابحث داخل المذكرة", "Search in the note"), color = Grey2, fontSize = 12.5.sp)
                            inner()
                        }
                    )
                    Text(
                        if (query.isBlank()) "" else (if (total == 0) s("لا نتائج", "No results") else (hit + 1).toString() + s(" من ", " of ") + total),
                        fontSize = 11.sp,
                        color = Grey2,
                        fontWeight = FontWeight.SemiBold
                    )
                    RoundIconBtn(Icons.Filled.ExpandLess) {
                        if (total > 0) hit = (hit - 1 + total) % total
                    }
                    RoundIconBtn(Icons.Filled.ExpandMore) {
                        if (total > 0) hit = (hit + 1) % total
                    }
                    RoundIconBtn(Icons.Filled.Close) { findOpen = false; query = "" }
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 30.dp)
            ) {
                item {
                    Text(
                        if (title.isBlank()) s("بلا عنوان", "Untitled") else title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    Text(
                        highlight(body, query, hit, Hl, HlActive),
                        fontSize = 14.5.sp,
                        lineHeight = 30.sp,
                        color = Ink2
                    )
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                OutlinedTextField(
                    value = titleV,
                    onValueChange = { titleV = it; if (it.text.isNotBlank()) titleError = false },
                    textStyle = androidx.compose.material3.LocalTextStyle.current.copy(
                        textDirection = if (isEn()) androidx.compose.ui.text.style.TextDirection.Ltr
                        else androidx.compose.ui.text.style.TextDirection.Rtl
                    ),
                    placeholder = {
                        Text(
                            s("عنوان المذكرة", "Note title"),
                            color = if (titleError) RedInk else Grey2,
                            fontSize = 14.sp
                        )
                    },
                    singleLine = true,
                    isError = titleError,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                if (titleError) {
                    Text(
                        s("اكتب عنوان المذكرة", "Write the note title"),
                        color = RedInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp, top = 5.dp)
                    )
                }
                OutlinedTextField(
                    value = bodyV,
                    onValueChange = { bodyV = it },
                    textStyle = androidx.compose.material3.LocalTextStyle.current.copy(
                        textDirection = if (isEn()) androidx.compose.ui.text.style.TextDirection.Ltr
                        else androidx.compose.ui.text.style.TextDirection.Rtl
                    ),
                    placeholder = { Text(s("اكتب هنا...", "Write here..."), color = Grey2, fontSize = 14.sp) },
                    shape = RoundedCornerShape(16.dp),
                    // A fixed box, the height he approved with the keyboard open. It does not
                    // grow with the text and does not stretch to fill the screen; long text
                    // scrolls inside it.
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .padding(top = 10.dp, bottom = 10.dp)
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(if (pinned) BlueSoft else Card2, RoundedCornerShape(50))
                            .clickable { pinned = !pinned }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            if (pinned) s("مثبتة في الأعلى", "Pinned at the top") else s("تثبيت المذكرة", "Pin the note"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pinned) Blue else Grey
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (existing != null) {
                        Box(
                            modifier = Modifier
                                .background(RedBg, RoundedCornerShape(50))
                                .clickable { showDelete = true }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(s("حذف المذكرة", "Delete the note"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = RedInk)
                        }
                    }
                }
            }
        }
    }

    if (showDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            confirmButton = {
                TextButton(onClick = {
                    db.deleteNote(existing.id)
                    showDelete = false
                    onSaved()
                }) { Text(s("حذف", "Delete"), color = RedInk, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text(s("إلغاء", "Cancel"), color = Grey) }
            },
            title = { DlgTitle(s("حذف المذكرة؟", "Delete the note?")) },
            text = {
                Text(
                    s("سيتم حذف المذكرة نهائياً.", "The note will be deleted for good."),
                    fontSize = 13.sp,
                    color = Grey
                )
            }
        )
    }
}
