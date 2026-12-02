package com.ultimate.launcher.core

import android.content.Context
import com.ultimate.launcher.BuildConfig
import com.ultimate.launcher.data.apps.AppRepository
import com.ultimate.launcher.data.automation.AutomationEngine
import com.ultimate.launcher.data.automation.TimerRepository
import com.ultimate.launcher.data.automation.WeatherRepository
import com.ultimate.launcher.data.backup.BackupManager
import com.ultimate.launcher.data.db.LauncherDatabase
import com.ultimate.launcher.data.icons.IconPackManager
import com.ultimate.launcher.data.icons.IconProvider
import com.ultimate.launcher.data.layout.LayoutRepository
import com.ultimate.launcher.data.notifications.MediaRepository
import com.ultimate.launcher.data.notifications.NotificationRepository
import com.ultimate.launcher.data.search.SearchEngine
import com.ultimate.launcher.data.settings.SettingsRepository
import com.ultimate.launcher.system.SystemControls
import com.ultimate.launcher.ui.wallpaper.WallpaperEngine
import com.ultimate.launcher.ui.widgets.WidgetManagerFacade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers

/** Process-wide dependency container (manual DI keeps the launcher small and fast to start). */
class AppGraph(context: Context) {
    val context: Context = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val db = LauncherDatabase.create(this.context)
    val settings = SettingsRepository(this.context, scope)
    val apps = AppRepository(this.context, db.appMetaDao(), scope)
    val layout = LayoutRepository(this.context, db.layoutDao())
    val iconPacks = IconPackManager(this.context)
    val icons = IconProvider(this.context, apps, iconPacks)
    val notifications = NotificationRepository(this.context, db.notificationLogDao(), scope)
    val media = MediaRepository(this.context, notifications)
    val search = SearchEngine(this.context)
    val controls = SystemControls(this.context)
    val widgets = WidgetManagerFacade(this.context)
    val wallpaper = WallpaperEngine(this.context)
    val timers = TimerRepository()
    val weather = WeatherRepository(this.context)
    val backup = BackupManager(this.context, db, settings, BuildConfig.VERSION_NAME)
    val automation = AutomationEngine(this.context, db.automationDao(), db.profileDao(), settings, controls)

    companion object {
        @Volatile private var instance: AppGraph? = null
        fun get(context: Context): AppGraph = instance ?: synchronized(this) {
            instance ?: AppGraph(context.applicationContext).also { instance = it }
        }
    }
}
