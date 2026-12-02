package com.ultimate.launcher.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ultimate.launcher.data.automation.RuleActions
import com.ultimate.launcher.data.automation.Triggers
import com.ultimate.launcher.data.db.AutomationRuleEntity
import com.ultimate.launcher.data.db.Containers
import com.ultimate.launcher.data.db.ItemEntity
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.data.db.ProfileEntity
import com.ultimate.launcher.data.settings.Appearance
import com.ultimate.launcher.data.settings.GestureActions
import com.ultimate.launcher.data.settings.Gestures
import com.ultimate.launcher.data.settings.LauncherSettings
import com.ultimate.launcher.data.settings.WallpaperMode
import com.ultimate.launcher.ui.common.DeviceInfo
import com.ultimate.launcher.ui.wallpaper.WallpaperEngine
import com.ultimate.launcher.ui.widgets.DesignElement
import com.ultimate.launcher.ui.widgets.DesignElementView
import com.ultimate.launcher.ui.widgets.WidgetConfig
import com.ultimate.launcher.ui.widgets.encodeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun CustomScreen(act: SettingsActivity, s: LauncherSettings, route: String, back: () -> Unit) {
    val title = when (route) {
        "wallpaper" -> "Wallpaper"; "gestures" -> "Gestures"; "profiles" -> "Focus Profiles"; "automation" -> "Automation"
        "privacy" -> "Privacy Dashboard"; "permissions" -> "Permissions"; "hidden" -> "Hidden Applications"; "appmanager" -> "Applications"
        "backup" -> "Backup Manager"; "designer" -> "Widget Designer"; "iconpack" -> "Icon Pack"; "colors" -> "Colours"
        "dock_color" -> "Dock Colour"; "nc_blacklist" -> "Blocked Apps"; else -> route
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item { TitleBar(title, back) }
        item {
            when (route) {
                "wallpaper" -> WallpaperScreen(act, s)
                "gestures" -> GestureScreen(act, s)
                "profiles" -> ProfilesScreen(act)
                "automation" -> AutomationScreen(act)
                "privacy" -> PrivacyScreen(act, s)
                "permissions" -> PermissionsScreen(act)
                "hidden" -> HiddenScreen(act, s)
                "appmanager" -> AppManagerScreen(act)
                "backup" -> BackupScreen(act)
                "designer" -> DesignerScreen(act)
                "iconpack" -> IconPackScreen(act, s)
                "colors" -> ColorsScreen(act, s)
                "dock_color" -> Group { ColorPick(s.dockColor) { c -> act.update { it.copy(dockColor = c) } } }
                "nc_blacklist" -> BlacklistScreen(act, s)
            }
        }
        item { Spacer(Modifier.height(60.dp)) }
    }
}

private val palette = listOf(0xFF0A84FF, 0xFF30D158, 0xFFFF9F0A, 0xFFFF453A, 0xFFBF5AF2, 0xFF5E5CE6, 0xFFFF375F, 0xFF64D2FF, 0xFFFFD60A, 0xFFFFFFFF, 0xFF8E8E93, 0xFF1C1C1E, 0xFF000000, 0x33FFFFFF, 0x66000000)

@Composable
fun ColorPick(selected: Long, onPick: (Long) -> Unit) {
    LazyRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(palette) { c ->
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(c)).border(if (c == selected) 3.dp else 1.dp, if (c == selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape).clickable { onPick(c) })
        }
    }
}

@Composable
private fun Line(text: String, sub: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
            if (sub != null) Text(sub, fontSize = 12.sp, color = Color.Gray)
        }
        trailing()
    }
}

@Composable
private fun Btn(text: String, destructive: Boolean = false, onClick: () -> Unit) =
    Text(text, color = if (destructive) Color(0xFFFF3B30) else MaterialTheme.colorScheme.primary, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp))

// ------------------------------------------------------------------------------- wallpaper

@Composable
fun WallpaperScreen(act: SettingsActivity, s: LauncherSettings) {
    val g = act.g
    Group {
        Line("Mode", s.wallpaperMode.title)
        LazyRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WallpaperMode.entries) { m ->
                Text(m.title, color = if (m == s.wallpaperMode) Color.White else MaterialTheme.colorScheme.onSurface, modifier = Modifier.clip(RoundedCornerShape(50)).background(if (m == s.wallpaperMode) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.2f)).clickable { act.update { it.copy(wallpaperMode = m) } }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Gradients", Modifier.padding(horizontal = 16.dp), color = Color.Gray, fontSize = 13.sp)
        LazyRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(WallpaperEngine.PRESETS.indices.toList()) { i ->
                val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null) { value = withContext(Dispatchers.Default) { g.wallpaper.renderGradient(WallpaperEngine.PRESETS[i], 90, 180).asImageBitmap() } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp, 128.dp).clip(RoundedCornerShape(12.dp)).border(if (s.gradientPreset == i) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)).clickable {
                        act.update { it.copy(gradientPreset = i, wallpaperMode = if (it.wallpaperMode == WallpaperMode.ANIMATED) WallpaperMode.ANIMATED else WallpaperMode.GRADIENT) }
                    }) { bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
                    Text(WallpaperEngine.PRESETS[i].name, fontSize = 11.sp, color = Color.Gray)
                }
            }
        }
        Btn("Choose photo…") { act.pickImage { u -> act.lifecycleScope.launch { g.wallpaper.importImage(u)?.let { p -> act.update { it.copy(wallpaperImage = p, wallpaperMode = WallpaperMode.IMAGE) } } } } }
        Btn("Add slideshow photo… (${s.slideshowImages.size})") { act.pickImage { u -> act.lifecycleScope.launch { g.wallpaper.importImage(u)?.let { p -> act.update { it.copy(slideshowImages = it.slideshowImages + p, wallpaperMode = WallpaperMode.SLIDESHOW) } } } } }
        if (s.slideshowImages.isNotEmpty()) Btn("Clear slideshow", true) { act.update { it.copy(slideshowImages = emptyList()) } }
        Btn("Day photo (time-based)…") { act.pickImage { u -> act.lifecycleScope.launch { g.wallpaper.importImage(u)?.let { p -> act.update { it.copy(dayImage = p, wallpaperMode = WallpaperMode.TIME_BASED) } } } } }
        Btn("Night photo (time-based)…") { act.pickImage { u -> act.lifecycleScope.launch { g.wallpaper.importImage(u)?.let { p -> act.update { it.copy(nightImage = p, wallpaperMode = WallpaperMode.TIME_BASED) } } } } }
        Btn("Live wallpaper (system picker)…") { act.startIntent(Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); act.update { it.copy(wallpaperMode = WallpaperMode.SYSTEM) } }
    }
    Group {
        Text("Editor", Modifier.padding(16.dp, 10.dp), color = Color.Gray, fontSize = 13.sp)
        SliderLine("Slideshow interval (min)", s.slideshowMinutes.toFloat(), 1f..240f) { v -> act.update { it.copy(slideshowMinutes = v.toInt()) } }
        SliderLine("Blur", s.wpBlur, 0f..60f) { v -> act.update { it.copy(wpBlur = v) } }
        SliderLine("Brightness", s.wpBrightness, 0.3f..1.5f) { v -> act.update { it.copy(wpBrightness = v) } }
        SliderLine("Saturation", s.wpSaturation, 0f..2f) { v -> act.update { it.copy(wpSaturation = v) } }
        SliderLine("Contrast", s.wpContrast, 0.5f..1.5f) { v -> act.update { it.copy(wpContrast = v) } }
        SliderLine("Zoom (parallax room)", s.wpZoom, 1f..1.3f) { v -> act.update { it.copy(wpZoom = v) } }
        Line("Dim in dark mode", trailing = { Switch(s.dimWallpaperInDark, { v -> act.update { it.copy(dimWallpaperInDark = v) } }) })
    }
    Group {
        Btn("Apply to Android Home Screen") { act.applyWallpaper(home = true, lock = false) }
        Btn("Apply to Android Lock Screen") { act.applyWallpaper(home = false, lock = true) }
        Btn("Apply to both") { act.applyWallpaper(home = true, lock = true) }
    }
}

@Composable
fun SliderLine(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onDone: (Float) -> Unit) {
    var v by remember(label) { mutableStateOf(value) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text("$label: ${if (range.endInclusive <= 2f) String.format("%.2f", v) else v.toInt().toString()}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        Slider(v, { v = it }, valueRange = range, onValueChangeFinished = { onDone(v) })
    }
}

// ------------------------------------------------------------------------------- gestures

@Composable
fun GestureScreen(act: SettingsActivity, s: LauncherSettings) {
    val apps by act.g.apps.apps.collectAsStateWithLifecycle()
    Group {
        Gestures.ALL.forEach { gid ->
            var open by remember { mutableStateOf(false) }
            var pickApp by remember { mutableStateOf(false) }
            Box {
                Line(Gestures.title(gid), GestureActions.title(s.gesture(gid)) + (s.gesture(gid).substringAfter(':', "").let { k -> if (k.isNotEmpty()) " · " + (apps.firstOrNull { it.key == k }?.label ?: k) else "" }), onClick = { open = true })
                DropdownMenu(open, { open = false }) {
                    GestureActions.ALL.forEach { a ->
                        DropdownMenuItem({ Text(GestureActions.title(a)) }, {
                            open = false
                            if (a == GestureActions.OPEN_APP) pickApp = true else act.update { it.copy(gestures = it.gestures + (gid to a)) }
                        })
                    }
                }
                DropdownMenu(pickApp, { pickApp = false }) {
                    apps.filter { !it.hidden }.forEach { a -> DropdownMenuItem({ Text(a.label) }, { pickApp = false; act.update { it.copy(gestures = it.gestures + (gid to "${GestureActions.OPEN_APP}:${a.key}")) } }) }
                }
            }
        }
    }
    Group { Line("Conflicts", "System edge-swipes (Back, Home) are handled by Android first; the launcher only reacts to swipes that start inside its content.") }
}

// ------------------------------------------------------------------------------- profiles & automation

@Composable
fun ProfilesScreen(act: SettingsActivity) {
    val g = act.g
    val profiles by g.db.profileDao().observe().collectAsStateWithLifecycle(emptyList())
    val pages by g.layout.pages.collectAsStateWithLifecycle(emptyList())
    val s by g.settings.settings.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ProfileEntity?>(null) }
    Group {
        Line("Off", if (s.activeProfileId == 0L) "Active" else null, onClick = { act.lifecycleScope.launch { g.automation.activateProfile(0) } })
        profiles.forEach { p -> Line(p.name, (if (p.id == s.activeProfileId) "Active · " else "") + "tap to activate, hold row ›", onClick = { act.lifecycleScope.launch { g.automation.activateProfile(p.id) } }, trailing = { Text("Edit", color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { editing = p }.padding(8.dp)) }) }
        Btn("New profile") { editing = ProfileEntity(name = "New profile") }
    }
    editing?.let { p ->
        var e by remember(p.id, p.name) { mutableStateOf(p) }
        Group {
            OutlinedTextField(e.name, { e = e.copy(name = it) }, Modifier.fillMaxWidth().padding(12.dp), label = { Text("Name") }, singleLine = true)
            Text("Visible pages (none selected = all)", Modifier.padding(horizontal = 16.dp), color = Color.Gray, fontSize = 13.sp)
            val sel = e.pageIds.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
            pages.sortedBy { it.position }.forEachIndexed { i, pg ->
                Line(pg.name.ifBlank { "Page ${i + 1}" }, trailing = { Switch(pg.id in sel, { on -> e = e.copy(pageIds = (if (on) sel + pg.id else sel - pg.id).joinToString(",")) }) })
            }
            var openA by remember { mutableStateOf(false) }
            Box {
                Line("Appearance", e.appearance.ifEmpty { "Unchanged" }, onClick = { openA = true })
                DropdownMenu(openA, { openA = false }) {
                    DropdownMenuItem({ Text("Unchanged") }, { e = e.copy(appearance = ""); openA = false })
                    Appearance.entries.forEach { a -> DropdownMenuItem({ Text(a.title) }, { e = e.copy(appearance = a.name); openA = false }) }
                }
            }
            SliderLine("Wallpaper preset (-1 = unchanged)", e.wallpaperPreset.toFloat(), -1f..9f) { e = e.copy(wallpaperPreset = it.toInt()) }
            Line("Turn on Do Not Disturb", trailing = { Switch(e.enableDnd, { e = e.copy(enableDnd = it) }) })
            OutlinedTextField(e.mutedPackages, { e = e.copy(mutedPackages = it) }, Modifier.fillMaxWidth().padding(12.dp), label = { Text("Muted notification packages (comma separated)") })
            OutlinedTextField(e.dockKeys, { e = e.copy(dockKeys = it) }, Modifier.fillMaxWidth().padding(12.dp), label = { Text("Dock app keys (optional, from App manager)") })
            Row {
                Btn("Save") { act.lifecycleScope.launch(Dispatchers.IO) { g.db.profileDao().upsert(e) }; editing = null }
            }
            if (p.id != 0L) Btn("Delete profile", true) { act.lifecycleScope.launch(Dispatchers.IO) { g.db.profileDao().delete(p) }; editing = null }
        }
    }
}

@Composable
fun AutomationScreen(act: SettingsActivity) {
    val g = act.g
    val rules by g.db.automationDao().observe().collectAsStateWithLifecycle(emptyList())
    val profiles by g.db.profileDao().observe().collectAsStateWithLifecycle(emptyList())
    var edit by remember { mutableStateOf<AutomationRuleEntity?>(null) }
    Group {
        if (rules.isEmpty()) Line("No rules yet", "Example: 22:00–07:00 → activate Sleep")
        rules.forEach { r ->
            Line(r.name, "${r.triggerType} ${r.triggerParams} → ${r.actionType} ${r.actionParams}" + if (r.lastFired > 0) " · last ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(r.lastFired))}" else "",
                onClick = { edit = r }, trailing = { Switch(r.enabled, { on -> act.lifecycleScope.launch(Dispatchers.IO) { g.db.automationDao().upsert(r.copy(enabled = on)) } }) })
        }
        Btn("New rule") { edit = AutomationRuleEntity(name = "New rule", triggerType = Triggers.TIME, triggerParams = "22:00-07:00", actionType = RuleActions.ACTIVATE_PROFILE, actionParams = profiles.firstOrNull { it.name == "Sleep" }?.id?.toString() ?: "") }
    }
    edit?.let { r0 ->
        var r by remember(r0.id, r0.name) { mutableStateOf(r0) }
        Group {
            OutlinedTextField(r.name, { r = r.copy(name = it) }, Modifier.fillMaxWidth().padding(12.dp), label = { Text("Name") }, singleLine = true)
            Picker("Trigger", r.triggerType, Triggers.ALL) { r = r.copy(triggerType = it) }
            val hint = when (r.triggerType) { Triggers.TIME -> "HH:MM-HH:MM"; Triggers.CHARGING -> "true / false"; Triggers.BATTERY_BELOW -> "percent, e.g. 20"; Triggers.BLUETOOTH -> "device name contains"; else -> "run from this screen" }
            OutlinedTextField(r.triggerParams, { r = r.copy(triggerParams = it) }, Modifier.fillMaxWidth().padding(12.dp), label = { Text("Trigger value ($hint)") }, singleLine = true)
            Picker("Condition", r.conditionType, listOf("NONE", "DAYS", "CHARGING", "NOT_CHARGING")) { r = r.copy(conditionType = it) }
            if (r.conditionType == "DAYS") OutlinedTextField(r.conditionParams, { r = r.copy(conditionParams = it) }, Modifier.fillMaxWidth().padding(12.dp), label = { Text("Days (1=Sun … 7=Sat), e.g. 2,3,4,5,6") }, singleLine = true)
            Picker("Action", r.actionType, RuleActions.ALL) { r = r.copy(actionType = it) }
            when (r.actionType) {
                RuleActions.ACTIVATE_PROFILE -> Picker("Profile", profiles.firstOrNull { it.id.toString() == r.actionParams }?.name ?: "Off", listOf("Off") + profiles.map { it.name }) { n -> r = r.copy(actionParams = profiles.firstOrNull { it.name == n }?.id?.toString() ?: "0") }
                RuleActions.SET_APPEARANCE -> Picker("Appearance", r.actionParams, Appearance.entries.map { it.name }) { r = r.copy(actionParams = it) }
                RuleActions.SET_DND -> Picker("Do Not Disturb", r.actionParams.ifEmpty { "true" }, listOf("true", "false")) { r = r.copy(actionParams = it) }
            }
            Btn("Save") { act.lifecycleScope.launch(Dispatchers.IO) { g.db.automationDao().upsert(r) }; edit = null }
            Btn("Run now") { act.lifecycleScope.launch { g.automation.run(r) }; act.toast("Done") }
            if (r0.id != 0L) Btn("Delete", true) { act.lifecycleScope.launch(Dispatchers.IO) { g.db.automationDao().delete(r0) }; edit = null }
        }
    }
    Group { Line("How it runs", "Rules are evaluated locally when the launcher is opened and while it is running. Android does not let a launcher wake itself in the background without extra battery cost.") }
}

@Composable
private fun Picker(label: String, value: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Line(label, value, onClick = { open = true })
        DropdownMenu(open, { open = false }) { options.forEach { o -> DropdownMenuItem({ Text(o) }, { open = false; onPick(o) }) } }
    }
}

// ------------------------------------------------------------------------------- privacy / permissions

@Composable
fun PrivacyScreen(act: SettingsActivity, s: LauncherSettings) {
    val g = act.g
    Group {
        Line("Data stays on this device", "No analytics, no accounts, no server. Optional weather is the only network feature and is off by default.")
        Line("Notification history", if (s.ncHistory) "On (30 days)" else "Off")
        Line("Search history", if (s.searchHistory) "On" else "Off")
        Line("Hidden apps", "${g.apps.apps.value.count { it.hidden }} hidden. Hiding only affects this launcher; apps remain visible in Android Settings and other launchers.")
        Line("Launcher PIN", if (s.hasPin) "Set (stored as a salted PBKDF2 hash)" else "Not set")
        Btn("Export my launcher data…") { act.exportBackup(false) }
        Btn("Delete all launcher data", true) { act.factoryReset() }
    }
}

@Composable
fun PermissionsScreen(act: SettingsActivity) {
    val g = act.g
    fun has(p: String) = DeviceInfo.has(act, p)
    Group {
        PermLine("Default Home app", g.apps.hasShortcutPermission(), "Needed for app shortcuts in long-press menus") { act.startIntent(Intent(Settings.ACTION_HOME_SETTINGS)) }
        PermLine("Notification access", g.notifications.isAccessGranted(), "Badges, Notification Center, media controls, Dynamic Island") { act.startIntent(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        PermLine("Display over other apps", Settings.canDrawOverlays(act), "Dynamic Island") { act.startIntent(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + act.packageName))) }
        PermLine("Modify system settings", g.controls.canWriteSettings(), "Brightness and rotation in Control Center") { act.startIntent(g.controls.writeSettingsIntent()) }
        PermLine("Do Not Disturb access", g.controls.hasDndAccess(), "DND tile and Focus profiles") { act.startIntent(g.controls.dndAccessIntent()) }
        PermLine("Usage access", DeviceInfo.hasUsageAccess(act), "Screen Time widget, usage sorting") { act.startIntent(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        PermLine("Contacts", has(Manifest.permission.READ_CONTACTS), "Spotlight contacts, Contacts widget") { act.requestPerms(arrayOf(Manifest.permission.READ_CONTACTS)) }
        PermLine("Calendar", has(Manifest.permission.READ_CALENDAR), "Spotlight events, calendar widgets") { act.requestPerms(arrayOf(Manifest.permission.READ_CALENDAR)) }
        PermLine("Photos & media", if (Build.VERSION.SDK_INT >= 33) has(Manifest.permission.READ_MEDIA_IMAGES) else has(Manifest.permission.READ_EXTERNAL_STORAGE), "Spotlight file results") {
            act.requestPerms(if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
        }
        PermLine("Approximate location", has(Manifest.permission.ACCESS_COARSE_LOCATION), "Optional weather only") { act.requestPerms(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)) }
        if (Build.VERSION.SDK_INT >= 33) PermLine("Notifications", has(Manifest.permission.POST_NOTIFICATIONS), "Reminders and the Dynamic Island service notice") { act.requestPerms(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) }
        PermLine("Screen lock (device admin)", g.controls.isLockAdmin(), "Only for the optional lock gesture") { if (g.controls.isLockAdmin()) g.controls.removeLockAdmin() else act.startIntent(g.controls.lockAdminIntent()) }
        Line("Not used", "Root, accessibility services and any other privileged access are never required.")
    }
}

@Composable
private fun PermLine(name: String, granted: Boolean, why: String, onClick: () -> Unit) =
    Line(name, why, onClick = onClick, trailing = { Text(if (granted) "Allowed" else "Off", color = if (granted) Color(0xFF34C759) else Color.Gray, fontWeight = FontWeight.Medium) })

@Composable
fun BlacklistScreen(act: SettingsActivity, s: LauncherSettings) {
    val apps by act.g.apps.apps.collectAsStateWithLifecycle()
    Group {
        apps.distinctBy { it.packageName }.forEach { a ->
            Line(a.label, trailing = { Switch(a.packageName in s.ncBlacklist, { on -> act.update { it.copy(ncBlacklist = if (on) it.ncBlacklist + a.packageName else it.ncBlacklist - a.packageName) } }) })
        }
    }
}

@Composable
fun HiddenScreen(act: SettingsActivity, s: LauncherSettings) {
    val g = act.g
    var unlocked by remember { mutableStateOf(!s.protectHiddenApps) }
    if (!unlocked) { Group { Btn("Unlock to view hidden apps") { act.authThen { unlocked = true } } }; return }
    val apps by g.apps.apps.collectAsStateWithLifecycle()
    val items by g.layout.items.collectAsStateWithLifecycle(emptyList())
    Group {
        Line("Note", "Hidden apps are only hidden in this launcher. They stay installed and visible in Android Settings.")
        apps.filter { it.hidden }.forEach { a -> Line(a.label, trailing = { Text("Unhide", color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { act.lifecycleScope.launch { g.apps.setHidden(listOf(a.key), false) } }.padding(8.dp)) }) }
        items.filter { it.id in s.hiddenFolders }.forEach { f -> Line("Folder: " + (f.title ?: "Folder"), trailing = { Text("Unhide", color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { act.update { it.copy(hiddenFolders = it.hiddenFolders - f.id) } }.padding(8.dp)) }) }
    }
}

@Composable
fun AppManagerScreen(act: SettingsActivity) {
    val g = act.g
    val apps by g.apps.apps.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf("") }
    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), placeholder = { Text("Search apps") }, singleLine = true)
    Group {
        apps.filter { q.isBlank() || it.label.contains(q, true) }.forEach { a ->
            var open by remember { mutableStateOf(false) }
            Box {
                Line(a.label, "${a.category.title} · opened ${a.launchCount}× · ${a.key}", onClick = { open = true })
                DropdownMenu(open, { open = false }) {
                    DropdownMenuItem({ Text("App info") }, { open = false; g.apps.openAppInfo(a) })
                    DropdownMenuItem({ Text(if (a.hidden) "Unhide" else "Hide") }, { open = false; act.lifecycleScope.launch { g.apps.setHidden(listOf(a.key), !a.hidden) } })
                    com.ultimate.launcher.data.apps.AppCategory.entries.forEach { c -> DropdownMenuItem({ Text("Category: ${c.title}") }, { open = false; act.lifecycleScope.launch { g.apps.updateMeta(a.key) { it.copy(category = c.name) } } }) }
                    DropdownMenuItem({ Text("Uninstall") }, { open = false; act.startIntent(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.packageName))) })
                }
            }
        }
    }
}

@Composable
fun BackupScreen(act: SettingsActivity) {
    val g = act.g
    var tick by remember { mutableStateOf(0) }
    val files = remember(tick) { g.backup.history() }
    Group {
        Btn("Back up now (on device)") { act.lifecycleScope.launch { g.backup.saveLocal("manual"); tick++; act.toast("Backup saved") } }
        Btn("Export to file…") { act.exportBackup(false) }
        Btn("Export encrypted file…") { act.exportBackup(true) }
        Btn("Import / restore from file…") { act.importBackup() }
    }
    Group {
        Line("History", "${files.size} local backups (newest 10 kept)")
        files.forEach { f ->
            Line(f.name, DateFormat.getDateTimeInstance().format(Date(f.lastModified())) + " · ${f.length() / 1024} KB", onClick = { act.restoreData(f.readText()) },
                trailing = { Text("Delete", color = Color(0xFFFF3B30), modifier = Modifier.clickable { f.delete(); tick++ }.padding(8.dp)) })
        }
    }
}

@Composable
fun IconPackScreen(act: SettingsActivity, s: LauncherSettings) {
    val packs = remember { act.g.iconPacks.installedPacks() }
    Group {
        Line("System icons", if (s.iconPack.isEmpty()) "Selected" else null, onClick = { act.update { it.copy(iconPack = "") } })
        packs.forEach { p -> Line(p.label, if (s.iconPack == p.packageName) "Selected" else null, onClick = { act.update { it.copy(iconPack = p.packageName) } }) }
        if (packs.isEmpty()) Line("No icon packs installed", "Install any pack that supports Nova / ADW launchers.")
    }
}

@Composable
fun ColorsScreen(act: SettingsActivity, s: LauncherSettings) {
    Group {
        Line("Accent colour"); ColorPick(s.accentColor) { c -> act.update { it.copy(accentColor = c) } }
        Line("Custom theme · surface"); ColorPick(s.customSurface) { c -> act.update { it.copy(customSurface = c, appearance = Appearance.CUSTOM) } }
        Line("Custom theme · text"); ColorPick(s.customText) { c -> act.update { it.copy(customText = c, appearance = Appearance.CUSTOM) } }
        Line("Control Center tiles"); ColorPick(s.ccTileColor) { c -> act.update { it.copy(ccTileColor = c) } }
        Line("Folder colour"); ColorPick(s.folderColor) { c -> act.update { it.copy(folderColor = c) } }
    }
}

// ------------------------------------------------------------------------------- widget designer

@Composable
fun DesignerScreen(act: SettingsActivity) {
    val g = act.g
    var elements by remember { mutableStateOf(listOf(DesignElement("CLOCK", 0.08f, 0.1f, 0.8f, 0.4f, size = 40f, bold = true), DesignElement("TEXT", 0.08f, 0.6f, 0.8f, 0.3f, text = "{date} · {battery}", size = 14f))) }
    var selected by remember { mutableStateOf(0) }
    var bg by remember { mutableStateOf(0xFF1C1C1EL) }
    Group {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp).aspectRatio(2f).clip(RoundedCornerShape(24.dp)).background(Color(bg))) {
            val w = maxWidth; val h = maxHeight
            elements.forEachIndexed { i, e ->
                Box(Modifier.fillMaxSize().pointerInput(i, elements.size) {
                    detectDragGestures { ch, d ->
                        if (i != selected) return@detectDragGestures
                        ch.consume()
                        elements = elements.toMutableList().also { l -> val el = l[i]; l[i] = el.copy(x = (el.x + d.x / size.width).coerceIn(0f, 0.95f), y = (el.y + d.y / size.height).coerceIn(0f, 0.95f)) }
                    }
                }) { DesignElementView(null, e, w, h, System.currentTimeMillis(), g.controls.batteryLevel()) }
            }
        }
        Text("Drag the selected element on the canvas. Text tokens: {time} {date} {battery}", Modifier.padding(horizontal = 16.dp), fontSize = 12.sp, color = Color.Gray)
        LazyRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("TEXT", "CLOCK", "DATE", "BATTERY", "RECT", "CIRCLE", "IMAGE")) { t ->
                Text("+ $t", color = MaterialTheme.colorScheme.primary, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Gray.copy(alpha = 0.15f)).clickable {
                    if (t == "IMAGE") act.pickImage { u -> act.lifecycleScope.launch { g.wallpaper.importImage(u, "design-${System.currentTimeMillis()}.jpg")?.let { p -> elements = elements + DesignElement("IMAGE", 0.6f, 0.1f, 0.3f, 0.8f, image = p); selected = elements.lastIndex } } }
                    else { elements = elements + DesignElement(t, 0.1f, 0.1f, if (t == "RECT" || t == "CIRCLE") 0.3f else 0.6f, 0.3f, text = if (t == "TEXT") "Text" else "", color = if (t == "RECT" || t == "CIRCLE") 0x66FFFFFF else 0xFFFFFFFF); selected = elements.lastIndex }
                }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        if (elements.isNotEmpty()) {
            LazyRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(elements.indices.toList()) { i -> Text("${i + 1}. ${elements[i].type}", color = if (i == selected) Color.White else MaterialTheme.colorScheme.onSurface, modifier = Modifier.clip(RoundedCornerShape(50)).background(if (i == selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.15f)).clickable { selected = i }.padding(horizontal = 10.dp, vertical = 6.dp)) }
            }
            val e = elements.getOrNull(selected)
            if (e != null) {
                fun set(n: DesignElement) { elements = elements.toMutableList().also { it[selected] = n } }
                if (e.type == "TEXT") OutlinedTextField(e.text, { set(e.copy(text = it)) }, Modifier.fillMaxWidth().padding(12.dp), label = { Text("Text") })
                SliderLine("Width", e.w, 0.05f..1f) { set(e.copy(w = it)) }
                SliderLine("Height", e.h, 0.05f..1f) { set(e.copy(h = it)) }
                SliderLine("Text size", e.size, 8f..72f) { set(e.copy(size = it)) }
                Line("Bold", trailing = { Switch(e.bold, { set(e.copy(bold = it)) }) })
                Line("Colour"); ColorPick(e.color) { set(e.copy(color = it)) }
                Btn("Remove element", true) { elements = elements.filterIndexed { j, _ -> j != selected }; selected = 0 }
            }
        }
        Line("Background"); ColorPick(bg) { bg = it }
        Btn("Add to Home Screen (4×2)") {
            act.lifecycleScope.launch {
                g.layout.addWidget(ItemEntity(type = ItemType.CUSTOM_WIDGET, container = Containers.DESKTOP, spanX = 4, spanY = 2, widgetKind = "DESIGNED", config = encodeConfig(WidgetConfig(design = elements, background = bg))), null)
                act.toast("Added to your Home Screen")
            }
        }
    }
}
