package com.uvindu.linroid.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.uvindu.linroid.network.ConnectionManager

/**
 * Listens for Android status bar notifications and mirrors them to
 * connected KDE Connect Linux devices.
 */
class LinroidNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val status = sbn ?: return
        if (status.packageName == packageName) return
        if (status.isOngoing) return

        val notification = status.notification ?: return
        // Skip Android's summary group notifications to avoid duplicate alerts
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()

        if (title.isBlank() && text.isBlank()) return

        val appName = try {
            val appInfo = packageManager.getApplicationInfo(status.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            status.packageName
        }

        ConnectionManager.getInstance(applicationContext).mirrorNotification(
            id = status.key,
            appName = appName,
            title = title.ifBlank { appName },
            text = text,
            isClearable = status.isClearable,
            timeMillis = status.postTime
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val status = sbn ?: return
        if (status.packageName == packageName) return
        ConnectionManager.getInstance(applicationContext).cancelMirrorNotification(status.key)
    }
}
