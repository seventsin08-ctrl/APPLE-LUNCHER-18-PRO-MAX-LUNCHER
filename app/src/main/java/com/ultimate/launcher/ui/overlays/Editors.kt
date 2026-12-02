package com.ultimate.launcher.ui.overlays

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.data.db.Containers
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.data.settings.Appearance
import com.ultimate.launcher.data.settings.IconShape
import com.ultimate.launcher.ui.common.GlassButton
import com.ultimate.launcher.ui.common.Pill
import com.ultimate.launcher.ui.common.SectionTitle
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.home.Overlay
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalSettings
import com.ultimate.launcher.ui.widgets.WidgetCatalog
import com.ultimate.launcher.ui.widgets.encodeConfig
import com.ultimate.launcher.ui.widgets.parseConfig
import com.ultimate.launcher.ui.widgets.pickInto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun textFieldColors() = LocalLauncherTheme.current.let { t ->
    OutlinedTextFieldDefaults.colors(focusedTextColor = t.text, unfocusedTextColor = t.text, focusedBorderColor = t.accent, unfocusedBorderColor = t.text.copy(alpha = 0.3f), cursorColor = t.accent, focusedLabelColor = t.accent, unfocusedLabelColor = t.secondaryText)
}

@Composable
fun RenameDialog(vm: LauncherViewModel, ov: Overlay.Rename) {
    val item = ov.itemId?.let { id -> vm.items.value.firstOrNull { it.id == id } }
    val app = ov.appKey?.let { vm.appMap.value[it] }
    val initial = when { item != null -> vm.labelFor(item); app != null -> app.label; else -> "" }
    var text by remember { mutableStateOf(initial) }
    Sheet("Rename", { vm.closeOverlay() }) {
        OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = textFieldColors())
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton("Save") { vm.renameItem(ov.itemId, ov.appKey, text.trim()); vm.closeOverlay() }
            if (app != null) GlassButton("Reset") { vm.renameItem(null, app.key, ""); vm.closeOverlay() }
        }
    }
}

/** Per-app icon: icon pack icons, an image file, or reset. */
@Composable
fun IconPickerOverlay(vm: LauncherViewModel, appKey: String) {
    val t = LocalLauncherTheme.current
    val packs = remember { vm.g.iconPacks.installedPacks() }
    var pack by remember { mutableStateOf(packs.firstOrNull()?.packageName) }
    val icons by produceState(emptyList<String>(), pack) { value = pack?.let { p -> withContext(Dispatchers.IO) { vm.g.iconPacks.allIcons(p) } } ?: emptyList() }
    Sheet("Change Icon", { vm.closeOverlay() }) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton("Choose image") {
                vm.host?.pickImage { uri ->
                    vm.viewModelScopeLaunch {
                        val path = vm.g.wallpaper.importImage(uri, "icon-${appKey.hashCode()}-${System.currentTimeMillis()}.png")
                        if (path != null) vm.setCustomIcon(appKey, path)
                        vm.closeOverlay()
                    }
                }
            }
            GlassButton("Reset") { vm.setCustomIcon(appKey, null); vm.closeOverlay() }
        }
        Spacer(Modifier.height(10.dp))
        if (packs.isEmpty()) Text("Install an icon pack (ADW / Nova format) to pick icons from it.", color = t.secondaryText, fontSize = 13.sp)
        else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(packs) { p -> Pill(p.label, p.packageName == pack) { pack = p.packageName } } }
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(GridCells.Adaptive(56.dp), Modifier.heightIn(max = 380.dp)) {
                items(icons) { name ->
                    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, name) {
                        value = withContext(Dispatchers.IO) { pack?.let { vm.g.iconPacks.drawable(it, name) }?.let { d -> runCatching { androidx.core.graphics.drawable.DrawableCompat.wrap(d); val b = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888); d.setBounds(0, 0, 96, 96); d.draw(android.graphics.Canvas(b)); b.asImageBitmap() }.getOrNull() } }
                    }
                    Box(Modifier.padding(4.dp).size(48.dp).clickable { vm.setCustomIcon(appKey, "pack:$pack|$name"); vm.closeOverlay() }) { bmp?.let { Image(it, name, Modifier.size(48.dp)) } }
                }
            }
        }
    }
}

@Composable
fun PageManagerOverlay(vm: LauncherViewModel) {
    val t = LocalLauncherTheme.current
    val pages by vm.pages.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Long?>(null) }
    var name by remember { mutableStateOf("") }
    Sheet("Pages", { vm.closeOverlay() }, actions = { Text("+ Add", color = t.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.addPage() }.padding(6.dp)) }) {
        LazyColumn(Modifier.heightIn(max = 520.dp)) {
            itemsIndexed(pages.sortedBy { it.position }, key = { _, p -> p.id }) { i, p ->
                val pageItems = items.filter { it.container == Containers.DESKTOP && it.pageId == p.id }
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Mini map of occupied cells
                        Column(Modifier.size(44.dp, 60.dp).clip(RoundedCornerShape(8.dp)).background(t.text.copy(alpha = 0.08f)).padding(4.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                            for (y in 0 until vm.g.layout.rows) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                for (x in 0 until vm.g.layout.cols) {
                                    val occ = pageItems.any { x in it.cellX until it.cellX + it.spanX && y in it.cellY until it.cellY + it.spanY }
                                    Box(Modifier.size(4.dp).clip(CircleShape).background(if (occ) t.text else t.text.copy(alpha = 0.15f)))
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            if (renaming == p.id) OutlinedTextField(name, { name = it }, singleLine = true, colors = textFieldColors(), modifier = Modifier.fillMaxWidth())
                            else Text(p.name.ifBlank { "Page ${i + 1}" } + if (p.isDefault) "  ★" else "", color = t.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text("${pageItems.size} items" + if (p.hidden) " · hidden" else "", color = t.secondaryText, fontSize = 12.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconAction(if (renaming == p.id) Icons.Rounded.Star else Icons.Rounded.Edit, "Rename") {
                            if (renaming == p.id) { vm.renamePage(p.id, name); renaming = null } else { renaming = p.id; name = p.name }
                        }
                        IconAction(if (p.isDefault) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Set as default") { vm.setDefaultPage(p.id) }
                        IconAction(if (p.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (p.hidden) "Show page" else "Hide page") { vm.setPageHidden(p.id, !p.hidden) }
                        IconAction(Icons.Rounded.KeyboardArrowUp, "Move up") { vm.movePage(p.id, i - 1) }
                        IconAction(Icons.Rounded.KeyboardArrowDown, "Move down") { vm.movePage(p.id, i + 1) }
                        IconAction(Icons.Rounded.ContentCopy, "Duplicate") { vm.duplicatePage(p.id) }
                        if (pages.size > 1) IconAction(Icons.Rounded.Delete, "Delete page", Color(0xFFFF453A)) { vm.removePage(p.id) }
                    }
                }
            }
        }
    }
}

@Composable
fun IconAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color? = null, onClick: () -> Unit) {
    Icon(icon, label, tint = tint ?: LocalLauncherTheme.current.text, modifier = Modifier.clip(CircleShape).clickable(onClickLabel = label, onClick = onClick).padding(8.dp).size(20.dp))
}

/** Edits a launcher widget's data and appearance (opacity, corners, colours, text, photos…). */
@Composable
fun WidgetEditorOverlay(vm: LauncherViewModel, itemId: Long) {
    val t = LocalLauncherTheme.current
    val items by vm.items.collectAsStateWithLifecycle()
    val item = items.firstOrNull { it.id == itemId } ?: run { vm.closeOverlay(); return }
    var cfg by remember(itemId) { mutableStateOf(parseConfig(item.config)) }
    val kind = WidgetCatalog.find(item.widgetKind)
    val save = { vm.updateItem(item.copy(config = encodeConfig(cfg))) }
    Sheet(kind?.title ?: "Widget", { save(); vm.closeOverlay() }) {
        Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            when (item.widgetKind) {
                "STICKY", "TEXT" -> OutlinedTextField(cfg.text, { cfg = cfg.copy(text = it) }, label = { Text("Text") }, modifier = Modifier.fillMaxWidth(), colors = textFieldColors(), minLines = 3)
                "COUNTDOWN" -> {
                    OutlinedTextField(cfg.text, { cfg = cfg.copy(text = it) }, label = { Text("Event name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = textFieldColors())
                    var days by remember { mutableStateOf(if (cfg.targetDate > 0) ((cfg.targetDate - System.currentTimeMillis()) / 86_400_000L).toString() else "30") }
                    OutlinedTextField(days, { days = it.filter { c -> c.isDigit() }; days.toLongOrNull()?.let { d -> cfg = cfg.copy(targetDate = System.currentTimeMillis() + d * 86_400_000L) } }, label = { Text("Days from today") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = textFieldColors())
                }
                "PHOTO", "IMAGE" -> GlassButton("Choose photo") { pickInto(vm, item, cfg, multiple = false); vm.closeOverlay() }
                "SLIDESHOW" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton("Add photos") { pickInto(vm, item, cfg, multiple = true); vm.closeOverlay() }
                    GlassButton("Clear (${cfg.images.size})") { cfg = cfg.copy(images = emptyList()) }
                }
                "SHORTCUTS" -> {
                    Text("Apps (${cfg.apps.size})", color = t.text)
                    val apps by vm.apps.collectAsStateWithLifecycle()
                    LazyColumn(Modifier.heightIn(max = 260.dp)) { items(apps.filter { !it.hidden }, key = { it.key }) { a -> PickRow(a, a.key in cfg.apps) { cfg = cfg.copy(apps = if (a.key in cfg.apps) cfg.apps - a.key else cfg.apps + a.key) } } }
                }
                "CLOCK_ANALOG", "CLOCK_DIGITAL" -> SwitchRow("Show seconds", cfg.showSeconds) { cfg = cfg.copy(showSeconds = it) }
                "WORLD_CLOCK" -> OutlinedTextField(cfg.zones.joinToString(", "), { cfg = cfg.copy(zones = it.split(',').map { z -> z.trim() }.filter { z -> z.isNotEmpty() }) }, label = { Text("Time zones (e.g. Europe/Paris)") }, modifier = Modifier.fillMaxWidth(), colors = textFieldColors())
            }
            SectionTitle("Appearance")
            SliderRow("Opacity", cfg.opacity, 0f..1f) { cfg = cfg.copy(opacity = it) }
            SliderRow("Corner radius", cfg.corner.toFloat(), 0f..48f) { cfg = cfg.copy(corner = it.toInt()) }
            Text("Background", color = t.text, fontSize = 14.sp)
            ColorRow(cfg.background) { cfg = cfg.copy(background = it) }
            Text("Text colour", color = t.text, fontSize = 14.sp)
            ColorRow(cfg.textColor) { cfg = cfg.copy(textColor = it) }
            Spacer(Modifier.height(10.dp))
            GlassButton("Save") { save(); vm.closeOverlay() }
        }
    }
}

val swatches = listOf(0L, 0xFFFFFFFF, 0xFF000000, 0xFF1C1C1E, 0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF30D158, 0xFF0A84FF, 0xFF5E5CE6, 0xFFBF5AF2, 0xFFFF375F, 0x00000000)

@Composable
fun ColorRow(selected: Long, onPick: (Long) -> Unit) {
    val t = LocalLauncherTheme.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        items(swatches.distinct()) { c ->
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(if (c == 0L) t.glassTint else Color(c))
                    .then(if (c == selected) Modifier.background(Color.Transparent) else Modifier).clickable { onPick(c) },
                contentAlignment = Alignment.Center,
            ) { if (c == selected) Box(Modifier.size(10.dp).clip(CircleShape).background(t.accent)) else if (c == 0L) Text("A", color = t.text, fontSize = 11.sp) }
        }
    }
}

@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val t = LocalLauncherTheme.current
    Column {
        Text("$label: ${if (range.endInclusive <= 2f) String.format("%.2f", value) else value.toInt().toString()}", color = t.text, fontSize = 14.sp)
        Slider(value, onChange, valueRange = range)
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val t = LocalLauncherTheme.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = t.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

/** Fast customisation from edit mode: theme, icon shape, label/blur/dock toggles. */
@Composable
fun QuickCustomizeOverlay(vm: LauncherViewModel) {
    val s = LocalSettings.current
    Sheet("Customize", { vm.closeOverlay() }) {
        Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            SectionTitle("Appearance")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(Appearance.entries) { a -> Pill(a.title, s.appearance == a) { vm.updateSettings { it.copy(appearance = a) } } } }
            SectionTitle("Icon shape")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(IconShape.entries) { a -> Pill(a.title, s.iconShape == a) { vm.updateSettings { it.copy(iconShape = a) } } } }
            SliderRow("Icon size", s.iconScale, 0.6f..1.4f) { v -> vm.updateSettings { it.copy(iconScale = v) } }
            SliderRow("Glass transparency", s.glassTransparency, 0.02f..0.9f) { v -> vm.updateSettings { it.copy(glassTransparency = v) } }
            SwitchRow("Show app labels", s.showLabels) { v -> vm.updateSettings { it.copy(showLabels = v) } }
            SwitchRow("Monochrome icons", s.monochromeIcons) { v -> vm.updateSettings { it.copy(monochromeIcons = v) } }
            SwitchRow("Dark mode", s.darkMode == com.ultimate.launcher.data.settings.DarkMode.DARK) { v -> vm.updateSettings { it.copy(darkMode = if (v) com.ultimate.launcher.data.settings.DarkMode.DARK else com.ultimate.launcher.data.settings.DarkMode.SYSTEM) } }
            SwitchRow("Show dock", s.dockEnabled) { v -> vm.updateSettings { it.copy(dockEnabled = v) } }
            GlassButton("All settings") { vm.closeOverlay(); vm.host?.openSettings() }
        }
    }
}

@Composable
fun ProfilesOverlay(vm: LauncherViewModel) {
    val t = LocalLauncherTheme.current
    val s = LocalSettings.current
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    Sheet("Focus", { vm.closeOverlay() }) {
        Text("Off", color = if (s.activeProfileId == 0L) t.accent else t.text, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable { vm.activateProfile(0); vm.closeOverlay() }.padding(vertical = 10.dp))
        profiles.forEach { p ->
            Text(p.name, color = if (s.activeProfileId == p.id) t.accent else t.text, fontSize = 17.sp, fontWeight = if (s.activeProfileId == p.id) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth().clickable { vm.activateProfile(p.id); vm.closeOverlay() }.padding(vertical = 10.dp))
        }
    }
    @Suppress("UNUSED_EXPRESSION") ItemType.APP
}
