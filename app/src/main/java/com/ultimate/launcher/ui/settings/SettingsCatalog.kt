package com.ultimate.launcher.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.ultimate.launcher.BuildConfig
import com.ultimate.launcher.data.settings.Appearance
import com.ultimate.launcher.data.settings.BadgeStyle
import com.ultimate.launcher.data.settings.ClockStyle
import com.ultimate.launcher.data.settings.DarkMode
import com.ultimate.launcher.data.settings.DrawerMode
import com.ultimate.launcher.data.settings.DrawerSort
import com.ultimate.launcher.data.settings.IconShape
import com.ultimate.launcher.data.settings.LabelFont
import com.ultimate.launcher.data.settings.PageIndicatorStyle
import com.ultimate.launcher.data.settings.PageScroll
import com.ultimate.launcher.data.settings.PerformanceProfile
import com.ultimate.launcher.data.settings.SearchBarStyle
import com.ultimate.launcher.data.settings.SurfaceStyle
import com.ultimate.launcher.data.settings.TransitionPreset
import com.ultimate.launcher.data.settings.WallpaperMode
import com.ultimate.launcher.ui.common.DeviceInfo

/** The 40 settings categories. */
object SettingsCatalog {
    private fun grid(title: String, n: List<Int>, get: (com.ultimate.launcher.data.settings.LauncherSettings) -> Int, set: (com.ultimate.launcher.data.settings.LauncherSettings, Int) -> com.ultimate.launcher.data.settings.LauncherSettings) =
        SItem.Choice(title, n.map { it.toString() }, { s -> n.indexOf(get(s)).coerceAtLeast(0) }, { s, i -> set(s, n[i]) })

    val categories: List<SCategory> = listOf(
        SCategory("home", "Home Screen", "home", listOf(
            grid("Columns", (3..7).toList(), { it.gridColumns }, { s, v -> s.copy(gridColumns = v) }),
            grid("Rows", (4..8).toList(), { it.gridRows }, { s, v -> s.copy(gridRows = v) }),
            grid("Landscape columns", (4..9).toList(), { it.landscapeColumns }, { s, v -> s.copy(landscapeColumns = v) }),
            grid("Landscape rows", (2..5).toList(), { it.landscapeRows }, { s, v -> s.copy(landscapeRows = v) }),
            grid("Tablet columns", (4..9).toList(), { it.tabletColumns }, { s, v -> s.copy(tabletColumns = v) }),
            grid("Tablet rows", (3..8).toList(), { it.tabletRows }, { s, v -> s.copy(tabletRows = v) }),
            SItem.Slider("Side margins", 0f..48f, { it.horizontalMargin.toFloat() }, { s, v -> s.copy(horizontalMargin = v.toInt()) }),
            SItem.Toggle("Automatic grid alignment", { it.autoAlign }, { s, v -> s.copy(autoAlign = v) }, "Off = free placement with empty spaces"),
            SItem.Toggle("Lock Home Screen layout", { it.layoutLocked }, { s, v -> s.copy(layoutLocked = v) }),
            SItem.Toggle("Add new apps to Home Screen", { it.addNewAppsToHome }, { s, v -> s.copy(addNewAppsToHome = v) }),
            enumChoice<PageScroll>("Page scrolling", { it.pageScroll }, { s, v -> s.copy(pageScroll = v) }),
            SItem.Toggle("Infinite page scrolling", { it.infiniteScroll }, { s, v -> s.copy(infiniteScroll = v) }),
            enumChoice<PageIndicatorStyle>("Page indicator", { it.pageIndicator }, { s, v -> s.copy(pageIndicator = v) }),
            enumChoice<SearchBarStyle>("Search button", { it.searchBarStyle }, { s, v -> s.copy(searchBarStyle = v) }),
            SItem.Toggle("Minimal Home Screen (no dock)", { it.minimalHome }, { s, v -> s.copy(minimalHome = v) }),
            SItem.Action("Organize apps automatically", "Sort apps by category across pages") { it.vmAction("organize") },
            SItem.Action("Compact all pages") { it.vmAction("compact") },
        )),
        SCategory("dock", "Application Dock", "dock", listOf(
            SItem.Toggle("Show dock", { it.dockEnabled }, { s, v -> s.copy(dockEnabled = v) }),
            grid("Dock capacity", (3..8).toList(), { it.dockCapacity }, { s, v -> s.copy(dockCapacity = v) }),
            enumChoice<SurfaceStyle>("Dock material", { it.dockStyle }, { s, v -> s.copy(dockStyle = v) }),
            SItem.Toggle("Floating dock", { it.dockFloating }, { s, v -> s.copy(dockFloating = v) }),
            SItem.Toggle("Auto-hide dock", { it.dockAutoHide }, { s, v -> s.copy(dockAutoHide = v) }),
            SItem.Toggle("Suggested & recent apps", { it.dockSuggestions }, { s, v -> s.copy(dockSuggestions = v) }),
            SItem.Slider("Dock opacity", 0.1f..1f, { it.dockOpacity }, { s, v -> s.copy(dockOpacity = v) }),
            SItem.Slider("Dock height", 0.7f..1.4f, { it.dockHeight }, { s, v -> s.copy(dockHeight = v) }),
            SItem.Slider("Dock corner radius", 0f..48f, { it.dockCorner.toFloat() }, { s, v -> s.copy(dockCorner = v.toInt()) }),
            SItem.Screen("Dock colour", "dock_color"),
        )),
        SCategory("library", "App Library", "apps", listOf(
            SItem.Toggle("Swipe up opens App Library", { it.swipeUpForDrawer }, { s, v -> s.copy(swipeUpForDrawer = v) }, "Turn off to disable swipe-up access entirely"),
            SItem.Toggle("Show work profile apps", { it.drawerShowWork }, { s, v -> s.copy(drawerShowWork = v) }),
        )),
        SCategory("drawer", "Application Drawer", "list", listOf(
            enumChoice<DrawerMode>("Style", { it.drawerMode }, { s, v -> s.copy(drawerMode = v) }, { it.title }),
            enumChoice<DrawerSort>("Sort by", { it.drawerSort }, { s, v -> s.copy(drawerSort = v) }, { it.title }),
            SItem.Toggle("Use Android usage statistics", { it.useUsageStats }, { s, v -> s.copy(useUsageStats = v) }, "Requires Usage Access; otherwise the launcher's own launch counts are used"),
        )),
        SCategory("folders", "Folders", "folder", listOf(
            enumChoice<SurfaceStyle>("Folder material", { it.folderStyle }, { s, v -> s.copy(folderStyle = v) }),
            grid("Folder columns", listOf(3, 4, 5), { it.folderColumns }, { s, v -> s.copy(folderColumns = v) }),
            SItem.Toggle("Automatic folder names", { it.folderAutoName }, { s, v -> s.copy(folderAutoName = v) }),
            SItem.Toggle("Exclusive grouping", { it.exclusiveGrouping }, { s, v -> s.copy(exclusiveGrouping = v) }, "An app can only be in one folder via the app picker"),
        )),
        SCategory("widgets", "Widgets", "widgets", listOf(
            SItem.Screen("Widget Designer", "designer"),
            SItem.Toggle("Weather (online, open-meteo.com)", { it.weatherEnabled }, { s, v -> s.copy(weatherEnabled = v) }, "Off by default. Sends only a coarse location."),
            SItem.Toggle("Celsius", { it.weatherCelsius }, { s, v -> s.copy(weatherCelsius = v) }),
            SItem.Action("Allow approximate location for weather") { it.requestPerms(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION)) },
        )),
        SCategory("wallpaper", "Wallpaper", "wallpaper", listOf(SItem.Screen("Wallpaper gallery & editor", "wallpaper"))),
        SCategory("themes", "Themes", "palette", listOf(
            enumChoice<Appearance>("Appearance", { it.appearance }, { s, v -> s.copy(appearance = v) }, { it.title }),
            enumChoice<DarkMode>("Light / dark", { it.darkMode }, { s, v -> s.copy(darkMode = v) }),
            SItem.Screen("Accent & custom theme colours", "colors"),
            SItem.Action("Export theme") { it.exportTheme() },
            SItem.Action("Import theme") { it.importBackup() },
        )),
        SCategory("icons", "Icons", "apps", listOf(
            enumChoice<IconShape>("Icon shape", { it.iconShape }, { s, v -> s.copy(iconShape = v) }, { it.title }),
            SItem.Slider("Icon size", 0.6f..1.4f, { it.iconScale }, { s, v -> s.copy(iconScale = v) }),
            SItem.Toggle("Monochrome icons", { it.monochromeIcons }, { s, v -> s.copy(monochromeIcons = v) }),
            SItem.Screen("Icon pack", "iconpack"),
            enumChoice<BadgeStyle>("Notification badges", { it.badgeStyle }, { s, v -> s.copy(badgeStyle = v) }),
        )),
        SCategory("typography", "Typography", "text", listOf(
            SItem.Toggle("Show app labels", { it.showLabels }, { s, v -> s.copy(showLabels = v) }),
            SItem.Slider("Label size", 8f..18f, { it.labelSize }, { s, v -> s.copy(labelSize = v) }),
            enumChoice<LabelFont>("Label font", { it.labelFont }, { s, v -> s.copy(labelFont = v) }, { it.title }),
            SItem.Action("Choose custom font file (.ttf/.otf)") { it.pickFont() },
        )),
        SCategory("glass", "Liquid Glass", "blur", listOf(
            SItem.Slider("Glass transparency", 0.02f..0.9f, { it.glassTransparency }, { s, v -> s.copy(glassTransparency = v) }),
            SItem.Slider("Blur intensity", 0f..60f, { it.glassBlur }, { s, v -> s.copy(glassBlur = v) }),
            SItem.Toggle("Refraction highlights", { it.glassRefraction }, { s, v -> s.copy(glassRefraction = v) }),
            SItem.Slider("Shadow intensity", 0f..1f, { it.shadowIntensity }, { s, v -> s.copy(shadowIntensity = v) }),
            SItem.Toggle("Blur system wallpaper behind panels (Android 12+)", { it.windowBlur }, { s, v -> s.copy(windowBlur = v) }),
        )),
        SCategory("island", "Dynamic Island", "island", listOf(
            SItem.Toggle("Enable Dynamic Island", { it.islandEnabled }, { s, v -> s.copy(islandEnabled = v) }, "Needs 'Display over other apps'"),
            SItem.Action("Allow display over other apps") { it.startIntent(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + it.packageName))) },
            SItem.Slider("Width", 80f..220f, { it.islandWidth.toFloat() }, { s, v -> s.copy(islandWidth = v.toInt()) }),
            SItem.Slider("Height", 24f..56f, { it.islandHeight.toFloat() }, { s, v -> s.copy(islandHeight = v.toInt()) }),
            SItem.Slider("Vertical offset", -20f..80f, { it.islandOffsetY.toFloat() }, { s, v -> s.copy(islandOffsetY = v.toInt()) }),
            SItem.Slider("Horizontal offset", -200f..200f, { it.islandOffsetX.toFloat() }, { s, v -> s.copy(islandOffsetX = v.toInt()) }),
            SItem.Slider("Corner radius", 4f..30f, { it.islandCorner.toFloat() }, { s, v -> s.copy(islandCorner = v.toInt()) }),
            SItem.Toggle("Glow", { it.islandGlow }, { s, v -> s.copy(islandGlow = v) }),
            SItem.Toggle("Waveform", { it.islandWaveform }, { s, v -> s.copy(islandWaveform = v) }),
            SItem.Toggle("Media", { it.islandMedia }, { s, v -> s.copy(islandMedia = v) }),
            SItem.Toggle("Charging", { it.islandCharging }, { s, v -> s.copy(islandCharging = v) }),
            SItem.Toggle("Timers", { it.islandTimers }, { s, v -> s.copy(islandTimers = v) }),
            SItem.Toggle("Calls, navigation & progress", { it.islandProgress }, { s, v -> s.copy(islandProgress = v, islandCalls = v) }),
            SItem.Toggle("Notifications", { it.islandNotifications }, { s, v -> s.copy(islandNotifications = v) }),
            SItem.Toggle("Hide in landscape", { it.islandHideInLandscape }, { s, v -> s.copy(islandHideInLandscape = v) }),
        )),
        SCategory("cc", "Control Center", "tune", listOf(
            SItem.Toggle("Enable Control Center", { it.ccEnabled }, { s, v -> s.copy(ccEnabled = v) }),
            SItem.Slider("Blur intensity", 0f..60f, { it.ccBlur }, { s, v -> s.copy(ccBlur = v) }),
            SItem.Info("Edit controls", { "Open Control Center and tap the pencil to add, remove, resize and reorder tiles." }),
            SItem.Action("Allow brightness & rotation control") { it.startIntent(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + it.packageName))) },
            SItem.Action("Allow Do Not Disturb control") { it.startIntent(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
        )),
        SCategory("nc", "Notification Center", "notifications", listOf(
            SItem.Toggle("Enable Notification Center", { it.ncEnabled }, { s, v -> s.copy(ncEnabled = v) }),
            SItem.Toggle("Group by app", { it.ncGroupByApp }, { s, v -> s.copy(ncGroupByApp = v) }),
            SItem.Toggle("Sort by priority", { it.ncSortByPriority }, { s, v -> s.copy(ncSortByPriority = v) }),
            SItem.Toggle("Keep notification history (30 days, on device)", { it.ncHistory }, { s, v -> s.copy(ncHistory = v) }),
            SItem.Toggle("Hide sensitive content", { it.ncMaskSensitive }, { s, v -> s.copy(ncMaskSensitive = v) }),
            SItem.Toggle("Compact cards", { it.ncCompact }, { s, v -> s.copy(ncCompact = v) }),
            SItem.Toggle("Large image previews", { it.ncLargePreviews }, { s, v -> s.copy(ncLargePreviews = v) }),
            SItem.Toggle("Summary card", { it.ncSummary }, { s, v -> s.copy(ncSummary = v) }),
            SItem.Screen("Blocked apps", "nc_blacklist"),
            SItem.Action("Notification access") { it.startIntent(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
        )),
        SCategory("lock", "Lock Screen Companion", "lock", listOf(
            enumChoice<LabelFont>("Clock font", { it.companionClockFont }, { s, v -> s.copy(companionClockFont = v) }, { it.title }),
            SItem.Slider("Clock position", 0.05f..0.6f, { it.companionClockTop }, { s, v -> s.copy(companionClockTop = v) }),
            SItem.Action("Set background photo") { it.pickCompanion(false) },
            SItem.Action("Set depth-effect foreground (transparent PNG)") { it.pickCompanion(true) },
            SItem.Action("Apply current wallpaper to system lock screen") { it.applyWallpaper(home = false, lock = true) },
            SItem.Info("Security", { "The real Android lock screen and its authentication are never replaced. The companion is shown on top only when you open it." }),
        )),
        SCategory("standby", "StandBy Display", "clock", listOf(
            enumChoice<ClockStyle>("Clock style", { it.standbyClock }, { s, v -> s.copy(standbyClock = v) }, { it.title }),
            SItem.Toggle("Night mode (red tint after 22:00)", { it.standbyNightMode }, { s, v -> s.copy(standbyNightMode = v) }),
            SItem.Toggle("Suggest StandBy when charging in landscape", { it.standbyAutoPrompt }, { s, v -> s.copy(standbyAutoPrompt = v) }),
            SItem.Toggle("Always-On style (dim, minimal)", { it.aodMode }, { s, v -> s.copy(aodMode = v) }),
            SItem.Action("Add StandBy photos") { it.pickStandbyPhoto() },
            SItem.Action("Open StandBy now") { it.startActivity(Intent(it, com.ultimate.launcher.ui.standby.StandByActivity::class.java)) },
        )),
        SCategory("spotlight", "Spotlight Search", "search", listOf(
            SItem.Toggle("Apps", { it.searchApps }, { s, v -> s.copy(searchApps = v) }),
            SItem.Toggle("App shortcuts", { it.searchShortcuts }, { s, v -> s.copy(searchShortcuts = v) }),
            SItem.Toggle("Contacts", { it.searchContacts }, { s, v -> s.copy(searchContacts = v) }),
            SItem.Toggle("Calendar", { it.searchCalendar }, { s, v -> s.copy(searchCalendar = v) }),
            SItem.Toggle("Files (photos & media)", { it.searchFiles }, { s, v -> s.copy(searchFiles = v) }),
            SItem.Toggle("Settings", { it.searchSettings }, { s, v -> s.copy(searchSettings = v) }),
            SItem.Toggle("Notes & tasks", { it.searchNotes }, { s, v -> s.copy(searchNotes = v) }),
            SItem.Toggle("Calculator & conversions", { it.searchCalculator }, { s, v -> s.copy(searchCalculator = v) }),
            SItem.Toggle("Web search suggestion", { it.searchWeb }, { s, v -> s.copy(searchWeb = v) }),
            SItem.Toggle("Search history", { it.searchHistory }, { s, v -> s.copy(searchHistory = v) }),
            SItem.Choice("Web search engine", listOf("DuckDuckGo", "Google", "Bing", "Startpage"),
                { s -> listOf("duckduckgo", "google", "bing", "startpage").indexOfFirst { s.searchEngineUrl.contains(it) }.coerceAtLeast(0) },
                { s, i -> s.copy(searchEngineUrl = listOf("https://duckduckgo.com/?q=%s", "https://www.google.com/search?q=%s", "https://www.bing.com/search?q=%s", "https://www.startpage.com/do/search?q=%s")[i]) }),
            SItem.Action("Allow contacts & calendar") { it.requestPerms(arrayOf(android.Manifest.permission.READ_CONTACTS, android.Manifest.permission.READ_CALENDAR)) },
            SItem.Action("Allow media files") { it.requestPerms(if (Build.VERSION.SDK_INT >= 33) arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES) else arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)) },
            SItem.Action("Clear search history", destructive = true) { it.clear("search") },
        )),
        SCategory("gestures", "Gestures", "gesture", listOf(
            SItem.Screen("Gesture editor", "gestures"),
            SItem.Slider("Gesture sensitivity", 0.5f..2f, { it.gestureSensitivity }, { s, v -> s.copy(gestureSensitivity = v) }),
            SItem.Slider("Top region (left / right swipe zones)", 0.1f..0.5f, { it.topRegionFraction }, { s, v -> s.copy(topRegionFraction = v) }),
            SItem.Action("Allow lock-screen gesture (device admin)") { it.startIntent(it.g.controls.lockAdminIntent()) },
        )),
        SCategory("navigation", "Navigation", "nav", listOf(
            SItem.Info("System navigation", { "Back, Home and Recents belong to Android. The launcher never replaces Recents and keeps its gestures away from screen edges." }),
            SItem.Action("Android navigation settings") { it.startIntent(Intent(Settings.ACTION_SETTINGS)) },
        )),
        SCategory("animations", "Animations", "motion", listOf(
            enumChoice<TransitionPreset>("Page transition", { it.transition }, { s, v -> s.copy(transition = v) }, { it.title }),
            SItem.Slider("Animation speed", 0.5f..2f, { it.animationSpeed }, { s, v -> s.copy(animationSpeed = v) }),
            SItem.Toggle("Jiggle in edit mode", { it.jiggle }, { s, v -> s.copy(jiggle = v) }),
            SItem.Toggle("Reduce Motion", { it.reduceMotion }, { s, v -> s.copy(reduceMotion = v) }),
            SItem.Toggle("Wallpaper parallax", { it.parallax }, { s, v -> s.copy(parallax = v) }),
            SItem.Choice("Haptic strength", listOf("Off", "Light", "Strong"), { it.hapticStrength }, { s, v -> s.copy(hapticStrength = v) }),
        )),
        SCategory("multitasking", "Multitasking", "split", listOf(
            SItem.Info("Split screen", { "Long-press an app › Split screen. Android opens it next to the current app when the device supports it." }),
            SItem.Info("Floating windows", { if (it.g.controls.supportsFreeform()) "Supported on this device." else "Not supported on this device (needs freeform window support)." }),
            SItem.Info("Picture-in-picture", { "Handled by each app through Android's PiP API." }),
        )),
        SCategory("sidebar", "Smart Sidebar", "sidebar", listOf(
            SItem.Toggle("Enable edge handle", { it.sidebarEnabled }, { s, v -> s.copy(sidebarEnabled = v) }),
            SItem.Toggle("Left side", { it.sidebarLeft }, { s, v -> s.copy(sidebarLeft = v) }),
            SItem.Slider("Handle position", 0.05f..0.9f, { it.sidebarHandleOffset }, { s, v -> s.copy(sidebarHandleOffset = v) }),
        )),
        SCategory("focus", "Focus Modes", "focus", listOf(SItem.Screen("Profiles", "profiles"))),
        SCategory("automation", "Automation", "auto", listOf(SItem.Screen("Rules", "automation"))),
        SCategory("accessibility", "Accessibility", "a11y", listOf(
            SItem.Toggle("High contrast", { it.highContrast }, { s, v -> s.copy(highContrast = v) }),
            SItem.Toggle("Reduce transparency", { it.reduceTransparency }, { s, v -> s.copy(reduceTransparency = v) }),
            SItem.Toggle("Reduce motion", { it.reduceMotion }, { s, v -> s.copy(reduceMotion = v) }),
            SItem.Toggle("Large touch targets", { it.largeTargets }, { s, v -> s.copy(largeTargets = v) }),
            SItem.Toggle("One-handed mode (content lower)", { it.oneHandedMode }, { s, v -> s.copy(oneHandedMode = v) }),
            SItem.Toggle("Left-handed (sidebar on left)", { it.leftHanded }, { s, v -> s.copy(leftHanded = v, sidebarLeft = v) }),
            SItem.Toggle("Simplified mode (4×5)", { it.simplifiedMode }, { s, v -> s.copy(simplifiedMode = v) }),
            SItem.Toggle("Senior-friendly mode (3×4, larger text)", { it.seniorMode }, { s, v -> s.copy(seniorMode = v) }),
            SItem.Toggle("Colour-blind friendly accent", { it.colorblindFriendly }, { s, v -> s.copy(colorblindFriendly = v) }),
            SItem.Info("Screen readers", { "All icons and controls have content descriptions; font size follows Android's setting. No accessibility service is required." }),
        )),
        SCategory("privacy", "Privacy", "privacy", listOf(
            SItem.Screen("Privacy dashboard", "privacy"),
            SItem.Action("Clear notification history", destructive = true) { it.clear("notifications") },
            SItem.Action("Clear search history", destructive = true) { it.clear("search") },
            SItem.Action("Reset privacy settings") { it.update { s -> s.copy(ncMaskSensitive = false, ncHistory = false, searchHistory = true, protectHiddenApps = true) } },
        )),
        SCategory("security", "Security", "shield", listOf(
            SItem.Action("Set / change launcher PIN") { it.setPin() },
            SItem.Action("Remove launcher PIN", destructive = true) { it.authThen { it.update { s -> s.copy(pinHash = "", pinSalt = "") } } },
            SItem.Toggle("Use biometrics / device lock", { it.biometricEnabled }, { s, v -> s.copy(biometricEnabled = v) }),
            SItem.Toggle("Protect hidden apps", { it.protectHiddenApps }, { s, v -> s.copy(protectHiddenApps = v) }),
            SItem.Toggle("Lock launcher settings", { it.settingsLocked }, { s, v -> s.copy(settingsLocked = v) }),
        )),
        SCategory("permissions", "Permissions", "key", listOf(SItem.Screen("Permission dashboard", "permissions"))),
        SCategory("hidden", "Hidden Applications", "hidden", listOf(SItem.Screen("Hidden apps & folders", "hidden"))),
        SCategory("apps", "Application Management", "manage", listOf(SItem.Screen("All apps", "appmanager"))),
        SCategory("performance", "Performance", "speed", listOf(
            enumChoice<PerformanceProfile>("Performance profile", { it.performance }, { s, v -> s.copy(performance = v) }, { it.title }),
            SItem.Toggle("Adaptive blur quality", { it.adaptiveBlur }, { s, v -> s.copy(adaptiveBlur = v) }),
            SItem.Info("Measured", { it.perfReport() }),
        )),
        SCategory("battery", "Battery", "battery", listOf(
            SItem.Info("Status", { "${it.g.controls.batteryLevel()}%" + if (it.g.controls.isCharging()) " · charging" else "" }),
            SItem.Info("Launcher background work", { "No background polling. Clocks and widgets update only while visible; the Dynamic Island runs only if you enable it." }),
            SItem.Action("Android battery settings") { it.startIntent(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) },
        )),
        SCategory("storage", "Storage", "storage", listOf(
            SItem.Info("Device", { val (u, t) = DeviceInfo.storage(); "${DeviceInfo.formatBytes(u)} used of ${DeviceInfo.formatBytes(t)}" }),
            SItem.Info("Launcher data", { it.launcherDataSize() }),
            SItem.Action("Clear icon cache") { it.g.icons.clear(); it.toast("Icon cache cleared") },
        )),
        SCategory("backup", "Backup and Restore", "backup", listOf(
            SItem.Screen("Backup manager", "backup"),
            SItem.Toggle("Automatic daily local backup", { it.autoBackup }, { s, v -> s.copy(autoBackup = v) }),
            SItem.Toggle("Include notes in backups", { it.backupIncludeNotes }, { s, v -> s.copy(backupIncludeNotes = v) }),
        )),
        SCategory("importexport", "Import and Export", "import", listOf(
            SItem.Action("Export configuration…") { it.exportBackup(false) },
            SItem.Action("Export encrypted configuration…") { it.exportBackup(true) },
            SItem.Action("Import configuration…") { it.importBackup() },
        )),
        SCategory("developer", "Developer Options", "dev", listOf(
            SItem.Toggle("Show grid overlay", { it.devShowGrid }, { s, v -> s.copy(devShowGrid = v) }),
            SItem.Info("Last crash", { com.ultimate.launcher.core.CrashGuard.lastCrash(it)?.take(600) ?: "None recorded" }),
            SItem.Action("Clear crash log") { com.ultimate.launcher.core.CrashGuard.clear(it); it.toast("Cleared") },
            SItem.Action("Reset launcher layout to default", destructive = true) { it.resetLayout() },
            SItem.Action("Factory reset launcher data", destructive = true) { it.factoryReset() },
        )),
        SCategory("updates", "Updates", "update", listOf(
            SItem.Info("Installed version", { "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})" }),
            SItem.Info("Update policy", { "The launcher never downloads code. Install new versions from the APK or your store." }),
        )),
        SCategory("help", "Help and Support", "help", listOf(
            SItem.Info("Home Screen", { "Hold an empty area to edit. Hold an app for its menu (shortcuts, App info, Uninstall…); keep holding and move to drag it. Drop an app on another to make a folder." }),
            SItem.Info("Gestures", { "Swipe down: Spotlight. Top-left: Notification Center. Top-right: Control Center. Swipe up: App Library." }),
        )),
        SCategory("about", "About Launcher", "info", listOf(
            SItem.Info("Version", { BuildConfig.VERSION_NAME }),
            SItem.Info("Android", { "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}" }),
            SItem.Info("Assets", { "All icons are Material Symbols (Apache 2.0) or original. Fonts are the system fonts." }),
            SItem.Action("Set as default Home app") { it.startIntent(Intent(Settings.ACTION_HOME_SETTINGS)) },
        )),
        SCategory("history", "Version History", "history", listOf(
            SItem.Info("1.0.0", { "First release: home grid with drag & drop, dynamic folders, dock, App Library and 7 drawer styles, Spotlight, 40 launcher widgets + Android widgets, stacks, widget designer, Control Center, Notification Center, Dynamic Island, StandBy, 12 appearances, gestures, profiles & automation, PIN / biometric protection, encrypted backups." }),
        )),
    )

    val wallpaperModes = WallpaperMode.entries
}
