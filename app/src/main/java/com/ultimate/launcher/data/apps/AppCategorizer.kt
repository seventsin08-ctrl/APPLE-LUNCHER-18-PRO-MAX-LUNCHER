package com.ultimate.launcher.data.apps

import android.content.pm.ApplicationInfo

/**
 * Automatic categorisation: uses the Android manifest category (API 26+) and falls back to
 * package-name heuristics. Users can override the result per app (stored in app_meta.category).
 */
object AppCategorizer {
    private val keywordMap: List<Pair<AppCategory, List<String>>> = listOf(
        AppCategory.SOCIAL to listOf("whatsapp", "telegram", "messenger", "facebook", "instagram", "twitter", "snapchat", "discord", "signal", "mms", "messaging", "dialer", "contacts", "phone", "linkedin", "reddit", "threads", "wechat", "line", "viber", "skype", "tiktok", "mastodon", "bluesky"),
        AppCategory.GAMES to listOf("game", "games", "puzzle", "supercell", "king.", "roblox", "mojang", "epicgames", "chess"),
        AppCategory.ENTERTAINMENT to listOf("youtube", "netflix", "spotify", "music", "video", "player", "tv", "twitch", "disney", "primevideo", "podcast", "soundcloud", "deezer", "tidal", "hulu", "hbo", "plex"),
        AppCategory.CREATIVITY to listOf("camera", "photo", "gallery", "editor", "canva", "lightroom", "snapseed", "picsart", "draw", "sketch", "studio", "recorder"),
        AppCategory.PRODUCTIVITY to listOf("docs", "sheets", "slides", "office", "word", "excel", "powerpoint", "notion", "drive", "calendar", "mail", "gmail", "outlook", "bank", "pay", "wallet", "finance", "keep", "todo", "tasks", "evernote", "slack", "teams", "zoom", "meet", "authenticator"),
        AppCategory.INFO to listOf("news", "reader", "kindle", "books", "weather", "wikipedia", "medium", "feedly", "rss", "magazine"),
        AppCategory.SHOPPING to listOf("shop", "amazon", "ebay", "store", "food", "uber.eats", "doordash", "deliveroo", "grubhub", "aliexpress", "temu", "shein", "etsy", "market"),
        AppCategory.TRAVEL to listOf("maps", "uber", "lyft", "airbnb", "booking", "travel", "transit", "waze", "flight", "trip", "navigation", "bolt", "grab"),
        AppCategory.HEALTH to listOf("health", "fit", "fitness", "strava", "workout", "sleep", "meditation", "calm", "headspace", "steps", "yoga"),
        AppCategory.EDUCATION to listOf("duolingo", "learn", "edu", "classroom", "school", "course", "khan", "quizlet", "coursera", "udemy"),
        AppCategory.UTILITIES to listOf("settings", "clock", "calculator", "files", "filemanager", "browser", "chrome", "firefox", "vpn", "launcher", "keyboard", "flashlight", "scanner", "security", "backup", "compass", "android", "store", "vending", "play"),
    )

    fun categorize(packageName: String, appInfo: ApplicationInfo?): AppCategory {
        if (appInfo != null) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.ENTERTAINMENT
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.CREATIVITY
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.INFO
                ApplicationInfo.CATEGORY_MAPS -> return AppCategory.TRAVEL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> return AppCategory.UTILITIES
                else -> {}
            }
        }
        return categorizeByName(packageName)
    }

    fun categorizeByName(packageName: String): AppCategory {
        val p = packageName.lowercase()
        for ((cat, words) in keywordMap) if (words.any { p.contains(it) }) return cat
        return AppCategory.OTHER
    }
}
