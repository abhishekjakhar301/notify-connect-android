package com.notifyconnect.app

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotificationListener : NotificationListenerService() {

    // Remembers what was sent a moment ago, so repeated updates are not sent twice.
    private val recent = HashMap<String, Long>()

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        try {
            NotificationListenerService.requestRebind(
                ComponentName(this, NotificationListener::class.java)
            )
        } catch (e: Exception) {
            // Android will reconnect on its own later.
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!Prefs.enabled(this)) return
        if (sbn.packageName == packageName) return

        val note = sbn.notification ?: return

        // Skip group summaries and permanent notifications (music, downloads, etc.)
        if ((note.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((note.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = note.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val small = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = if (big != null && big.isNotBlank()) big else small

        if (title.isBlank() && text.isBlank()) return

        val key = sbn.packageName + "|" + title + "|" + text
        val now = System.currentTimeMillis()
        val last = recent[key]
        if (last != null && now - last < 5000L) return
        if (recent.size > 200) recent.clear()
        recent[key] = now

        Sync.send(this, appLabel(sbn.packageName), sbn.packageName, title, text)
    }

    private fun appLabel(pkg: String): String {
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (e: Exception) {
            pkg
        }
    }
}