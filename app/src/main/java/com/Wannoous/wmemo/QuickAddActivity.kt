package com.Wannoous.wmemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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

// The widget's quick add: a small card over the home screen, the same shape as the
// one in the widget he pointed at. It writes the task and closes straight back.
class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        val dark = isSystemInDarkThemeCompat()
        setContent {
            WNotesTheme(dark) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides
                        if (resolveLang(prefs.lang) == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
                ) {
                    // The widget's day buttons open this card with the day already chosen.
                    QuickAddCard(intent?.getIntExtra("day", 0) ?: 0) { finish() }
                }
            }
        }
    }

    private fun isSystemInDarkThemeCompat(): Boolean {
        val mode = Prefs(this).themeMode
        return when (mode) {
            1 -> false
            2 -> true
            else -> (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
    }
}

@Composable
private fun QuickAddCard(dayOffset: Int = 0, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf("") }
    var completed by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val card = Card
    val ink = Ink
    val grey = Grey2

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .padding(top = 56.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(card)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
                .padding(18.dp)
        ) {
            Text(
                s("إضافة مهمة", "Add task"),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = ink
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; if (it.isNotBlank()) err = false },
                placeholder = { Text(s("عنوان المهمة", "Task title"), fontSize = 14.sp, color = grey) },
                singleLine = true,
                isError = err,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .focusRequester(focus)
            )
            if (err) {
                Text(
                    s("اكتب عنوان المهمة", "Write the task title"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RedInk,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (completed) BlueSoft else Card2)
                        .clickable { completed = !completed }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        s("مكتملة", "Completed"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (completed) Blue else grey
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Card2)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (dayOffset == 1) s("غداً", "Tomorrow") else s("اليوم", "Today"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .clickable { onClose() }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(s("إلغاء", "Cancel"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = grey)
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Blue)
                        .clickable {
                            val t = title.trim()
                            if (t.isEmpty()) {
                                err = true
                            } else {
                                Db(ctx).saveTask(
                                    Task(
                                        title = t,
                                        dueAt = if (dayOffset == 0) System.currentTimeMillis()
                                        else addDays(System.currentTimeMillis(), dayOffset),
                                        done = completed
                                    )
                                )
                                WidgetProvider.refreshAll(ctx)
                                onClose()
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                ) {
                    Text(
                        s("حفظ", "Save"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
