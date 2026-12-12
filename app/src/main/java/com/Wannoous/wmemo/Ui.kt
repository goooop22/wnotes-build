package com.Wannoous.wmemo

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle

sealed interface Dest {
    data object Root : Dest
    data class TaskEdit(val id: Long) : Dest
    data class TaskDetail(val id: Long) : Dest
    data class NoteEdit(val id: Long) : Dest
    data object Search : Dest
    data object Cats : Dest
    data object LogSettings : Dest
    data object Backup : Dest
    data object Settings : Dest
    data object Appearance : Dest
    data object Language : Dest
    data class NotifDetail(val id: Long) : Dest
    data object AppOrder : Dest
    data object NotifAccess : Dest
    data object Battery : Dest
    data object Dev : Dest
}

/** Keeps a region at the user's system text size, so the chrome never grows with the content setting. */
@Composable
fun FixedType(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, 1f)) { content() }
}


/**
 * The header wordmark: silver metal with a white shine sweeping across it.
 * The shine runs in the draw phase, so it costs a redraw and never recomposes the bar.
 */
@Composable
fun Wordmark() {
    val dark = LocalDark.current
    // Light theme uses a darker metal so the word still reads on the near-white bar.
    val deep = if (dark) Color(0xFF9AA4B6) else Color(0xFF79839B)
    val light = if (dark) Color(0xFFE7ECF5) else Color(0xFFAEB8C9)
    val edge = if (dark) Color(0xFF6C7688) else Color(0xFF4E5768)
    val t = rememberInfiniteTransition(label = "wordmark")
    val phase by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "shine"
    )
    Text(
        "W Memo",
        style = TextStyle(
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        ),
        maxLines = 1,
        softWrap = false,
        // The offscreen layer is what keeps the metal inside the letters. Without it
        // SrcAtop blends with whatever is already on screen, so the whole rectangle
        // gets painted and the wordmark reads as a white smear instead of a word.
        modifier = Modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
            drawContent()
            val w = size.width
            val h = size.height
            val metal = Brush.linearGradient(
                colors = listOf(edge, deep, light, Color.White, light, deep, edge),
                start = Offset(0f, 0f),
                end = Offset(0f, h)
            )
            drawRect(brush = metal, blendMode = BlendMode.SrcAtop)
            val x = -w * 0.6f + phase * (w * 2.2f)
            val band = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0f),
                    Color.White.copy(alpha = 0.20f),
                    Color.White.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.20f),
                    Color.White.copy(alpha = 0f)
                ),
                start = Offset(x - w * 0.22f, 0f),
                end = Offset(x + w * 0.22f, 0f)
            )
            drawRect(brush = band, blendMode = BlendMode.SrcAtop)
        }
    )
}

@Composable
fun BrandBar(
    onSettings: () -> Unit,
    extra: @Composable (() -> Unit)? = null,
    icon: ImageVector = Icons.Filled.Settings,
    desc: String = s("الإعدادات", "Settings")
) {
    FixedType {
    // The wordmark gets a row of its own: a fixed minimum height so the gear and the
    // wordmark share one line, and enough top and bottom room that the row never
    // touches the status bar and the title below never runs into it, at any font size.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Wordmark()
        Spacer(Modifier.weight(1f))
        if (extra != null) extra()
        RoundIconBtn(icon, desc, onSettings)
    }
    }
}

@Composable
fun SwipeToDelete(
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    holdOpen: Boolean = false,
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    // A swipe only becomes a delete on a deliberate drag: nothing moves for the
    // first stretch, the row returns if he lets go early, and it only goes when
    // the drag passes most of the row's width.
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val widthPx = remember { mutableFloatStateOf(1f) }
    val dx = remember { mutableFloatStateOf(0f) }
    val armed = remember { mutableStateOf(false) }
    val deadZone = with(density) { 48.dp.toPx() }
    val travel = remember { mutableFloatStateOf(0f) }
    // Held open: the row parks over a fixed strip so he can look at it and tap the trash
    // himself, instead of the drag deleting by itself once it passes a threshold.
    val openPx = with(density) { 92.dp.toPx() }

    fun settle(to: Float, then: () -> Unit = {}) {
        val from = dx.floatValue
        scope.launch {
            val a = Animatable(from)
            a.animateTo(to, tween(170)) { dx.floatValue = value }
            then()
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { widthPx.floatValue = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        travel.floatValue = 0f
                        armed.value = false
                    },
                    onDragEnd = {
                        val w = widthPx.floatValue
                        // Dragging to the left slides the row out and opens the red trash strip
                        // behind it on the right; it only deletes once the drag passes most of
                        // the row's width.
                        val went = dx.floatValue
                        if (holdOpen) {
                            // He wants the swipe itself to delete: no parking a red button to
                            // tap afterwards. Past a short drag the row slides out and goes,
                            // with the undo bar to bring it back.
                            if (-went > w * 0.28f) {
                                settle(-w) {
                                    onDelete()
                                    dx.floatValue = 0f
                                }
                            } else {
                                settle(0f)
                            }
                        } else if (-went > w * 0.62f) {
                            settle(-w) {
                                onDelete()
                                dx.floatValue = 0f
                            }
                        } else {
                            settle(0f)
                        }
                        travel.floatValue = 0f
                        armed.value = false
                    },
                    onDragCancel = {
                        settle(0f)
                        travel.floatValue = 0f
                        armed.value = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        travel.floatValue = travel.floatValue + kotlin.math.abs(dragAmount)
                        if (!armed.value && travel.floatValue >= deadZone) {
                            armed.value = true
                        }
                        if (armed.value) {
                            change.consume()
                            dx.floatValue = (dx.floatValue + dragAmount).coerceIn(-widthPx.floatValue, 0f)
                        }
                    }
                )
            }
    ) {
        // The trash sits on the side the row uncovers, which is the right edge for a
        // leftward drag. It is pinned in LTR so its place does not flip with the app's
        // direction, and it is drawn on the red itself rather than inside the row.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(RedSolid, shape)
                    .then(if (holdOpen) Modifier.clickable { onDelete() } else Modifier),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (holdOpen) {
                    // A full-height red strip with the white trash centred on it, the way the
                    // app he pointed at does it. The row parks over it and stays readable.
                    Box(
                        Modifier
                            .width(92.dp)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = s("مسح الإشعار", "Delete notification"),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    Row(
                        Modifier.padding(end = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(s("مسح", "Clear"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
        Box(
            Modifier.absoluteOffset { IntOffset(dx.floatValue.roundToInt(), 0) }
        ) { content() }
    }
}

// The pickers come up as a bar anchored to the bottom edge, full width, with the same
// chips as the rest of the editor. Nothing floats in the middle of the screen.
@Composable
fun BottomSheet(
    title: String,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    androidx.compose.ui.window.Popup(
        alignment = Alignment.BottomCenter,
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(
            focusable = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Card, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 24.dp)
        ) {
            Text(
                title,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Ink,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            content()
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    s("إلغاء", "Cancel"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Grey,
                    modifier = Modifier
                        .clickable { onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    s("تم", "Done"),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .clickable { onDone() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

// A delete made inside an editor is handed to the list behind it, so the same undo
// bar offers «تراجع» there.
object UndoBus {
    var task by mutableStateOf<Task?>(null)
    var stamp by mutableIntStateOf(0)
}

// How long the undo bar stays and its «تراجع» keeps working.
// How long the undo stays tappable. Three seconds looked right on paper and was not: a
// launcher rebuilds its widget a moment after the delete, so on a real phone the row could
// be gone before it was ever drawn. Eight seconds leaves room for that rebuild and still
// ends on its own.
const val UndoSeconds = 8

// One rule for every text field: the paragraph takes its direction from its own first strong
// letter. Arabic types right to left, a number types left to right, and the caret sits on the
// side the next character will land on. Forcing the whole field to RTL put the caret on the
// wrong side of a number, so backspace looked dead.
val fieldDirection = androidx.compose.ui.text.style.TextDirection.Content

@Composable
fun UndoBar(text: String, onUndo: () -> Unit) {
    Row(
        // Lifted clear of the floating button and the bottom bar, so the bar and its
        // «تراجع» action are never covered.
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 84.dp)
            .background(Card2, RoundedCornerShape(13.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, fontSize = 12.sp, color = Ink2, modifier = Modifier.weight(1f))
        Text(
            s("تراجع", "Undo"),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Blue,
            modifier = Modifier
                .clickable { onUndo() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

// The undo as he approved it: the task's own row, its title dimmed on one side, «تراجع» in
// the accent colour on the other, and a thin line under it that shortens with the seconds.
@Composable
fun UndoRow(title: String, left: Int, total: Int, onUndo: () -> Unit) {
    val fraction = if (total <= 0) 1f else (left.toFloat() / total).coerceIn(0f, 1f)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(Card2)
            .clickable { onUndo() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                fontSize = 13.5.sp,
                color = Grey2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                s("تراجع", "Undo"),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = Blue,
                modifier = Modifier.padding(start = 10.dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(50))
                .background(Grey2.copy(alpha = 0.25f))
        )
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(2.dp)
                .clip(RoundedCornerShape(50))
                .background(Blue)
        )
    }
}

@Composable
fun RoundIconBtn(icon: ImageVector, desc: String? = null, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = Ink2, modifier = Modifier.size(21.dp))
    }
}

@Composable
fun BigTitle(title: String, sub: String? = null) {
    FixedType {
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Ink)
            if (sub != null) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Grey, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
fun SectHeader(title: String, count: Int, red: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Ink2)
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .background(if (red) RedBg else BlueSoft, RoundedCornerShape(50))
                .padding(horizontal = 7.dp, vertical = 1.dp)
        ) {
            Text(
                "" + count,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (red) RedInk else Blue
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .height(1.dp)
                .weight(1f)
                .background(Line)
        )
    }
}

@Composable
fun TaskCard(
    t: Task,
    cat: Cat?,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    done: Boolean = t.done
) {
    val overdue = !done && t.dueAt < System.currentTimeMillis()
    // The tick lands with a small pop so he can see the tap registered.
    val pop by animateFloatAsState(if (done) 1f else 0.86f, spring(dampingRatio = 0.4f, stiffness = 900f), label = "donePop")
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (overdue) RedBg else Card,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onLongPress == null) Modifier.clickable { onClick() }
                else Modifier.pointerInput(Unit) {
                    detectTapGestures(onTap = { onClick() }, onLongPress = { onLongPress() })
                }
            )
    ) {
        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer(scaleX = pop, scaleY = pop)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = when {
                            done -> Blue
                            overdue -> RedInk
                            else -> Line2
                        },
                        shape = CircleShape
                    )
                    .background(if (done) Blue else Color.Transparent)
                    .clickable { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    t.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        done -> Grey2
                        overdue -> RedInk
                        else -> Ink
                    },
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.padding(top = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (t.alarm) Icons.Filled.NotificationsActive else Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = if (overdue) RedInk else if (t.alarm) Amber else Grey2,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        fmtWhen(t),
                        fontSize = 11.5.sp,
                        color = if (overdue) RedInk else Grey,
                        fontWeight = FontWeight.Medium
                    )
                    if (t.repeat != "none") {
                        Spacer(Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .background(BlueSoft, RoundedCornerShape(50))
                                .padding(horizontal = 7.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Repeat, contentDescription = null,
                                tint = Blue, modifier = Modifier.size(11.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                repeatLabel(t.repeat),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Blue,
                                maxLines = 1
                            )
                        }
                    }
                    if (cat != null) {
                        Spacer(Modifier.width(6.dp))
                        CatChip(cat)
                    }
                }
            }
        }
    }
}

@Composable
fun CatChip(cat: Cat) {
    val c = Color(cat.color)
    Row(
        modifier = Modifier
            .background(c.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(5.dp)
                .background(c, CircleShape)
        )
        Spacer(Modifier.width(4.dp))
        Text(cat.name, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = c)
    }
}

@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    sub: String? = null,
    tint: Color = Blue,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Card,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(tint.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sub != null) {
                    Text(sub, fontSize = 11.5.sp, color = Grey2, modifier = Modifier.padding(top = 1.dp))
                }
            }
            if (trailing != null) trailing()
        }
    }
}

@Composable
fun SegRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Card, shadowElevation = 1.dp) {
        Row(Modifier.padding(7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            options.forEachIndexed { i, label ->
                val on = i == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(33.dp)
                        .background(if (on) Blue else Color.Transparent, RoundedCornerShape(11.dp))
                        .clickable { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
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
fun DlgTitle(text: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val avail = constraints.maxWidth.toFloat()
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        val size = remember(text, avail) {
            var s = 20f
            var picked = 12f
            while (s >= 12f) {
                val r = measurer.measure(
                    text = AnnotatedString(text),
                    style = style.copy(fontSize = s.sp),
                    maxLines = 1,
                    softWrap = false
                )
                if (r.size.width <= avail) { picked = s; break }
                s -= 0.5f
            }
            picked
        }
        Text(
            text,
            style = style.copy(fontSize = size.sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(
        text,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        color = Grey2,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 5.dp)
    )
}

@Composable
fun FieldRow(text: String, icon: ImageVector?, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Card,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(9.dp))
            }
            Text(text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        }
    }
}

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit) {
    FixedType {
    Surface(color = Card) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Line)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabItem(s("المهام", "Tasks"), Icons.Filled.TaskAlt, tab == 0) { onTab(0) }
                TabItem(s("المذكرات", "Notes"), Icons.Filled.EditNote, tab == 1) { onTab(1) }
                TabItem(s("الإشعارات", "Notifications"), Icons.Filled.Notifications, tab == 2) { onTab(2) }
            }
        }
    }
    }
}

@Composable
private fun TabItem(label: String, icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(86.dp)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(30.dp)
                .background(if (on) BlueSoft else Color.Transparent, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (on) Blue else Grey2, modifier = Modifier.size(24.dp))
        }
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (on) Blue else Grey2,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/**
 * A scroll position that outlives the screen. Every page in the app is one composable in a
 * `when`, so leaving a page throws its scroll state away; this keeps the offset per page and
 * puts it back when the page returns, so coming back from a sub-page lands where he left off.
 */
object ScrollMemo {
    private val offsets = HashMap<String, Int>()
    fun get(key: String): Int = offsets[key] ?: 0
    fun put(key: String, value: Int) { offsets[key] = value }
}

@Composable
fun rememberedScroll(key: String): androidx.compose.foundation.ScrollState {
    val st = remember { androidx.compose.foundation.ScrollState(0) }
    LaunchedEffect(key) {
        val saved = ScrollMemo.get(key)
        if (saved > 0) st.scrollTo(saved)
    }
    DisposableEffect(key) {
        onDispose { ScrollMemo.put(key, st.value) }
    }
    return st
}


/**
 * A row of separate chips instead of one squeezed track: real gaps, at most three to a row,
 * so the choices never run into each other. Used where the list can be long.
 */
@Composable
fun ChipSegments(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        options.chunked(3).forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEachIndexed { i, label ->
                    val index = rowIndex * 3 + i
                    val on = index == selected
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) Blue else Card)
                            .clickable { onSelect(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (on) Color.White else ChipInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Keeps the last, shorter row lined up with the rows above it.
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}


/**
 * One strip that scrolls sideways instead of wrapping: the choices keep their full words and
 * the next one peeks in at the edge, so a long list never crowds the page.
 */
@Composable
fun ChipStrip(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) Blue else Card)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) Color.White else ChipInk,
                    maxLines = 1
                )
            }
        }
    }
}
