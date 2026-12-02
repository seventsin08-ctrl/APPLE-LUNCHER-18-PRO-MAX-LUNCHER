package com.ultimate.launcher.data.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.ultimate.launcher.core.AppGraph

/** Bound by Android only after the user enables notification access for the launcher. */
class LauncherNotificationListener : NotificationListenerService() {
    private val repo get() = AppGraph.get(this).notifications

    override fun onListenerConnected() {
        repo.service = this
        repo.onConnected(runCatching { activeNotifications }.getOrNull())
        AppGraph.get(this).media.refresh()
    }

    override fun onListenerDisconnected() {
        repo.service = null
        repo.onDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = repo.onPosted(sbn)

    override fun onNotificationRemoved(sbn: StatusBarNotification) = repo.onRemoved(sbn)
}
