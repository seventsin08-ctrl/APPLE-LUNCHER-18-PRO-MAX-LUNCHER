package com.ultimate.launcher.ui.overlays

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.data.settings.CcTile
import com.ultimate.launcher.data.settings.CcTiles
import com.ultimate.launcher.system.SystemControls
import com.ultimate.launcher.ui.common.GlassButton
import com.ultimate.launcher.ui.common.rememberNow
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.home.Overlay
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalSettings

/**
 * Control Center. Tiles that public APIs allow are operated directly (flashlight, volume, media,
 * and — once the user grants the permission — brightness, rotation lock and Do Not Disturb).
 * Everything else shows the real current state where readable and opens the Android panel.
 */
@Composable
fun ControlCenterOverlay(vm: LauncherViewModel) {
    val s = LocalSettings.current
    var editing by remember { mutableStateOf(false) }
    val tick by rememberNow(2000)
    Scrim({ vm.closeOverlay() }) {
        Column(Modifier.fillMaxSize().padding(16.dp).pointerInput(Unit) { detectVerticalDragGestures { _, d -> if (d < -30) vm.closeOverlay() } }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Control Center", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(if (editing) Icons.Rounded.Lock else Icons.Rounded.Edit, if (editing) "Done editing" else "Edit controls", tint = Color.White, modifier = Modifier.size(36.dp).clip(CircleShape).clickable { editing = !editing }.padding(8.dp))
            }
            Spacer(Modifier.height(10.dp))
            if (editing) CcEditor(vm, s.ccTiles) else {
                // Pages of tiles: 8 "units" (1 unit = small tile) per row-pair; large tiles take 4.
                val pages = remember(s.ccTiles) { paginate(s.ccTiles, 24) }
                val pager = rememberPagerState { pages.size }
                HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f)) { p ->
                    CcGrid(vm, pages[p], tick)
                }
                if (pages.size > 1) Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(pages.size) { i -> Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.35f))) }
                }
            }
        }
    }
}

private fun weight(t: CcTile) = if (t.size >= 2) 4 else 1
private fun paginate(tiles: List<CcTile>, perPage: Int): List<List<CcTile>> {
    val out = ArrayList<List<CcTile>>(); var cur = ArrayList<CcTile>(); var used = 0
    for (t in tiles) { val w = weight(t); if (used + w > perPage && cur.isNotEmpty()) { out += cur; cur = ArrayList(); used = 0 }; cur += t; used += w }
    if (cur.isNotEmpty()) out += cur
    return out.ifEmpty { listOf(emptyList()) }
}

/** Lays out large (2×2) and small (1×1) tiles in a 4-column flow. */
@Composable
private fun CcGrid(vm: LauncherViewModel, tiles: List<CcTile>, tick: Long) {
    // Group into rows of 4 units, where a large tile spans 2 columns and 2 rows (pairs of smalls fill its side).
    val rows = ArrayList<List<CcTile>>()
    val queue = ArrayDeque(tiles)
    while (queue.isNotEmpty()) {
        val first = queue.removeFirst()
        if (first.size >= 2) {
            val next = queue.firstOrNull()
            if (next != null && next.size >= 2) { queue.removeFirst(); rows += listOf(first, next) }
            else { val smalls = ArrayList<CcTile>(); while (smalls.size < 4 && queue.firstOrNull()?.size == 1) smalls += queue.removeFirst(); rows += listOf(first) + smalls }
        } else {
            val smalls = arrayListOf(first); while (smalls.size < 4 && queue.firstOrNull()?.size == 1) smalls += queue.removeFirst(); rows += smalls
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(rows) { _, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val large = row.filter { it.size >= 2 }
                val small = row.filter { it.size < 2 }
                large.forEach { Box(Modifier.weight(1f).aspectRatio(1f)) { CcTileView(vm, it, tick, large = true) } }
                if (small.isNotEmpty()) {
                    if (large.isNotEmpty()) {
                        Column(Modifier.weight(1f).aspectRatio(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            small.chunked(2).forEach { pair -> Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) { pair.forEach { Box(Modifier.weight(1f).fillMaxHeight()) { CcTileView(vm, it, tick, false) } }; if (pair.size == 1) Spacer(Modifier.weight(1f)) } }
                        }
                    } else {
                        small.forEach { Box(Modifier.weight(1f).aspectRatio(1f)) { CcTileView(vm, it, tick, false) } }
                        repeat(4 - small.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

private data class TileSpec(val label: String, val icon: ImageVector, val on: Boolean?, val action: () -> Unit, val longAction: (() -> Unit)? = null)

@Composable
private fun CcTileView(vm: LauncherViewModel, tile: CcTile, tick: Long, large: Boolean) {
    val c = vm.g.controls
    val t = LocalLauncherTheme.current
    val s = LocalSettings.current
    val torch by c.torch.collectAsStateWithLifecycle()
    @Suppress("UNUSED_EXPRESSION") tick
    val tileColor = if (s.ccTileColor != 0L) Color(s.ccTileColor) else null
    when (tile.id) {
        CcTiles.CONNECTIVITY -> GlassSurface(Modifier.fillMaxSize(), tint = tileColor ?: Color.Black.copy(alpha = 0.35f)) {
            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Round(Icons.Rounded.AirplanemodeActive, "Airplane mode", c.isAirplane(), Color(0xFFFF9F0A)) { c.openPanel("airplane") }
                    Round(Icons.Rounded.SignalCellularAlt, "Mobile data", c.isMobileData(), Color(0xFF30D158)) { c.openPanel("internet") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Round(Icons.Rounded.Wifi, "Wi-Fi", c.isWifiOn(), Color(0xFF0A84FF)) { c.openPanel("wifi") }
                    Round(Icons.Rounded.Bluetooth, "Bluetooth", c.isBluetoothOn(), Color(0xFF0A84FF)) { c.openPanel("bluetooth") }
                }
            }
        }
        CcTiles.MEDIA -> MediaTile(vm, tileColor)
        CcTiles.BRIGHTNESS -> VerticalSliderTile(Icons.Rounded.Brightness6, "Brightness", c.brightness(), enabled = c.canWriteSettings(), onEnable = { vm.host?.startIntent(c.writeSettingsIntent()) }) { c.setBrightness(it) }
        CcTiles.VOLUME -> VerticalSliderTile(Icons.AutoMirrored.Rounded.VolumeUp, "Volume", c.volume(), enabled = true, onEnable = {}) { c.setVolume(it) }
        else -> {
            val spec = specFor(vm, tile.id, torch, c)
            val on = spec.on == true
            GlassSurface(
                Modifier.fillMaxSize().clickable(onClickLabel = spec.label) { spec.action(); vm.haptic() },
                shape = if (large) RoundedCornerShape(t.corner) else CircleShape,
                tint = if (on) Color.White.copy(alpha = 0.92f) else tileColor ?: Color.Black.copy(alpha = 0.35f),
            ) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(spec.icon, spec.label, tint = if (on) t.accent else Color.White, modifier = Modifier.size(if (large) 34.dp else 24.dp))
                    if (large) Text(spec.label, color = if (on) Color.Black else Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun specFor(vm: LauncherViewModel, id: String, torch: Boolean, c: SystemControls): TileSpec {
    val host = vm.host
    fun open(i: Intent) { host?.startIntent(i) }
    return when (id) {
        CcTiles.FLASHLIGHT -> TileSpec("Flashlight", Icons.Rounded.FlashlightOn, torch, { c.toggleTorch() })
        CcTiles.ROTATION -> TileSpec("Rotation lock", Icons.Rounded.ScreenRotation, !c.autoRotate(), { if (!c.setAutoRotate(!c.autoRotate())) open(c.writeSettingsIntent()) })
        CcTiles.DND -> TileSpec("Do Not Disturb", Icons.Rounded.DoNotDisturbOn, c.isDnd(), { if (!c.setDnd(!c.isDnd())) open(c.dndAccessIntent()) })
        CcTiles.FOCUS -> TileSpec("Focus", Icons.Rounded.Bedtime, vm.settings.value.activeProfileId != 0L, { vm.overlay = Overlay.Profiles })
        CcTiles.WIFI -> TileSpec("Wi-Fi", Icons.Rounded.Wifi, c.isWifiOn(), { c.openPanel("wifi") })
        CcTiles.BLUETOOTH -> TileSpec("Bluetooth", Icons.Rounded.Bluetooth, c.isBluetoothOn(), { c.openPanel("bluetooth") })
        CcTiles.DATA -> TileSpec("Mobile data", Icons.Rounded.SignalCellularAlt, c.isMobileData(), { c.openPanel("internet") })
        CcTiles.AIRPLANE -> TileSpec("Airplane", Icons.Rounded.AirplanemodeActive, c.isAirplane(), { c.openPanel("airplane") })
        CcTiles.BATTERY_SAVER -> TileSpec("Battery saver", Icons.Rounded.BatterySaver, c.isPowerSave(), { c.openPanel("battery_saver") })
        CcTiles.HOTSPOT -> TileSpec("Hotspot", Icons.Rounded.WifiTethering, null, { c.openPanel("hotspot") })
        CcTiles.LOCATION -> TileSpec("Location", Icons.Rounded.LocationOn, c.isLocationOn(), { c.openPanel("location") })
        CcTiles.NFC -> TileSpec("NFC", Icons.Rounded.Nfc, c.isNfcOn(), { c.openPanel("nfc") })
        CcTiles.VPN -> TileSpec("VPN", Icons.Rounded.VpnKey, null, { c.openPanel("vpn") })
        CcTiles.CAST -> TileSpec("Screen cast", Icons.Rounded.Cast, null, { c.openPanel("cast") })
        CcTiles.DARK_MODE -> TileSpec("Dark mode", Icons.Rounded.DarkMode, c.isDarkUi(), { c.openPanel("display") })
        CcTiles.EYE_COMFORT -> TileSpec("Night Light", Icons.Rounded.Nightlight, null, { c.openPanel("night") })
        CcTiles.CALCULATOR -> TileSpec("Calculator", Icons.Rounded.Calculate, null, { if (c.canResolve(c.calculatorIntent())) open(c.calculatorIntent()) else host?.openTools("calculator") })
        CcTiles.CAMERA -> TileSpec("Camera", Icons.Rounded.CameraAlt, null, { open(c.cameraIntent()) })
        CcTiles.TIMER -> TileSpec("Timer", Icons.Rounded.Timer, vm.g.timers.timer.value.running, { if (c.canResolve(c.timerIntent())) open(c.timerIntent()) else host?.openTools("timer") })
        CcTiles.ALARM -> TileSpec("Alarm", Icons.Rounded.Alarm, null, { open(c.alarmsIntent()) })
        CcTiles.QR -> TileSpec("Scan (camera)", Icons.Rounded.QrCodeScanner, null, { open(c.cameraIntent()) })
        CcTiles.ACCESSIBILITY -> TileSpec("Accessibility", Icons.Rounded.Accessibility, null, { c.openPanel("accessibility") })
        CcTiles.STANDBY -> TileSpec("StandBy", Icons.Rounded.Visibility, null, { vm.closeOverlay(); host?.openStandBy() })
        CcTiles.NOTES -> TileSpec("Quick note", Icons.Rounded.StickyNote2, null, { vm.closeOverlay(); host?.openTools("notes") })
        CcTiles.SCREEN_LOCK -> TileSpec("Lock screen", Icons.Rounded.Lock, null, { if (!c.lockNow()) open(c.lockAdminIntent()) })
        else -> TileSpec(id, Icons.Rounded.Add, null, {})
    }
}

@Composable
private fun Round(icon: ImageVector, label: String, on: Boolean, color: Color, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(if (on) color else Color.White.copy(alpha = 0.2f)).clickable(onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun VerticalSliderTile(icon: ImageVector, label: String, initial: Float, enabled: Boolean, onEnable: () -> Unit, onChange: (Float) -> Unit) {
    var value by remember { mutableFloatStateOf(initial) }
    var h by remember { mutableIntStateOf(1) }
    GlassSurface(
        Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))
            .onSizeChanged { h = it.height.coerceAtLeast(1) }
            .pointerInput(enabled) {
                if (!enabled) detectTapGestures { onEnable() }
                else detectVerticalDragGestures { ch, d -> ch.consume(); value = (value - d / h).coerceIn(0f, 1f); onChange(value) }
            },
        shape = RoundedCornerShape(28.dp), tint = Color.Black.copy(alpha = 0.35f),
    ) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(value).background(Color.White.copy(alpha = 0.9f)))
        Column(Modifier.align(Alignment.BottomCenter).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, label, tint = if (value > 0.15f) Color.Gray else Color.White, modifier = Modifier.size(24.dp))
            if (!enabled) Text("Tap to allow", color = Color.White, fontSize = 10.sp)
        }
    }
}


@Composable
private fun MediaTile(vm: LauncherViewModel, tint: Color?) {
    val media by vm.g.media.media.collectAsStateWithLifecycle()
    GlassSurface(Modifier.fillMaxSize(), tint = tint ?: Color.Black.copy(alpha = 0.35f)) {
        val m = media
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val art = remember(m?.art) { m?.art?.asImageBitmap() }
                if (art != null) Image(art, null, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(m?.title?.ifBlank { null } ?: "Not Playing", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (m != null) Text(m.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
                }
            }
            if (m == null && !vm.g.notifications.isAccessGranted()) Text("Allow notification access for media", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.clickable { vm.host?.startIntent(vm.g.notifications.accessSettingsIntent()) })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(30.dp).clickable { vm.g.media.previous() })
                Icon(if (m?.isPlaying == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = Color.White, modifier = Modifier.size(30.dp).clickable { vm.g.media.playPause() })
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(30.dp).clickable { vm.g.media.next() })
            }
        }
    }
}

/** Add / remove / reorder / resize Control Center tiles. */
@Composable
private fun CcEditor(vm: LauncherViewModel, tiles: List<CcTile>) {
    val unused = CcTiles.ALL.filter { id -> tiles.none { it.id == id } }
    fun set(n: List<CcTile>) = vm.updateSettings { it.copy(ccTiles = n) }
    GlassSurface(Modifier.fillMaxWidth()) {
        LazyColumn(Modifier.padding(12.dp)) {
            itemsIndexed(tiles) { i, tile ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(specLabel(tile.id), color = Color.White, modifier = Modifier.weight(1f))
                    Text(if (tile.size >= 2) "Large" else "Small", color = Color(0xFF0A84FF), modifier = Modifier.clickable { set(tiles.toMutableList().also { it[i] = tile.copy(size = if (tile.size >= 2) 1 else 2) }) }.padding(8.dp))
                    IconAction(Icons.Rounded.KeyboardArrowUp, "Move up") { if (i > 0) set(tiles.toMutableList().also { val x = it.removeAt(i); it.add(i - 1, x) }) }
                    IconAction(Icons.Rounded.KeyboardArrowDown, "Move down") { if (i < tiles.lastIndex) set(tiles.toMutableList().also { val x = it.removeAt(i); it.add(i + 1, x) }) }
                    IconAction(Icons.Rounded.Delete, "Remove", Color(0xFFFF453A)) { set(tiles.filterIndexed { j, _ -> j != i }) }
                }
            }
            if (unused.isNotEmpty()) item { Text("More controls", color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) }
            itemsIndexed(unused) { _, id ->
                Row(Modifier.fillMaxWidth().clickable { set(tiles + CcTile(id)) }.padding(vertical = 8.dp)) {
                    Icon(Icons.Rounded.Add, "Add", tint = Color(0xFF30D158)); Spacer(Modifier.width(8.dp)); Text(specLabel(id), color = Color.White)
                }
            }
            item { Spacer(Modifier.height(8.dp)); GlassButton("Reset to default") { set(CcTiles.DEFAULT) } }
        }
    }
}

private fun specLabel(id: String) = id.replace('_', ' ').replaceFirstChar { it.uppercase() }
