package com.ultimate.launcher.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Item container identifiers. Positive values are the id of a parent folder or stack item. */
object Containers {
    const val DESKTOP = -100L
    const val DOCK = -101L
}

/** Item types stored in [ItemEntity.type]. */
object ItemType {
    const val APP = 0
    const val FOLDER = 1
    const val APP_WIDGET = 2
    const val CUSTOM_WIDGET = 3
    const val SHORTCUT = 4
    const val STACK = 5
}

@Serializable
@Entity(tableName = "pages")
data class PageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val position: Int,
    val name: String = "",
    val hidden: Boolean = false,
    val isDefault: Boolean = false,
)

@Serializable
@Entity(
    tableName = "items",
    indices = [Index("container"), Index("pageId"), Index("packageName")],
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: Int,
    val container: Long,
    val pageId: Long = 0,
    val cellX: Int = 0,
    val cellY: Int = 0,
    val spanX: Int = 1,
    val spanY: Int = 1,
    val rank: Int = 0,
    val packageName: String? = null,
    val className: String? = null,
    val userSerial: Long = 0,
    val shortcutId: String? = null,
    val title: String? = null,
    val appWidgetId: Int = -1,
    val widgetProvider: String? = null,
    val widgetKind: String? = null,
    val config: String? = null,
    val color: Int = 0,
    val locked: Boolean = false,
    val hidden: Boolean = false,
) {
    val appKey: String? get() = if (packageName != null && className != null) "$packageName/$className#$userSerial" else null
}

/** Per-application launcher metadata (custom names, icons, hidden state, usage counters). */
@Serializable
@Entity(tableName = "app_meta")
data class AppMetaEntity(
    @PrimaryKey val key: String,
    val customLabel: String? = null,
    val hidden: Boolean = false,
    val customIcon: String? = null,
    val category: String? = null,
    val launchCount: Int = 0,
    val lastLaunched: Long = 0,
)

@Serializable
@Entity(tableName = "notes", indices = [Index("kind")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // NOTE, STICKY, TODO, REMINDER, HABIT, COUNTDOWN, PLAN
    val title: String = "",
    val body: String = "",
    val color: Int = 0,
    val done: Boolean = false,
    val dueAt: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val data: String = "",
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val ts: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notification_log", indices = [Index("pkg"), Index("postTime")])
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val pkg: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTime: Long,
)

@Serializable
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String = "person",
    /** Comma separated page ids visible in this profile. Empty = all pages. */
    val pageIds: String = "",
    /** Comma separated app keys for the dock. Empty = keep the shared dock. */
    val dockKeys: String = "",
    /** Appearance mode name, empty = unchanged. */
    val appearance: String = "",
    /** Wallpaper gradient preset index, -1 = unchanged. */
    val wallpaperPreset: Int = -1,
    val enableDnd: Boolean = false,
    /** Comma separated packages whose notifications are muted in the launcher dashboard. */
    val mutedPackages: String = "",
    val builtIn: Boolean = false,
)

@Serializable
@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val triggerType: String, // TIME, CHARGING, BATTERY_BELOW, BLUETOOTH, MANUAL
    val triggerParams: String = "",
    val conditionType: String = "NONE", // NONE, DAYS, CHARGING, NOT_CHARGING
    val conditionParams: String = "",
    val actionType: String, // ACTIVATE_PROFILE, SET_APPEARANCE, SET_DND, OPEN_APP
    val actionParams: String = "",
    val lastFired: Long = 0,
)
