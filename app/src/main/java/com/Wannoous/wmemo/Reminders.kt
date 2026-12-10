package com.Wannoous.wmemo

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class Readiness(
    val notifications: Boolean,
    val exact: Boolean,
    val battery: Boolean
) {
    val ok: Boolean get() = notifications && exact && battery

    fun issues(): List<String> {
        val out = ArrayList<String>()
        if (!notifications) out.add(s("إذن الإشعارات غير مسموح", "Notification permission is not granted"))
        if (!exact) out.add(s("التنبيهات الدقيقة غير مسموحة", "Exact reminders are not allowed"))
        if (!battery) out.add(s("التطبيق مقيّد بتحسين البطارية", "The app is limited by battery optimisation"))
        return out
    }
}

fun readiness(ctx: Context): Readiness {
    val notif = if (Build.VERSION.SDK_INT >= 33) {
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    }
    var exact = true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        exact = am == null || am.canScheduleExactAlarms()
    }
    val pm = ctx.getSystemService(PowerManager::class.java)
    val battery = pm == null || pm.isIgnoringBatteryOptimizations(ctx.packageName)
    return Readiness(notif, exact, battery)
}

fun readinessText(r: Readiness): String =
    if (r.ok) s("الصلاحيات مكتملة: التنبيه يوصل في وقته حتى لو كان التطبيق مغلقاً.", "All permissions are set: the reminder arrives on time even if the app is closed.")
    else s("التنبيه قد يتأخر أو لا يصل: ", "The reminder may be late or may not arrive: ") + r.issues().joinToString(s("، ", ", ")) + "."

/** Opens the screen that fixes the first missing permission. */
fun openFix(ctx: Context, r: Readiness) {
    try {
        when {
            !r.notifications -> ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            !r.exact -> ctx.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName))
            )
            !r.battery -> ctx.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName))
            )
        }
    } catch (e: Exception) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (e2: Exception) {
        }
    }
}

fun askExactAlarmOnce(ctx: Context, prefs: Prefs) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    if (prefs.askedExact) return
    val am = ctx.getSystemService(AlarmManager::class.java) ?: return
    if (am.canScheduleExactAlarms()) {
        prefs.askedExact = true
        return
    }
    prefs.askedExact = true
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
    }
}
