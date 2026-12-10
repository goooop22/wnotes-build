package com.Wannoous.wmemo

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** First-run flow: the only place permissions are asked for up front. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var tick by remember { mutableStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val r = remember(tick) { readiness(ctx) }
    val notifAccess = remember(tick) { hasNotifAccess(ctx) }
    val anyMissing = !r.notifications || !r.exact || !r.battery || !notifAccess
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(28.dp))
            Box(
                Modifier
                    .size(52.dp)
                    .background(Blue, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("W", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(
                s("مرحباً في W Memo", "Welcome to W Memo"),
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Ink,
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                if (anyMissing) s("بعض الصلاحيات مطلوبة قبل البدء. يمكنك السماح بها الآن أو تركها، وسنسألك عنها عند الحاجة فقط.", "Some permissions are needed before you start. You can allow them now or leave them; we only ask when they are needed.")
                else s("كل شيء جاهز. ابدأ الاستخدام.", "Everything is ready. Start using the app."),
                fontSize = 13.sp,
                color = Grey,
                lineHeight = 22.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
            )

            if (!r.notifications) PermissionCard(
                Icons.Filled.Notifications,
                s("الإشعارات", "Notifications"),
                s("لكي يصل التذكير في وقته.", "So the reminder arrives on time."),
                r.notifications,
                s("السماح", "Allow")
            ) {
                if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                else openFix(ctx, r)
            }
            if (!r.exact) {
            Spacer(Modifier.height(9.dp))
            PermissionCard(
                Icons.Filled.Timer,
                s("التنبيهات الدقيقة", "Exact reminders"),
                s("قد يؤخر أندرويد التذكير بدونها.", "Without it Android may delay the reminder."),
                r.exact,
                s("السماح", "Allow")
            ) {
                try {
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName))
                    )
                } catch (e: Exception) {
                }
            }
            }
            if (!r.battery) {
            Spacer(Modifier.height(9.dp))
            PermissionCard(
                Icons.Filled.BatteryAlert,
                s("تحسين البطارية", "Battery optimisation"),
                s("قد يمنع توفير البطارية التنبيه والتطبيق مغلق.", "Battery saving may block the reminder while the app is closed."),
                r.battery,
                s("السماح", "Allow")
            ) {
                try {
                    ctx.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + ctx.packageName)
                        )
                    )
                } catch (e: Exception) {
                }
            }
            }
            if (!notifAccess) {
            Spacer(Modifier.height(9.dp))
            PermissionCard(
                Icons.Filled.NotificationsActive,
                s("سجل الإشعارات", "Notification log"),
                s("صلاحية «الوصول إلى الإشعارات» لكي تظهر إشعارات تطبيقاتك في مكان واحد.", "The «notification access» permission, so your apps' notifications appear in one place."),
                notifAccess,
                s("فتح الإعدادات", "Open settings")
            ) {
                try {
                    ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                } catch (e: Exception) {
                }
            }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                s("إذا تركت صلاحية سجل الإشعارات، يبقى السجل فارغاً، ويمكنك تفعيلها لاحقاً من تبويب الإشعارات.", "If you skip notification access, the log stays empty; you can enable it later from the Notifications tab."),
                fontSize = 11.5.sp,
                color = Grey2,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(18.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp)
                .height(50.dp)
                .background(Blue, RoundedCornerShape(16.dp))
                .clickable {
                    prefs.onboarded = true
                    onDone()
                },
            contentAlignment = Alignment.Center
        ) {
            Text(s("ابدأ الاستخدام", "Start using the app"), color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    sub: String,
    granted: Boolean,
    action: String,
    onClick: () -> Unit
) {
    Surface(shape = RoundedCornerShape(18.dp), color = Card, shadowElevation = 1.dp) {
        Row(
            Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .background(if (granted) Green.copy(alpha = 0.12f) else BlueSoft, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (granted) Icons.Filled.Check else icon,
                    contentDescription = null,
                    tint = if (granted) Green else Blue,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(sub, fontSize = 11.5.sp, color = Grey2, lineHeight = 18.sp, modifier = Modifier.padding(top = 1.dp))
            }
            if (granted) {
                Text(s("مسموح", "Allowed"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Green)
            } else {
                Text(
                    action,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier
                        .clickable { onClick() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}
