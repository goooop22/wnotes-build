package com.Wannoous.wmemo

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object Alarms {
    // Android freezes a channel's sound the moment it is created, so the channel id carries
    // the chosen sound: pick a new sound and a fresh channel is created that really plays it.
    fun channelId(ctx: Context): String {
        val sound = Prefs(ctx).notifSound
        val tag = if (sound.isEmpty()) "default" else Integer.toHexString(sound.hashCode())
        return "reminders_$tag"
    }

    fun ensureChannel(ctx: Context): String {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return channelId(ctx)
        val id = channelId(ctx)
        if (nm.getNotificationChannel(id) == null) {
            val c = NotificationChannel(id, s("تذكير المهام", "Task reminders"), NotificationManager.IMPORTANCE_HIGH)
            c.description = s("تنبيه المهمة في وقتها", "Task reminder at its time")
            c.enableVibration(true)
            val chosen = Prefs(ctx).notifSound
            val uri = if (chosen.isEmpty()) {
                android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            } else {
                android.net.Uri.parse(chosen)
            }
            c.setSound(uri, null)
            c.enableVibration(true)
            nm.createNotificationChannel(c)
            // The old channels made no sound; they go as soon as the new one exists.
            for (old in nm.notificationChannels) {
                if (old.id != id && (old.id == "reminders" || old.id.startsWith("reminders_"))) {
                    nm.deleteNotificationChannel(old.id)
                }
            }
        }
        return id
    }

    /**
     * One real notification on the reminder channel, so he can hear the sound he picked.
     * It is also the only honest way to prove the channel plays what it says it plays.
     */
    fun testNotification(ctx: Context) {
        val ch = ensureChannel(ctx)
        val open = Intent(ctx, MainActivity::class.java)
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val openPi = PendingIntent.getActivity(
            ctx, 9331, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, ch)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(s("صوت الإشعار", "Notification sound"))
            .setContentText(s("كذا هيطلع تنبيه المهمة.", "This is how a task reminder will sound."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(9331, n)
        } catch (e: SecurityException) {
        }
    }

    private fun pi(ctx: Context, code: Int, id: Long, pre: Boolean): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java)
        i.putExtra("id", id)
        i.putExtra("pre", pre)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(ctx, code, i, flags)
    }

    private fun setAt(ctx: Context, code: Int, id: Long, at: Long, pre: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val p = pi(ctx, code, id, pre)
        try {
            var exact = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) exact = am.canScheduleExactAlarms()
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        } catch (e: Exception) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
            } catch (e2: Exception) {
            }
        }
    }

    fun schedule(ctx: Context, t: Task) {
        cancel(ctx, t.id)
        if (t.done || !t.alarm) return
        val now = System.currentTimeMillis()
        if (t.preMin > 0) {
            val at = t.dueAt - t.preMin * 60000L
            if (at > now) setAt(ctx, (t.id * 10 + 1).toInt(), t.id, at, true)
        }
        if (t.dueAt > now) setAt(ctx, (t.id * 10 + 2).toInt(), t.id, t.dueAt, false)
    }

    fun cancel(ctx: Context, id: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        for (k in 1..3) {
            am.cancel(pi(ctx, (id * 10 + k).toInt(), id, k == 1))
        }
    }

    fun snooze(ctx: Context, t: Task, minutes: Int) {
        val at = System.currentTimeMillis() + minutes * 60000L
        setAt(ctx, (t.id * 10 + 3).toInt(), t.id, at, false)
    }
}

fun completeTask(ctx: Context, db: Db, t: Task) {
    if (isRepeating(t.repeat)) {
        // Only today's occurrence is ticked. The task keeps its date, and the alarm moves
        // on to the next occurrence so the series carries on by itself.
        db.setOccDone(t.id, t.dueAt, true)
        Alarms.schedule(ctx, db.advance(t))
    } else {
        db.setDone(t.id, true)
        Alarms.cancel(ctx, t.id)
    }
    WidgetProvider.refreshAll(ctx)
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getLongExtra("id", 0L)
        val db = Db(ctx)
        val t = db.task(id) ?: return
        when (intent.action) {
            "done" -> {
                completeTask(ctx, db, t)
                NotificationManagerCompat.from(ctx).cancel(t.id.toInt())
            }
            "snooze" -> {
                Alarms.snooze(ctx, t, 10)
                NotificationManagerCompat.from(ctx).cancel(t.id.toInt())
            }
            else -> show(ctx, t, intent.getBooleanExtra("pre", false))
        }
    }

    private fun show(ctx: Context, t: Task, pre: Boolean) {
        val ch = Alarms.ensureChannel(ctx)
        val open = Intent(ctx, MainActivity::class.java)
        open.putExtra("task_id", t.id)
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val openPi = PendingIntent.getActivity(
            ctx, (t.id * 10 + 7).toInt(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val donePi = PendingIntent.getBroadcast(
            ctx, (t.id * 10 + 8).toInt(),
            Intent(ctx, ReminderReceiver::class.java).setAction("done").putExtra("id", t.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozePi = PendingIntent.getBroadcast(
            ctx, (t.id * 10 + 9).toInt(),
            Intent(ctx, ReminderReceiver::class.java).setAction("snooze").putExtra("id", t.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (pre) s("بعد ", "in ") + t.preMin + s(" دقائق · ", " min · ") + fmtClock(t.dueAt) else fmtTime(t.dueAt)
        val n = NotificationCompat.Builder(ctx, ch)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(t.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, s("تم", "Done"), donePi)
            .addAction(0, s("تأجيل 10 دقائق", "Snooze 10 minutes"), snoozePi)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(t.id.toInt(), n)
        } catch (e: SecurityException) {
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val db = Db(ctx)
        for (t in db.tasks()) {
            if (!t.done) Alarms.schedule(ctx, t)
        }
        WidgetProvider.refreshAll(ctx)
        Pinned.sync(ctx, Log(ctx), Prefs(ctx))
    }
}
