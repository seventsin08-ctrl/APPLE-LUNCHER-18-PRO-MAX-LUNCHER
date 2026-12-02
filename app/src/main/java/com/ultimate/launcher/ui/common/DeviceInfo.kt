package com.ultimate.launcher.ui.common

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import java.util.Calendar

data class CalEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean, val location: String, val color: Int)
data class StarredContact(val name: String, val uri: Uri, val photo: Uri?)
data class UsageEntry(val packageName: String, val millis: Long)

/** Read-only device data helpers (each one checks its permission and fails soft). */
object DeviceInfo {
    fun storage(): Pair<Long, Long> = runCatching {
        val st = StatFs(Environment.getDataDirectory().path)
        (st.totalBytes - st.availableBytes) to st.totalBytes
    }.getOrDefault(0L to 1L)

    fun memory(ctx: Context): Pair<Long, Long> {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return (mi.totalMem - mi.availMem) to mi.totalMem
    }

    fun formatBytes(b: Long): String {
        val gb = b / 1_000_000_000.0
        return if (gb >= 1) String.format("%.1f GB", gb) else String.format("%.0f MB", b / 1_000_000.0)
    }

    fun has(ctx: Context, perm: String) = ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

    fun events(ctx: Context, fromMs: Long, toMs: Long, limit: Int = 20): List<CalEvent> {
        if (!has(ctx, Manifest.permission.READ_CALENDAR)) return emptyList()
        return runCatching {
            val b = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(b, fromMs); ContentUris.appendId(b, toMs)
            val out = ArrayList<CalEvent>()
            ctx.contentResolver.query(
                b.build(),
                arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.DISPLAY_COLOR),
                null, null, "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c -> while (c.moveToNext() && out.size < limit) out += CalEvent(c.getLong(0), c.getString(1) ?: "(No title)", c.getLong(2), c.getLong(3), c.getInt(4) == 1, c.getString(5) ?: "", c.getInt(6)) }
            out
        }.getOrDefault(emptyList())
    }

    fun todayRange(): Pair<Long, Long> {
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        return c.timeInMillis to c.timeInMillis + 86_400_000L
    }

    fun starredContacts(ctx: Context, limit: Int = 8): List<StarredContact> {
        if (!has(ctx, Manifest.permission.READ_CONTACTS)) return emptyList()
        return runCatching {
            val out = ArrayList<StarredContact>()
            ctx.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY, ContactsContract.Contacts.PHOTO_THUMBNAIL_URI),
                "${ContactsContract.Contacts.STARRED}=1", null, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            )?.use { c -> while (c.moveToNext() && out.size < limit) out += StarredContact(c.getString(2) ?: "", ContactsContract.Contacts.getLookupUri(c.getLong(0), c.getString(1)), c.getString(3)?.let(Uri::parse)) }
            out
        }.getOrDefault(emptyList())
    }

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        else @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageToday(ctx: Context): List<UsageEntry> {
        if (!hasUsageAccess(ctx)) return emptyList()
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val (start, _) = todayRange()
        return runCatching {
            usm.queryAndAggregateUsageStats(start, System.currentTimeMillis()).values
                .filter { it.totalTimeInForeground > 60_000 && it.packageName != ctx.packageName }
                .sortedByDescending { it.totalTimeInForeground }
                .map { UsageEntry(it.packageName, it.totalTimeInForeground) }
        }.getOrDefault(emptyList())
    }

    fun formatDuration(ms: Long): String {
        val m = ms / 60000
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }

    val quotes = listOf(
        "The secret of getting ahead is getting started." to "Mark Twain",
        "Simplicity is the ultimate sophistication." to "Leonardo da Vinci (attributed)",
        "Well begun is half done." to "Aristotle",
        "It always seems impossible until it's done." to "Nelson Mandela",
        "Knowing is not enough; we must apply." to "Johann Wolfgang von Goethe",
        "The best way out is always through." to "Robert Frost",
        "Energy and persistence conquer all things." to "Benjamin Franklin",
        "Do what you can, with what you have, where you are." to "Theodore Roosevelt",
        "Quality is not an act, it is a habit." to "Will Durant (on Aristotle)",
        "Little by little, one travels far." to "J. R. R. Tolkien",
        "What we think, we become." to "Buddha (attributed)",
        "Action is the foundational key to all success." to "Pablo Picasso",
    )
}
