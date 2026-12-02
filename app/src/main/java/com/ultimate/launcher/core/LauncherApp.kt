package com.ultimate.launcher.core

import android.app.Application
import android.content.ComponentCallbacks2
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class LauncherApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val g = AppGraph.get(this)
        g.apps.start()
        g.scope.launch { g.automation.ensureDefaultProfiles() }
        // Mirror relevant settings into repositories that are not Compose-aware.
        g.scope.launch {
            g.settings.settings.map { Triple(it.ncHistory, it.ncBlacklist, it.dockCapacity) }.distinctUntilChanged().collect { (h, bl, dock) ->
                g.notifications.historyEnabled = h
                g.notifications.blacklist = bl
                g.layout.dockCapacity = dock
            }
        }
        g.scope.launch {
            g.settings.settings.map { it.iconShape to it.iconPack }.distinctUntilChanged().collect { g.icons.clear() }
        }
        CrashGuard.install(this)
    }

    @Deprecated("Deprecated in Java")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Low-memory recovery: drop caches that can be rebuilt.
        @Suppress("DEPRECATION")
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level == ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) AppGraph.get(this).icons.clear()
    }
}
