package com.ultimate.launcher.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.ultimate.launcher.data.db.AppMetaDao
import com.ultimate.launcher.data.db.AppMetaEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface PackageEvent {
    data class Added(val packageName: String, val user: UserHandle) : PackageEvent
    data class Removed(val packageName: String, val user: UserHandle) : PackageEvent
    data class Changed(val packageName: String, val user: UserHandle) : PackageEvent
}

/**
 * Loads launchable activities for every user profile through [LauncherApps] and keeps the
 * list current using [LauncherApps.Callback] (install, removal, update, profile availability).
 */
class AppRepository(
    private val context: Context,
    private val metaDao: AppMetaDao,
    private val scope: CoroutineScope,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val pm = context.packageManager
    private val mutex = Mutex()

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _events = MutableSharedFlow<PackageEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<PackageEvent> = _events

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            _events.tryEmit(PackageEvent.Removed(packageName, user)); reload()
        }
        override fun onPackageAdded(packageName: String, user: UserHandle) {
            _events.tryEmit(PackageEvent.Added(packageName, user)); reload()
        }
        override fun onPackageChanged(packageName: String, user: UserHandle) {
            _events.tryEmit(PackageEvent.Changed(packageName, user)); reload()
        }
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) {}
    }

    fun start() {
        launcherApps.registerCallback(callback)
        reload()
    }

    fun reload() {
        scope.launch { load() }
    }

    suspend fun load() = mutex.withLock {
        val result = withContext(Dispatchers.IO) {
            val meta = metaDao.all().associateBy { it.key }
            val myUser = Process.myUserHandle()
            val list = ArrayList<AppInfo>()
            for (user in profiles()) {
                val serial = userManager.getSerialNumberForUser(user)
                val activities = runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList())
                for (info in activities) {
                    if (info.componentName.packageName == context.packageName) continue
                    list += toAppInfo(info, user, serial, user != myUser, meta)
                }
            }
            list.sortedBy { it.label.lowercase() }
        }
        _apps.value = result
        _loaded.value = true
    }

    private fun toAppInfo(info: LauncherActivityInfo, user: UserHandle, serial: Long, work: Boolean, meta: Map<String, AppMetaEntity>): AppInfo {
        val ai: ApplicationInfo = info.applicationInfo
        val key = AppInfo.key(info.componentName.packageName, info.componentName.className, serial)
        val m = meta[key]
        val systemLabel = info.label?.toString()?.ifBlank { null } ?: info.componentName.packageName
        val category = m?.category?.let { runCatching { AppCategory.valueOf(it) }.getOrNull() }
            ?: AppCategorizer.categorize(info.componentName.packageName, ai)
        return AppInfo(
            key = key,
            packageName = info.componentName.packageName,
            className = info.componentName.className,
            user = user,
            userSerial = serial,
            systemLabel = systemLabel,
            label = m?.customLabel?.ifBlank { null } ?: systemLabel,
            category = category,
            installTime = info.firstInstallTime,
            isWorkProfile = work,
            isSystemApp = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            hidden = m?.hidden == true,
            launchCount = m?.launchCount ?: 0,
            lastLaunched = m?.lastLaunched ?: 0,
            customIcon = m?.customIcon,
        )
    }

    fun profiles(): List<UserHandle> = runCatching { launcherApps.profiles }.getOrDefault(listOf(Process.myUserHandle()))

    fun userForSerial(serial: Long): UserHandle? = userManager.getUserForSerialNumber(serial)

    fun serialFor(user: UserHandle): Long = userManager.getSerialNumberForUser(user)

    fun isQuietMode(user: UserHandle): Boolean = runCatching { userManager.isQuietModeEnabled(user) }.getOrDefault(false)

    fun find(key: String): AppInfo? = _apps.value.firstOrNull { it.key == key }

    fun findByPackage(pkg: String): AppInfo? = _apps.value.firstOrNull { it.packageName == pkg && !it.isWorkProfile }

    fun activityInfo(app: AppInfo): LauncherActivityInfo? =
        runCatching { launcherApps.resolveActivity(Intent().setComponent(app.component).addCategory(Intent.CATEGORY_LAUNCHER), app.user) }.getOrNull()

    /** Launches the app. Returns false if the activity is no longer available. */
    fun launch(app: AppInfo, sourceBounds: Rect? = null, opts: Bundle? = null): Boolean {
        return try {
            launcherApps.startMainActivity(app.component, app.user, sourceBounds, opts)
            recordLaunch(app.key)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun recordLaunch(key: String) {
        scope.launch(Dispatchers.IO) {
            val m = metaDao.get(key) ?: AppMetaEntity(key)
            metaDao.upsert(m.copy(launchCount = m.launchCount + 1, lastLaunched = System.currentTimeMillis()))
            _apps.value = _apps.value.map { if (it.key == key) it.copy(launchCount = it.launchCount + 1, lastLaunched = System.currentTimeMillis()) else it }
        }
    }

    fun openAppInfo(app: AppInfo) {
        runCatching { launcherApps.startAppDetailsActivity(app.component, app.user, null, null) }
    }

    suspend fun updateMeta(key: String, transform: (AppMetaEntity) -> AppMetaEntity) {
        withContext(Dispatchers.IO) {
            val m = metaDao.get(key) ?: AppMetaEntity(key)
            metaDao.upsert(transform(m))
        }
        load()
    }

    suspend fun setHidden(keys: Collection<String>, hidden: Boolean) {
        withContext(Dispatchers.IO) {
            for (k in keys) {
                val m = metaDao.get(k) ?: AppMetaEntity(k)
                metaDao.upsert(m.copy(hidden = hidden))
            }
        }
        load()
    }

    // ----- App shortcuts (requires being the default launcher) -----

    fun hasShortcutPermission(): Boolean = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)

    fun shortcutsFor(app: AppInfo): List<ShortcutInfo> {
        if (!hasShortcutPermission()) return emptyList()
        val q = LauncherApps.ShortcutQuery()
            .setPackage(app.packageName)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
            )
        return runCatching { launcherApps.getShortcuts(q, app.user) ?: emptyList() }.getOrDefault(emptyList())
            .filter { it.isEnabled }
            .sortedBy { it.rank }
            .take(5)
    }

    fun allShortcuts(): List<ShortcutInfo> {
        if (!hasShortcutPermission()) return emptyList()
        val q = LauncherApps.ShortcutQuery().setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
        )
        return profiles().flatMap { u -> runCatching { launcherApps.getShortcuts(q, u) ?: emptyList() }.getOrDefault(emptyList()) }
            .filter { it.isEnabled }
    }

    fun startShortcut(info: ShortcutInfo) {
        runCatching { launcherApps.startShortcut(info, null, null) }
    }

    fun startShortcut(pkg: String, id: String, user: UserHandle) {
        runCatching { launcherApps.startShortcut(pkg, id, null, null, user) }
    }

    fun shortcutIcon(info: ShortcutInfo, density: Int) =
        runCatching { launcherApps.getShortcutIconDrawable(info, density) }.getOrNull()

    fun installerOf(pkg: String): String? = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
        else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
    }.getOrNull()

    fun versionOf(pkg: String): String? = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).versionName
        else @Suppress("DEPRECATION") pm.getPackageInfo(pkg, 0).versionName
    }.getOrNull()
}
