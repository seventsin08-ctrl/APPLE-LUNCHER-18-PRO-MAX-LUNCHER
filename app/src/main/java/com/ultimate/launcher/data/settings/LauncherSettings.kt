package com.ultimate.launcher.data.settings

import kotlinx.serialization.Serializable

enum class Appearance(val title: String) {
    LIQUID_GLASS("Liquid Glass"),
    CLASSIC_IOS("Classic iOS-style"),
    MODERN_IOS("Modern iOS-style"),
    MONOCHROME("Minimalist Monochrome"),
    NOTHING("Nothing-inspired"),
    SAMSUNG("One UI-inspired"),
    PIXEL("Pixel-inspired"),
    HYPEROS("HyperOS-inspired"),
    TRANSPARENT_GLASS("Transparent Glass"),
    DARK_GLASS("Dark Glass"),
    MATTE_BLACK("Matte Black"),
    CUSTOM("Custom"),
}

enum class DarkMode { SYSTEM, LIGHT, DARK }
enum class IconShape(val title: String) { SQUIRCLE("Squircle"), ROUNDED_SQUARE("Rounded square"), CIRCLE("Circle"), SQUARE("Square"), TEARDROP("Teardrop"), HEXAGON("Hexagon"), SYSTEM("System adaptive") }
enum class PageScroll { HORIZONTAL, VERTICAL }
enum class PageIndicatorStyle { DOTS, LINE, NUMBERS, NONE }
enum class SurfaceStyle { GLASS, TRANSPARENT, SOLID }
enum class DrawerMode(val title: String) {
    APP_LIBRARY("App Library"), GRID("Grid drawer"), VERTICAL("Vertical drawer"), PAGED("Horizontal paginated"),
    ALPHA_LIST("Alphabetical list"), MINIMAL("Minimal list"), CATEGORIZED("Categorized"), COMPACT("Compact list"),
}
enum class DrawerSort(val title: String) { NAME("Name"), INSTALL("Install date"), USAGE("Usage"), CATEGORY("Category") }
enum class TransitionPreset(val title: String) {
    APPLE_SPRING("Spring"), FADE("Fade"), SLIDE("Slide"), SCALE("Scale"), CUBE("Cube"), STACK("Stack"),
    DEPTH("Depth"), PARALLAX("Parallax"), MINIMAL("Minimal motion"),
}
enum class PerformanceProfile(val title: String) { MAXIMUM("Maximum performance"), BALANCED("Balanced"), BATTERY("Battery saver"), ULTRA_LIGHT("Ultra-lightweight"), CUSTOM("Custom") }
enum class WallpaperMode(val title: String) { GRADIENT("Gradient"), ANIMATED("Animated gradient"), IMAGE("Photo"), SLIDESHOW("Slideshow"), TIME_BASED("Time-based"), SYSTEM("System wallpaper") }
enum class LabelFont(val title: String) { DEFAULT("System"), ROUNDED("Medium sans"), SERIF("Serif"), MONO("Monospace / dot-matrix"), CONDENSED("Condensed"), CUSTOM("Custom file") }
enum class BadgeStyle { COUNT, DOT, NONE }
enum class SearchBarStyle { PILL, BAR, NONE }
enum class ClockStyle(val title: String) { DIGITAL("Digital"), ANALOG("Analog"), FLIP("Flip"), BOLD("Bold stacked"), DOT("Dot-matrix") }

/** Gesture identifiers usable in [LauncherSettings.gestures]. */
object Gestures {
    const val SWIPE_UP = "swipe_up"
    const val SWIPE_DOWN = "swipe_down"
    const val SWIPE_DOWN_LEFT = "swipe_down_left"
    const val SWIPE_DOWN_RIGHT = "swipe_down_right"
    const val DOUBLE_TAP = "double_tap"
    const val TRIPLE_TAP = "triple_tap"
    const val TWO_UP = "two_finger_up"
    const val TWO_DOWN = "two_finger_down"
    const val TWO_LEFT = "two_finger_left"
    const val TWO_RIGHT = "two_finger_right"
    const val PINCH_IN = "pinch_in"
    const val PINCH_OUT = "pinch_out"
    const val DOCK_SWIPE_UP = "dock_swipe_up"
    val ALL = listOf(
        SWIPE_UP, SWIPE_DOWN, SWIPE_DOWN_LEFT, SWIPE_DOWN_RIGHT, DOUBLE_TAP, TRIPLE_TAP,
        TWO_UP, TWO_DOWN, TWO_LEFT, TWO_RIGHT, PINCH_IN, PINCH_OUT, DOCK_SWIPE_UP,
    )
    fun title(id: String) = when (id) {
        SWIPE_UP -> "Swipe up"; SWIPE_DOWN -> "Swipe down (center)"; SWIPE_DOWN_LEFT -> "Swipe down (top-left)"
        SWIPE_DOWN_RIGHT -> "Swipe down (top-right)"; DOUBLE_TAP -> "Double tap"; TRIPLE_TAP -> "Triple tap"
        TWO_UP -> "Two-finger swipe up"; TWO_DOWN -> "Two-finger swipe down"; TWO_LEFT -> "Two-finger swipe left"
        TWO_RIGHT -> "Two-finger swipe right"; PINCH_IN -> "Pinch in"; PINCH_OUT -> "Pinch out"
        DOCK_SWIPE_UP -> "Swipe up on dock"; else -> id
    }
}

/** Actions assignable to gestures. Values may carry an argument after ':' (e.g. "open_app:pkg/cls#0"). */
object GestureActions {
    const val NONE = "none"
    const val APP_LIBRARY = "app_library"
    const val SPOTLIGHT = "spotlight"
    const val CONTROL_CENTER = "control_center"
    const val NOTIFICATION_CENTER = "notification_center"
    const val SETTINGS = "launcher_settings"
    const val WIDGETS = "widget_gallery"
    const val EDIT_MODE = "edit_mode"
    const val WALLPAPER = "change_wallpaper"
    const val NEXT_PROFILE = "next_profile"
    const val LOCK = "lock_screen"
    const val SYSTEM_SETTINGS = "system_settings"
    const val SIDEBAR = "sidebar"
    const val TOOLS = "tools"
    const val STANDBY = "standby"
    const val TOGGLE_DOCK = "toggle_dock"
    const val TOGGLE_LABELS = "toggle_labels"
    const val OPEN_APP = "open_app"
    val ALL = listOf(
        NONE, APP_LIBRARY, SPOTLIGHT, CONTROL_CENTER, NOTIFICATION_CENTER, SETTINGS, WIDGETS, EDIT_MODE,
        WALLPAPER, NEXT_PROFILE, LOCK, SYSTEM_SETTINGS, SIDEBAR, TOOLS, STANDBY, TOGGLE_DOCK, TOGGLE_LABELS, OPEN_APP,
    )
    fun title(id: String) = when (id.substringBefore(':')) {
        NONE -> "Do nothing"; APP_LIBRARY -> "Open App Library"; SPOTLIGHT -> "Open Spotlight"
        CONTROL_CENTER -> "Open Control Center"; NOTIFICATION_CENTER -> "Open Notification Center"
        SETTINGS -> "Open launcher settings"; WIDGETS -> "Open widget gallery"; EDIT_MODE -> "Enter editing mode"
        WALLPAPER -> "Change wallpaper"; NEXT_PROFILE -> "Switch focus profile"; LOCK -> "Lock device (device admin)"
        SYSTEM_SETTINGS -> "Open Android settings"; SIDEBAR -> "Open Smart Sidebar"; TOOLS -> "Open productivity tools"
        STANDBY -> "Open StandBy"; TOGGLE_DOCK -> "Toggle dock"; TOGGLE_LABELS -> "Toggle icon labels"
        OPEN_APP -> "Open app…"; else -> id
    }
}

@Serializable
data class CcTile(val id: String, val size: Int = 1)

object CcTiles {
    const val CONNECTIVITY = "connectivity"
    const val MEDIA = "media"
    const val BRIGHTNESS = "brightness"
    const val VOLUME = "volume"
    const val WIFI = "wifi"
    const val BLUETOOTH = "bluetooth"
    const val DATA = "mobile_data"
    const val AIRPLANE = "airplane"
    const val FLASHLIGHT = "flashlight"
    const val ROTATION = "rotation"
    const val DND = "dnd"
    const val FOCUS = "focus"
    const val BATTERY_SAVER = "battery_saver"
    const val HOTSPOT = "hotspot"
    const val LOCATION = "location"
    const val NFC = "nfc"
    const val VPN = "vpn"
    const val CAST = "cast"
    const val DARK_MODE = "dark_mode"
    const val EYE_COMFORT = "eye_comfort"
    const val CALCULATOR = "calculator"
    const val CAMERA = "camera"
    const val TIMER = "timer"
    const val ALARM = "alarm"
    const val QR = "qr"
    const val ACCESSIBILITY = "accessibility"
    const val STANDBY = "standby"
    const val NOTES = "notes"
    const val SCREEN_LOCK = "screen_lock"
    val ALL = listOf(
        CONNECTIVITY, MEDIA, BRIGHTNESS, VOLUME, FLASHLIGHT, ROTATION, DND, FOCUS, WIFI, BLUETOOTH, DATA, AIRPLANE,
        BATTERY_SAVER, HOTSPOT, LOCATION, NFC, VPN, CAST, DARK_MODE, EYE_COMFORT, CALCULATOR, CAMERA, TIMER, ALARM,
        QR, ACCESSIBILITY, STANDBY, NOTES, SCREEN_LOCK,
    )
    val DEFAULT = listOf(
        CcTile(CONNECTIVITY, 2), CcTile(MEDIA, 2), CcTile(ROTATION), CcTile(FOCUS), CcTile(BRIGHTNESS, 2), CcTile(VOLUME, 2),
        CcTile(FLASHLIGHT), CcTile(TIMER), CcTile(CALCULATOR), CcTile(CAMERA), CcTile(DND), CcTile(DARK_MODE),
        CcTile(LOCATION), CcTile(HOTSPOT),
    )
}

/**
 * Every user preference of the launcher. Persisted as one JSON document in DataStore so the
 * whole configuration can be exported, imported and restored atomically. All fields have
 * defaults, so older backups remain readable.
 */
@Serializable
data class LauncherSettings(
    val onboardingDone: Boolean = false,
    // Theme
    val appearance: Appearance = Appearance.LIQUID_GLASS,
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val accentColor: Long = 0xFF0A84FF,
    val customBackground: Long = 0xFF1C1C1E,
    val customSurface: Long = 0x66FFFFFF,
    val customText: Long = 0xFFFFFFFF,
    // Home grid
    val gridColumns: Int = 4,
    val gridRows: Int = 6,
    val landscapeColumns: Int = 7,
    val landscapeRows: Int = 3,
    val tabletColumns: Int = 6,
    val tabletRows: Int = 5,
    val iconScale: Float = 1f,
    val labelSize: Float = 11.5f,
    val showLabels: Boolean = true,
    val labelFont: LabelFont = LabelFont.DEFAULT,
    val customFontPath: String = "",
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val iconPack: String = "",
    val monochromeIcons: Boolean = false,
    val horizontalMargin: Int = 20,
    val verticalSpacing: Float = 1f,
    val autoAlign: Boolean = true,
    val layoutLocked: Boolean = false,
    val addNewAppsToHome: Boolean = true,
    val pageScroll: PageScroll = PageScroll.HORIZONTAL,
    val infiniteScroll: Boolean = false,
    val pageIndicator: PageIndicatorStyle = PageIndicatorStyle.DOTS,
    val searchBarStyle: SearchBarStyle = SearchBarStyle.PILL,
    val badgeStyle: BadgeStyle = BadgeStyle.COUNT,
    val minimalHome: Boolean = false,
    // Dock
    val dockEnabled: Boolean = true,
    val dockCapacity: Int = 4,
    val dockStyle: SurfaceStyle = SurfaceStyle.GLASS,
    val dockOpacity: Float = 1f,
    val dockCorner: Int = 34,
    val dockHeight: Float = 1f,
    val dockFloating: Boolean = true,
    val dockAutoHide: Boolean = false,
    val dockSuggestions: Boolean = false,
    val dockColor: Long = 0x33FFFFFF,
    val dockScrollable: Boolean = false,
    // Drawer / App Library
    val drawerMode: DrawerMode = DrawerMode.APP_LIBRARY,
    val drawerSort: DrawerSort = DrawerSort.NAME,
    val swipeUpForDrawer: Boolean = true,
    val drawerShowWork: Boolean = true,
    // Folders
    val folderStyle: SurfaceStyle = SurfaceStyle.GLASS,
    val folderColor: Long = 0x33FFFFFF,
    val folderColumns: Int = 3,
    val exclusiveGrouping: Boolean = true,
    val folderAutoName: Boolean = true,
    // Glass & effects
    val glassBlur: Float = 28f,
    val glassTransparency: Float = 0.38f,
    val glassRefraction: Boolean = true,
    val shadowIntensity: Float = 0.6f,
    val windowBlur: Boolean = true,
    // Wallpaper
    val wallpaperMode: WallpaperMode = WallpaperMode.GRADIENT,
    val gradientPreset: Int = 0,
    val wallpaperImage: String = "",
    val slideshowImages: List<String> = emptyList(),
    val slideshowMinutes: Int = 30,
    val dayImage: String = "",
    val nightImage: String = "",
    val wpBlur: Float = 0f,
    val wpBrightness: Float = 1f,
    val wpSaturation: Float = 1f,
    val wpContrast: Float = 1f,
    val wpZoom: Float = 1.06f,
    val parallax: Boolean = true,
    val dimWallpaperInDark: Boolean = true,
    // Dynamic Island
    val islandEnabled: Boolean = false,
    val islandWidth: Int = 126,
    val islandHeight: Int = 36,
    val islandOffsetY: Int = 0,
    val islandOffsetX: Int = 0,
    val islandCorner: Int = 20,
    val islandGlow: Boolean = true,
    val islandWaveform: Boolean = true,
    val islandMedia: Boolean = true,
    val islandCharging: Boolean = true,
    val islandNotifications: Boolean = true,
    val islandTimers: Boolean = true,
    val islandProgress: Boolean = true,
    val islandCalls: Boolean = true,
    val islandHideInLandscape: Boolean = true,
    // Control Center
    val ccTiles: List<CcTile> = CcTiles.DEFAULT,
    val ccBlur: Float = 40f,
    val ccTileColor: Long = 0x00000000,
    val ccEnabled: Boolean = true,
    // Notification Center
    val ncEnabled: Boolean = true,
    val ncGroupByApp: Boolean = true,
    val ncSortByPriority: Boolean = false,
    val ncHistory: Boolean = false,
    val ncMaskSensitive: Boolean = false,
    val ncCompact: Boolean = false,
    val ncLargePreviews: Boolean = true,
    val ncSummary: Boolean = true,
    val ncBlacklist: Set<String> = emptySet(),
    // Spotlight
    val searchApps: Boolean = true,
    val searchShortcuts: Boolean = true,
    val searchContacts: Boolean = true,
    val searchCalendar: Boolean = true,
    val searchFiles: Boolean = true,
    val searchSettings: Boolean = true,
    val searchNotes: Boolean = true,
    val searchCalculator: Boolean = true,
    val searchWeb: Boolean = true,
    val searchHistory: Boolean = true,
    val searchEngineUrl: String = "https://duckduckgo.com/?q=%s",
    // Gestures
    val gestures: Map<String, String> = mapOf(
        Gestures.SWIPE_UP to GestureActions.APP_LIBRARY,
        Gestures.SWIPE_DOWN to GestureActions.SPOTLIGHT,
        Gestures.SWIPE_DOWN_LEFT to GestureActions.NOTIFICATION_CENTER,
        Gestures.SWIPE_DOWN_RIGHT to GestureActions.CONTROL_CENTER,
        Gestures.DOUBLE_TAP to GestureActions.NONE,
        Gestures.TRIPLE_TAP to GestureActions.NONE,
        Gestures.TWO_UP to GestureActions.TOOLS,
        Gestures.TWO_DOWN to GestureActions.NOTIFICATION_CENTER,
        Gestures.TWO_LEFT to GestureActions.NONE,
        Gestures.TWO_RIGHT to GestureActions.NONE,
        Gestures.PINCH_IN to GestureActions.EDIT_MODE,
        Gestures.PINCH_OUT to GestureActions.WIDGETS,
        Gestures.DOCK_SWIPE_UP to GestureActions.APP_LIBRARY,
    ),
    val gestureSensitivity: Float = 1f,
    val topRegionFraction: Float = 0.22f,
    // Motion
    val animationSpeed: Float = 1f,
    val transition: TransitionPreset = TransitionPreset.APPLE_SPRING,
    val reduceMotion: Boolean = false,
    val jiggle: Boolean = true,
    val hapticStrength: Int = 1,
    // Performance
    val performance: PerformanceProfile = PerformanceProfile.BALANCED,
    val adaptiveBlur: Boolean = true,
    // Accessibility
    val highContrast: Boolean = false,
    val reduceTransparency: Boolean = false,
    val largeTargets: Boolean = false,
    val leftHanded: Boolean = false,
    val oneHandedMode: Boolean = false,
    val simplifiedMode: Boolean = false,
    val seniorMode: Boolean = false,
    val colorblindFriendly: Boolean = false,
    // Privacy & security
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricEnabled: Boolean = true,
    val protectHiddenApps: Boolean = true,
    val settingsLocked: Boolean = false,
    val protectedFolders: Set<Long> = emptySet(),
    val hiddenFolders: Set<Long> = emptySet(),
    // Profiles
    val activeProfileId: Long = 0,
    // Sidebar
    val sidebarEnabled: Boolean = true,
    val sidebarLeft: Boolean = false,
    val sidebarApps: List<String> = emptyList(),
    val sidebarHandleOffset: Float = 0.35f,
    // StandBy / lock companion
    val standbyClock: ClockStyle = ClockStyle.BOLD,
    val standbyNightMode: Boolean = true,
    val standbyAutoPrompt: Boolean = true,
    val standbyPhotos: List<String> = emptyList(),
    val companionClockFont: LabelFont = LabelFont.ROUNDED,
    val companionClockColor: Long = 0xFFFFFFFF,
    val companionClockTop: Float = 0.18f,
    val companionDepthForeground: String = "",
    val companionBackground: String = "",
    val aodMode: Boolean = false,
    // Backup
    val autoBackup: Boolean = true,
    val lastAutoBackup: Long = 0,
    val backupIncludeNotes: Boolean = true,
    // Developer
    val devShowGrid: Boolean = false,
    val devFrameStats: Boolean = false,
    // Weather (optional integration, uses open-meteo.com when enabled)
    val weatherEnabled: Boolean = false,
    val weatherCelsius: Boolean = true,
    val weatherLat: Double = Double.NaN,
    val weatherLon: Double = Double.NaN,
    // Usage
    val useUsageStats: Boolean = false,
) {
    val hasPin: Boolean get() = pinHash.isNotEmpty()
    fun gesture(id: String): String = gestures[id] ?: GestureActions.NONE
}
