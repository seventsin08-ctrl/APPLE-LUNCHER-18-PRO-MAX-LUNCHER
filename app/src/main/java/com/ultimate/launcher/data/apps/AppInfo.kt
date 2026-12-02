package com.ultimate.launcher.data.apps

import android.content.ComponentName
import android.os.UserHandle

/** An installed, launchable activity for a given user profile. */
data class AppInfo(
    val key: String,
    val packageName: String,
    val className: String,
    val user: UserHandle,
    val userSerial: Long,
    val systemLabel: String,
    val label: String,
    val category: AppCategory,
    val installTime: Long,
    val isWorkProfile: Boolean,
    val isSystemApp: Boolean,
    val hidden: Boolean,
    val launchCount: Int,
    val lastLaunched: Long,
    val customIcon: String?,
) {
    val component: ComponentName get() = ComponentName(packageName, className)

    companion object {
        fun key(pkg: String, cls: String, userSerial: Long) = "$pkg/$cls#$userSerial"
        fun parseKey(key: String): Triple<String, String, Long>? {
            val pkg = key.substringBefore('/', "").ifEmpty { return null }
            val rest = key.substringAfter('/')
            val cls = rest.substringBefore('#')
            val user = rest.substringAfter('#', "0").toLongOrNull() ?: 0L
            return Triple(pkg, cls, user)
        }
    }
}

enum class AppCategory(val title: String) {
    SOCIAL("Social"),
    PRODUCTIVITY("Productivity & Finance"),
    UTILITIES("Utilities"),
    CREATIVITY("Creativity"),
    ENTERTAINMENT("Entertainment"),
    GAMES("Games"),
    INFO("Information & Reading"),
    SHOPPING("Shopping & Food"),
    TRAVEL("Travel"),
    HEALTH("Health & Fitness"),
    EDUCATION("Education"),
    OTHER("Other"),
}
