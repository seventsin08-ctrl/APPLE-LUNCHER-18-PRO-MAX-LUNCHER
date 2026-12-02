package com.ultimate.launcher.data.icons

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class IconPack(val packageName: String, val label: String)

/**
 * Third-party icon pack support using the widely adopted ADW / Nova / GO "appfilter.xml" format.
 * Packs are discovered through their public theme intents; no special permission is needed.
 */
class IconPackManager(private val context: Context) {
    private val pm = context.packageManager
    private val cache = HashMap<String, Map<String, String>>()

    fun installedPacks(): List<IconPack> {
        val intents = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme", "com.teslacoilsw.launcher.THEME")
        val seen = LinkedHashMap<String, IconPack>()
        for (action in intents) {
            val list = runCatching { pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA) }.getOrDefault(emptyList())
            for (ri in list) {
                val pkg = ri.activityInfo.packageName
                if (pkg !in seen) seen[pkg] = IconPack(pkg, ri.loadLabel(pm).toString())
            }
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    /** Map of "pkg/cls" to drawable name. */
    fun appFilter(packName: String): Map<String, String> = cache.getOrPut(packName) { parse(packName) }

    private fun parse(packName: String): Map<String, String> {
        val out = HashMap<String, String>()
        runCatching {
            val res = pm.getResourcesForApplication(packName)
            val id = res.getIdentifier("appfilter", "xml", packName)
            val parser: XmlPullParser = if (id != 0) res.getXml(id) else {
                val input = res.assets.open("appfilter.xml")
                XmlPullParserFactory.newInstance().newPullParser().apply { setInput(input, "utf-8") }
            }
            var ev = parser.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (comp != null && drawable != null && comp.startsWith("ComponentInfo{")) {
                        out[comp.removePrefix("ComponentInfo{").removeSuffix("}")] = drawable
                    }
                }
                ev = parser.next()
            }
        }
        return out
    }

    fun iconFor(packName: String, pkg: String, cls: String): Drawable? {
        val name = appFilter(packName)["$pkg/$cls"] ?: appFilter(packName).entries.firstOrNull { it.key.startsWith("$pkg/") }?.value ?: return null
        return drawable(packName, name)
    }

    fun drawable(packName: String, name: String): Drawable? = runCatching {
        val res = pm.getResourcesForApplication(packName)
        val id = res.getIdentifier(name, "drawable", packName)
        if (id == 0) null else res.getDrawable(id, null)
    }.getOrNull()

    /** All drawable names of a pack (for the per-app icon picker). */
    fun allIcons(packName: String): List<String> = appFilter(packName).values.distinct().sorted()
}
