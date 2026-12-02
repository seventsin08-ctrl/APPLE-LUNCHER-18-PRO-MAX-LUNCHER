package com.ultimate.launcher.ui.widgets

import kotlinx.serialization.Serializable

/** A launcher-native widget type with its default and allowed sizes. */
data class WidgetKind(val id: String, val title: String, val description: String, val sizes: List<Pair<Int, Int>>, val category: String)

object WidgetCatalog {
    val kinds = listOf(
        WidgetKind("AT_A_GLANCE", "At a Glance", "Date, next event, battery and weather", listOf(4 to 1, 4 to 2), "Smart"),
        WidgetKind("CLOCK_ANALOG", "Analog Clock", "Classic clock face", listOf(1 to 1, 2 to 2), "Clock"),
        WidgetKind("CLOCK_DIGITAL", "Digital Clock", "Large time and date", listOf(2 to 1, 4 to 2, 2 to 2), "Clock"),
        WidgetKind("FLIP_CLOCK", "Flip Clock", "Split-flap style clock", listOf(4 to 2, 2 to 1), "Clock"),
        WidgetKind("WORLD_CLOCK", "World Clock", "Times in several cities", listOf(4 to 2, 2 to 2), "Clock"),
        WidgetKind("CALENDAR", "Calendar", "Month view of today", listOf(2 to 2, 4 to 4), "Calendar"),
        WidgetKind("AGENDA", "Up Next", "Upcoming calendar events", listOf(4 to 2, 2 to 2, 4 to 4), "Calendar"),
        WidgetKind("SCHEDULE", "Daily Schedule", "Today's events on a timeline", listOf(4 to 4, 2 to 4), "Calendar"),
        WidgetKind("WEATHER", "Weather", "Current conditions (optional online service)", listOf(2 to 2, 4 to 2), "Smart"),
        WidgetKind("BATTERY", "Batteries", "Battery level and charging state", listOf(2 to 2, 4 to 2, 1 to 1), "Device"),
        WidgetKind("CHARGING", "Charging", "Animated charging status", listOf(2 to 2, 4 to 2), "Device"),
        WidgetKind("STORAGE", "Storage", "Internal storage usage", listOf(2 to 2, 4 to 2), "Device"),
        WidgetKind("MEMORY", "Memory", "RAM usage reported by Android", listOf(2 to 2, 4 to 2), "Device"),
        WidgetKind("DEVICE_INFO", "Device Info", "Model, Android version, display", listOf(4 to 2, 2 to 2), "Device"),
        WidgetKind("CPU", "Processor", "CPU cores and ABI", listOf(2 to 2), "Device"),
        WidgetKind("NETWORK", "Network", "Connection type and status", listOf(2 to 1, 2 to 2), "Device"),
        WidgetKind("MUSIC", "Now Playing", "Media controls (needs notification access)", listOf(4 to 2, 2 to 2), "Media"),
        WidgetKind("PHOTO", "Photo", "A photo you choose", listOf(2 to 2, 4 to 2, 4 to 4), "Media"),
        WidgetKind("SLIDESHOW", "Photo Shuffle", "Rotates through chosen photos", listOf(2 to 2, 4 to 4), "Media"),
        WidgetKind("NOTES", "Notes", "Latest notes", listOf(2 to 2, 4 to 2), "Productivity"),
        WidgetKind("STICKY", "Sticky Note", "An editable sticky note", listOf(2 to 2, 1 to 1, 4 to 2), "Productivity"),
        WidgetKind("TODO", "To-Do", "Tap to complete tasks", listOf(2 to 2, 4 to 2, 4 to 4), "Productivity"),
        WidgetKind("REMINDERS", "Reminders", "Upcoming reminders", listOf(2 to 2, 4 to 2), "Productivity"),
        WidgetKind("COUNTDOWN", "Countdown", "Days until a date", listOf(2 to 2, 2 to 1), "Productivity"),
        WidgetKind("TIMER", "Timer", "Start a quick timer", listOf(2 to 2, 2 to 1), "Productivity"),
        WidgetKind("STOPWATCH", "Stopwatch", "Start / lap / reset", listOf(2 to 2), "Productivity"),
        WidgetKind("CALCULATOR", "Calculator", "A compact calculator", listOf(2 to 2, 4 to 4), "Productivity"),
        WidgetKind("HABITS", "Habits", "Today's habit check-ins", listOf(2 to 2, 4 to 2), "Productivity"),
        WidgetKind("SCREEN_TIME", "Screen Time", "Today's app usage (needs usage access)", listOf(4 to 2, 2 to 2), "Smart"),
        WidgetKind("SHORTCUTS", "App Shortcuts", "Shortcuts of chosen apps", listOf(4 to 2, 2 to 2), "Apps"),
        WidgetKind("FREQUENT", "Frequently Used", "Your most-launched apps", listOf(4 to 1, 4 to 2), "Apps"),
        WidgetKind("SUGGESTIONS", "Siri-style Suggestions", "Apps suggested for this time of day", listOf(4 to 1, 4 to 2), "Apps"),
        WidgetKind("CONTACTS", "Contacts", "Starred contacts (needs contacts permission)", listOf(4 to 1, 4 to 2, 2 to 2), "Apps"),
        WidgetKind("QUICK_SETTINGS", "Quick Settings", "Flashlight, Wi-Fi, Bluetooth panels", listOf(4 to 1, 2 to 2), "Device"),
        WidgetKind("FLASHLIGHT", "Flashlight", "Toggle the torch", listOf(1 to 1), "Device"),
        WidgetKind("QUOTE", "Quote", "A daily quote", listOf(4 to 2, 2 to 2), "Text"),
        WidgetKind("TEXT", "Custom Text", "Your own text", listOf(2 to 1, 4 to 1, 2 to 2, 4 to 2), "Text"),
        WidgetKind("IMAGE", "Custom Image", "An image without frame", listOf(1 to 1, 2 to 2, 4 to 2), "Text"),
        WidgetKind("SPACER", "Transparent Spacer", "An invisible block to shape your layout", listOf(1 to 1, 2 to 1, 4 to 1), "Text"),
        WidgetKind("DESIGNED", "Custom Designed", "Built in the widget designer", listOf(2 to 2, 4 to 2, 4 to 4), "Text"),
    )

    fun find(id: String?) = kinds.firstOrNull { it.id == id }
}

/** Per-widget appearance and data configuration, stored as JSON in the item's config. */
@Serializable
data class WidgetConfig(
    val opacity: Float = 1f,
    val corner: Int = 26,
    val background: Long = 0,        // 0 = theme glass
    val textColor: Long = 0,         // 0 = theme text
    val text: String = "",
    val image: String = "",
    val images: List<String> = emptyList(),
    val targetDate: Long = 0,
    val apps: List<String> = emptyList(),
    val zones: List<String> = listOf("America/New_York", "Europe/London", "Asia/Tokyo"),
    val noteId: Long = 0,
    val showSeconds: Boolean = false,
    val design: List<DesignElement> = emptyList(),
    val intervalSec: Int = 12,
)

@Serializable
data class DesignElement(
    val type: String, // TEXT, CLOCK, DATE, BATTERY, RECT, CIRCLE, IMAGE, APP
    val x: Float = 0.1f,
    val y: Float = 0.1f,
    val w: Float = 0.4f,
    val h: Float = 0.2f,
    val text: String = "",
    val color: Long = 0xFFFFFFFF,
    val size: Float = 18f,
    val bold: Boolean = false,
    val image: String = "",
    val app: String = "",
)
