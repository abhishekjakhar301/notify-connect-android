
package com.notifyconnect.app

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

class NotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d("NotifyConnect", "Notification Access Connected")
    }

    override fun onNotificationPosted(
        sbn: StatusBarNotification
    ) {
        // Record app package name only.
        // Notification text and private content are not collected.
        val packageName = sbn.packageName

        Log.d(
            "NotifyConnect",
            "Notification received from: $packageName"
        )
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification
    ) {
        Log.d(
            "NotifyConnect",
            "Notification removed"
        )
    }
}
