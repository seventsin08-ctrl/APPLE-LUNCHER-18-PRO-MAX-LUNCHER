package com.ultimate.launcher.data.search

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.db.NoteEntity
import com.ultimate.launcher.data.settings.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface SearchResult {
    val id: String
    data class App(val app: AppInfo, val score: Int) : SearchResult { override val id = "app:" + app.key }
    data class Shortcut(val info: ShortcutInfo, val appLabel: String) : SearchResult { override val id = "sc:" + info.`package` + info.id }
    data class Contact(val name: String, val uri: Uri, val photo: Uri?, val number: String?) : SearchResult { override val id = "ct:$uri" }
    data class Event(val title: String, val begin: Long, val location: String, val eventId: Long) : SearchResult { override val id = "ev:$eventId:$begin" }
    data class FileItem(val name: String, val uri: Uri, val mime: String, val size: Long) : SearchResult { override val id = "f:$uri" }
    data class SettingItem(val title: String, val action: String, val keywords: String) : SearchResult { override val id = "set:$action" }
    data class Note(val note: NoteEntity) : SearchResult { override val id = "note:${note.id}" }
    data class Calculation(val expression: String, val result: String) : SearchResult { override val id = "calc" }
    data class Conversion(val text: String) : SearchResult { override val id = "conv" }
    data class Web(val query: String) : SearchResult { override val id = "web" }
}

data class SearchResults(
    val query: String,
    val top: SearchResult? = null,
    val apps: List<SearchResult.App> = emptyList(),
    val shortcuts: List<SearchResult.Shortcut> = emptyList(),
    val contacts: List<SearchResult.Contact> = emptyList(),
    val events: List<SearchResult.Event> = emptyList(),
    val files: List<SearchResult.FileItem> = emptyList(),
    val settings: List<SearchResult.SettingItem> = emptyList(),
    val notes: List<SearchResult.Note> = emptyList(),
    val calculation: SearchResult.Calculation? = null,
    val conversion: SearchResult.Conversion? = null,
    val web: SearchResult.Web? = null,
)

/** Local-first universal search. Every source respects its toggle and its runtime permission. */
class SearchEngine(private val context: Context) {

    val settingsIndex: List<SearchResult.SettingItem> = listOf(
        SearchResult.SettingItem("Wi-Fi", Settings.ACTION_WIFI_SETTINGS, "wifi wireless network internet"),
        SearchResult.SettingItem("Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS, "bluetooth pair headphones"),
        SearchResult.SettingItem("Mobile network", Settings.ACTION_NETWORK_OPERATOR_SETTINGS, "cellular data sim carrier"),
        SearchResult.SettingItem("Airplane mode", Settings.ACTION_AIRPLANE_MODE_SETTINGS, "flight airplane"),
        SearchResult.SettingItem("Display & brightness", Settings.ACTION_DISPLAY_SETTINGS, "screen brightness dark theme font"),
        SearchResult.SettingItem("Sound & vibration", Settings.ACTION_SOUND_SETTINGS, "volume ringtone vibrate"),
        SearchResult.SettingItem("Battery", Intent.ACTION_POWER_USAGE_SUMMARY, "battery power usage saver"),
        SearchResult.SettingItem("Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "storage space disk"),
        SearchResult.SettingItem("Apps", Settings.ACTION_APPLICATION_SETTINGS, "applications manage apps"),
        SearchResult.SettingItem("Default apps", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, "default launcher home browser"),
        SearchResult.SettingItem("Location", Settings.ACTION_LOCATION_SOURCE_SETTINGS, "gps location"),
        SearchResult.SettingItem("Security", Settings.ACTION_SECURITY_SETTINGS, "lock screen password fingerprint face"),
        SearchResult.SettingItem("Privacy", Settings.ACTION_PRIVACY_SETTINGS, "privacy permissions"),
        SearchResult.SettingItem("Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS, "accessibility talkback magnification"),
        SearchResult.SettingItem("Date & time", Settings.ACTION_DATE_SETTINGS, "time date clock timezone"),
        SearchResult.SettingItem("Language & input", Settings.ACTION_LOCALE_SETTINGS, "language keyboard locale"),
        SearchResult.SettingItem("Notifications", "android.settings.ALL_APPS_NOTIFICATION_SETTINGS", "notifications alerts"),
        SearchResult.SettingItem("Hotspot & tethering", "android.settings.TETHER_SETTINGS", "hotspot tether"),
        SearchResult.SettingItem("VPN", Settings.ACTION_VPN_SETTINGS, "vpn"),
        SearchResult.SettingItem("NFC", Settings.ACTION_NFC_SETTINGS, "nfc tap pay"),
        SearchResult.SettingItem("Cast", Settings.ACTION_CAST_SETTINGS, "cast screen mirror"),
        SearchResult.SettingItem("Night Light", Settings.ACTION_NIGHT_DISPLAY_SETTINGS, "night light eye comfort blue"),
        SearchResult.SettingItem("Do Not Disturb", "android.settings.ZEN_MODE_SETTINGS", "dnd do not disturb focus"),
        SearchResult.SettingItem("Developer options", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "developer usb debugging"),
        SearchResult.SettingItem("About phone", Settings.ACTION_DEVICE_INFO_SETTINGS, "about device model version"),
        SearchResult.SettingItem("Wallpaper", Intent.ACTION_SET_WALLPAPER, "wallpaper background"),
    )

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    suspend fun search(
        query: String,
        s: LauncherSettings,
        apps: List<AppInfo>,
        shortcuts: () -> List<ShortcutInfo>,
        notes: List<NoteEntity>,
        appLabel: (String) -> String,
        includeHidden: Boolean = false,
    ): SearchResults = withContext(Dispatchers.Default) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext SearchResults(query)
        val appResults = if (s.searchApps) apps.asSequence()
            .filter { includeHidden || !it.hidden }
            .map { SearchResult.App(it, maxOf(FuzzyMatcher.score(q, it.label), FuzzyMatcher.score(q, it.systemLabel) - 50)) }
            .filter { it.score > 0 }
            .sortedWith(compareByDescending<SearchResult.App> { it.score + (it.app.launchCount.coerceAtMost(50)) }.thenBy { it.app.label })
            .take(12).toList() else emptyList()
        val calc = if (s.searchCalculator && Calculator.looksLikeExpression(q)) Calculator.evaluate(q)?.let { SearchResult.Calculation(q, Calculator.format(it)) } else null
        val conv = if (s.searchCalculator) UnitConverter.convert(q)?.let { SearchResult.Conversion(it.text) } else null
        val sc = if (s.searchShortcuts && q.length >= 2) runCatching { shortcuts() }.getOrDefault(emptyList())
            .mapNotNull { info -> val sc = FuzzyMatcher.score(q, info.shortLabel?.toString() ?: ""); if (sc >= 400) sc to info else null }
            .sortedByDescending { it.first }.take(6).map { SearchResult.Shortcut(it.second, appLabel(it.second.`package`)) } else emptyList()
        val settings = if (s.searchSettings) settingsIndex.map { it to maxOf(FuzzyMatcher.score(q, it.title), if (it.keywords.contains(q.lowercase())) 500 else 0) }
            .filter { it.second >= 400 }.sortedByDescending { it.second }.take(5).map { it.first } else emptyList()
        val noteRes = if (s.searchNotes) notes.filter { FuzzyMatcher.normalize(it.title + " " + it.body).contains(FuzzyMatcher.normalize(q)) }.take(5).map { SearchResult.Note(it) } else emptyList()
        val contacts = if (s.searchContacts && q.length >= 2 && granted(Manifest.permission.READ_CONTACTS)) contacts(q) else emptyList()
        val events = if (s.searchCalendar && q.length >= 2 && granted(Manifest.permission.READ_CALENDAR)) events(q) else emptyList()
        val files = if (s.searchFiles && q.length >= 3 && mediaGranted()) files(q) else emptyList()
        val web = if (s.searchWeb) SearchResult.Web(q) else null
        val top: SearchResult? = calc ?: conv ?: appResults.firstOrNull()?.takeIf { it.score >= 600 } ?: contacts.firstOrNull()
        SearchResults(q, top, appResults, sc, contacts, events, files, settings, noteRes, calc, conv, web)
    }

    private fun mediaGranted() = if (Build.VERSION.SDK_INT >= 33) granted(Manifest.permission.READ_MEDIA_IMAGES) else granted(Manifest.permission.READ_EXTERNAL_STORAGE)

    private fun contacts(q: String): List<SearchResult.Contact> = runCatching {
        val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(q))
        val out = ArrayList<SearchResult.Contact>()
        context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY, ContactsContract.Contacts.PHOTO_THUMBNAIL_URI), null, null, null)?.use { c ->
            while (c.moveToNext() && out.size < 6) {
                val id = c.getLong(0)
                val lookup = c.getString(1)
                val name = c.getString(2) ?: continue
                val photo = c.getString(3)?.let(Uri::parse)
                out += SearchResult.Contact(name, ContactsContract.Contacts.getLookupUri(id, lookup), photo, null)
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun events(q: String): List<SearchResult.Event> = runCatching {
        val now = System.currentTimeMillis()
        val b = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(b, now - 7L * 86400000)
        ContentUris.appendId(b, now + 90L * 86400000)
        val out = ArrayList<SearchResult.Event>()
        context.contentResolver.query(
            b.build(),
            arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.EVENT_ID),
            "${CalendarContract.Instances.TITLE} LIKE ?", arrayOf("%$q%"), "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { c -> while (c.moveToNext() && out.size < 5) out += SearchResult.Event(c.getString(0) ?: "", c.getLong(1), c.getString(2) ?: "", c.getLong(3)) }
        out
    }.getOrDefault(emptyList())

    private fun files(q: String): List<SearchResult.FileItem> = runCatching {
        val out = ArrayList<SearchResult.FileItem>()
        val uri = MediaStore.Files.getContentUri("external")
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DISPLAY_NAME, MediaStore.Files.FileColumns.MIME_TYPE, MediaStore.Files.FileColumns.SIZE),
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?", arrayOf("%$q%"), "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
        )?.use { c ->
            while (c.moveToNext() && out.size < 6) out += SearchResult.FileItem(c.getString(1) ?: "", ContentUris.withAppendedId(uri, c.getLong(0)), c.getString(2) ?: "*/*", c.getLong(3))
        }
        out
    }.getOrDefault(emptyList())

    fun webIntent(q: String, template: String): Intent {
        val url = template.replace("%s", Uri.encode(q))
        return Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
