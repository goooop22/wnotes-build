package com.Wannoous.wnotes

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotifListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val s = sbn ?: return
        try {
            if (s.packageName == packageName) return
            val prefs = Prefs(this)
            if (prefs.excluded().contains(s.packageName)) return
            val n = s.notification ?: return
            val flags = n.flags
            if (flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return
            val ex = n.extras
            val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            var text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            if (text.isEmpty()) {
                val big = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
                if (big.isNotEmpty()) text = big
            }
            if (title.isEmpty() && text.isEmpty()) return
            val log = Log(this)
            log.logInsert(s.packageName, label(s.packageName), title, text, s.postTime, s.key ?: "")
            log.logTrim(500)
        } catch (e: Exception) {
        }
    }

    private fun label(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (e: Exception) {
            pkg
        }
    }
}
