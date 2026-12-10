package com.Wannoous.wmemo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap

/**
 * A pinned notification is not only an in-app flag: it is put back on the phone's own
 * notification shade, the way it arrived the first time, and it stays there as an
 * ongoing notification until he unpins it or clears it on purpose.
 */
object Pinned {
    const val CH = "pinned"
    private const val NID = 7

    private fun tag(id: Long) = "pin-$id"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CH) == null) {
            val c = NotificationChannel(
                CH,
                s("الإشعارات المثبتة", "Pinned notifications"),
                NotificationManager.IMPORTANCE_LOW
            )
            c.description = s(
                "الإشعارات التي ثبّتها تبقى في شريط الإشعارات حتى تلغي تثبيتها.",
                "Notifications you pin stay in the notification shade until you unpin them."
            )
            c.setShowBadge(false)
            nm.createNotificationChannel(c)
        }
    }

    /** Whether the app is allowed to post notifications at all on this Android version. */
    fun can(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        }

    /** The app's own notification screen, for the case the runtime dialog cannot cover. */
    fun allowIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)

    private fun appIcon(ctx: Context, pkg: String) =
        try {
            if (pkg.isBlank()) null else ctx.packageManager.getApplicationIcon(pkg).toBitmap(128, 128)
        } catch (e: Exception) {
            null
        }

    private fun openPi(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
        i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        return PendingIntent.getActivity(
            ctx, 9001, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun post(ctx: Context, r: Logged) {
        if (!can(ctx)) return
        ensureChannel(ctx)
        val title = if (r.title.isNotBlank()) r.title else r.appLabel
        val b = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(r.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.text))
            .setSubText(r.appLabel)
            .setLargeIcon(appIcon(ctx, r.pkg))
            .setWhen(r.ts)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openPi(ctx))
        try {
            val n = b.build()
            // Ongoing alone still lets the shade swipe it away on some builds; FLAG_NO_CLEAR
            // keeps it out of the swipe and out of "clear all" until he unpins it.
            n.flags = n.flags or android.app.Notification.FLAG_NO_CLEAR or android.app.Notification.FLAG_ONGOING_EVENT
            NotificationManagerCompat.from(ctx).notify(tag(r.id), NID, n)
        } catch (e: SecurityException) {
        }
    }

    fun cancel(ctx: Context, id: Long) {
        try {
            NotificationManagerCompat.from(ctx).cancel(tag(id), NID)
        } catch (e: Exception) {
        }
    }

    /**
     * Makes the shade match the log: every pinned row is posted, and anything posted
     * earlier whose row is gone (deleted, cleared, auto-cleared) is taken down.
     */
    fun sync(ctx: Context, log: Log, prefs: Prefs) {
        val rows = try {
            log.log()
        } catch (e: Exception) {
            emptyList()
        }
        val pinned = rows.filter { it.pinTs > 0 }
        val pinnedIds = pinned.map { it.id }.toSet()
        val posted = prefs.pinPosted.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
        for (old in posted - pinnedIds) cancel(ctx, old)
        for (r in pinned) post(ctx, r)
        prefs.pinPosted = pinnedIds.joinToString(",")
    }

    fun unpin(ctx: Context, log: Log, prefs: Prefs, id: Long) {
        cancel(ctx, id)
        log.logSetPin(id, 0L)
        val posted = prefs.pinPosted.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet() - id
        prefs.pinPosted = posted.joinToString(",")
    }

    fun pin(ctx: Context, log: Log, prefs: Prefs, r: Logged) {
        log.logSetPin(r.id, System.currentTimeMillis())
        post(ctx, r)
        val posted = prefs.pinPosted.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet() + r.id
        prefs.pinPosted = posted.joinToString(",")
    }
}
