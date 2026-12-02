package com.ultimate.launcher.data.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Bundle
import android.provider.Settings
import android.service.notification.StatusBarNotification
import com.ultimate.launcher.data.db.NotificationLogDao
import com.ultimate.launcher.data.db.NotificationLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NotifAction(val title: String, val intent: PendingIntent?, val remoteInput: RemoteInput?)

data class LauncherNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val subText: String,
    val postTime: Long,
    val isOngoing: Boolean,
    val isClearable: Boolean,
    val category: String?,
    val priority: Int,
    val isSilent: Boolean,
    val progress: Int,
    val progressMax: Int,
    val progressIndeterminate: Boolean,
    val picture: Bitmap?,
    val largeIcon: Icon?,
    val contentIntent: PendingIntent?,
    val actions: List<NotifAction>,
    val groupKey: String,
    val isGroupSummary: Boolean,
    val chronometerBase: Long,
    val usesChronometer: Boolean,
) {
    val hasProgress get() = progressMax > 0 || progressIndeterminate
}

/**
 * In-memory mirror of the notifications posted to [LauncherNotificationListener]. Only populated
 * when the user grants notification access in Android settings. Nothing is sent off-device.
 */
class NotificationRepository(private val context: Context, private val logDao: NotificationLogDao, private val scope: CoroutineScope) {
    private val _active = MutableStateFlow<List<LauncherNotification>>(emptyList())
    val active: StateFlow<List<LauncherNotification>> = _active.asStateFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    /** Unread badge counts per package. */
    private val _badges = MutableStateFlow<Map<String, Int>>(emptyMap())
    val badges: StateFlow<Map<String, Int>> = _badges.asStateFlow()

    /** Latest posted notification (used by Dynamic Island for transient alerts). */
    private val _latest = MutableStateFlow<LauncherNotification?>(null)
    val latest: StateFlow<LauncherNotification?> = _latest.asStateFlow()

    var historyEnabled: Boolean = false
    var blacklist: Set<String> = emptySet()

    internal var service: LauncherNotificationListener? = null

    fun isAccessGranted(): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val me = ComponentName(context, LauncherNotificationListener::class.java)
        return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun listenerComponent() = ComponentName(context, LauncherNotificationListener::class.java)

    fun accessSettingsIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    internal fun onConnected(sbns: Array<StatusBarNotification>?) {
        _connected.value = true
        _active.value = sbns.orEmpty().mapNotNull { map(it) }.sortedByDescending { it.postTime }
        recomputeBadges()
    }

    internal fun onDisconnected() {
        _connected.value = false
        _active.value = emptyList()
        recomputeBadges()
    }

    internal fun onPosted(sbn: StatusBarNotification) {
        val n = map(sbn) ?: return
        _active.value = (listOf(n) + _active.value.filter { it.key != n.key }).sortedByDescending { it.postTime }
        recomputeBadges()
        if (!n.isGroupSummary) _latest.value = n
        if (historyEnabled && !n.isOngoing && !n.isGroupSummary && n.packageName !in blacklist) {
            scope.launch(Dispatchers.IO) {
                logDao.insert(NotificationLogEntity(key = n.key, pkg = n.packageName, appLabel = n.appLabel, title = n.title, text = n.text, postTime = n.postTime))
                logDao.prune(System.currentTimeMillis() - 30L * 24 * 3600 * 1000)
            }
        }
    }

    internal fun onRemoved(sbn: StatusBarNotification) {
        _active.value = _active.value.filter { it.key != sbn.key }
        recomputeBadges()
    }

    private fun recomputeBadges() {
        _badges.value = _active.value.filter { !it.isOngoing && !it.isGroupSummary }.groupingBy { it.packageName }.eachCount()
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    @Suppress("DEPRECATION")
    private fun map(sbn: StatusBarNotification): LauncherNotification? {
        val n = sbn.notification ?: return null
        val e: Bundle = n.extras ?: Bundle()
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = (e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        val picture = runCatching { e.getParcelable<Bitmap>(Notification.EXTRA_PICTURE) }.getOrNull()
        return LauncherNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            appLabel = appLabel(sbn.packageName),
            title = title,
            text = text,
            subText = e.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString() ?: "",
            postTime = sbn.postTime,
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            category = n.category,
            priority = n.priority,
            isSilent = n.priority <= Notification.PRIORITY_LOW,
            progress = e.getInt(Notification.EXTRA_PROGRESS, 0),
            progressMax = e.getInt(Notification.EXTRA_PROGRESS_MAX, 0),
            progressIndeterminate = e.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false),
            picture = picture,
            largeIcon = n.getLargeIcon(),
            contentIntent = n.contentIntent,
            actions = n.actions.orEmpty().map { a -> NotifAction(a.title?.toString() ?: "", a.actionIntent, a.remoteInputs?.firstOrNull { it.allowFreeFormInput }) },
            groupKey = sbn.groupKey ?: sbn.key,
            isGroupSummary = (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0,
            chronometerBase = n.`when`,
            usesChronometer = e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false),
        )
    }

    // ---- actions (only work while the listener is bound) ----

    fun dismiss(key: String) { runCatching { service?.cancelNotification(key) } }

    fun dismissAll() { runCatching { service?.cancelAllNotifications() } }

    fun snooze(key: String, millis: Long) { runCatching { service?.snoozeNotification(key, millis) } }

    fun open(n: LauncherNotification): Boolean = runCatching { n.contentIntent?.send(); true }.getOrDefault(false)

    fun runAction(a: NotifAction): Boolean = runCatching { a.intent?.send(); true }.getOrDefault(false)

    /** Sends an inline reply through the notification's own RemoteInput action. */
    fun reply(a: NotifAction, text: String): Boolean {
        val ri = a.remoteInput ?: return false
        val pi = a.intent ?: return false
        return runCatching {
            val intent = Intent()
            val results = Bundle().apply { putCharSequence(ri.resultKey, text) }
            RemoteInput.addResultsToIntent(arrayOf(ri), intent, results)
            pi.send(context, 0, intent)
            true
        }.getOrDefault(false)
    }

    fun clearLatest() { _latest.value = null }
}
