package com.ultimate.launcher.ui.overlays

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.ultimate.launcher.data.search.FuzzyMatcher
import com.ultimate.launcher.ui.common.Pill
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.home.Overlay
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalSettings
import com.ultimate.launcher.ui.widgets.WidgetCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Widget gallery: launcher widgets (with sizes), Smart Stack, and installed Android widgets. */
@Composable
fun WidgetGalleryOverlay(vm: LauncherViewModel) {
    val t = LocalLauncherTheme.current
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    val providers by produceState(emptyList<com.ultimate.launcher.ui.widgets.WidgetProviderEntry>()) {
        value = withContext(Dispatchers.IO) { vm.g.widgets.providers(vm.g.apps.profiles()) }
    }
    Sheet("Widgets", { vm.closeOverlay() }) {
        SearchField(query, { query = it }, "Search widgets")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Launcher", tab == 0) { tab = 0 }
            Pill("Apps (${providers.size})", tab == 1) { tab = 1 }
        }
        Spacer(Modifier.height(8.dp))
        if (tab == 0) {
            val kinds = WidgetCatalog.kinds.filter { query.isBlank() || FuzzyMatcher.score(query, it.title + " " + it.category) > 0 }
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                item {
                    GlassSurface(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { vm.addSmartStack() }) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Smart Stack", color = t.text, fontWeight = FontWeight.SemiBold)
                            Text("Rotates At a Glance, Calendar, Batteries, Weather and Notes", color = t.secondaryText, fontSize = 12.sp)
                        }
                    }
                }
                item {
                    GlassSurface(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { vm.closeOverlay(); vm.host?.openSettings("designer") }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Edit, null, tint = t.accent); Spacer(Modifier.width(8.dp))
                            Text("Widget Designer…", color = t.text, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                items(kinds, key = { it.id }) { k ->
                    GlassSurface(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(k.title, color = t.text, fontWeight = FontWeight.SemiBold)
                            Text(k.description, color = t.secondaryText, fontSize = 12.sp)
                            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                k.sizes.forEach { (w, h) -> Pill("$w×$h", false) { vm.addCustomWidget(k.id, w, h) } }
                            }
                        }
                    }
                }
            }
        } else {
            val list = providers.filter { query.isBlank() || FuzzyMatcher.score(query, it.label + " " + it.appLabel) > 0 }
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(list, key = { it.info.provider.flattenToString() + it.user.hashCode() }) { p ->
                    val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, p) {
                        value = withContext(Dispatchers.IO) {
                            runCatching { (p.info.loadPreviewImage(ctx, 0) ?: p.info.loadIcon(ctx, 0))?.toBitmap(160, 100)?.asImageBitmap() }.getOrNull()
                        }
                    }
                    Row(Modifier.fillMaxWidth().clickable { vm.beginAddAppWidget(p) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(80.dp, 50.dp).clip(RoundedCornerShape(10.dp))) { preview?.let { Image(it, null, Modifier.fillMaxSize()) } }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(p.label, color = t.text, fontWeight = FontWeight.Medium)
                            Text(p.appLabel, color = t.secondaryText, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Small edge handle that opens the Smart Sidebar (avoids the system back-gesture edge). */
@Composable
fun SidebarHandle(vm: LauncherViewModel) {
    val s = LocalSettings.current
    if (!s.sidebarEnabled || vm.editMode || vm.drag.isDragging) return
    val t = LocalLauncherTheme.current
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.align(if (s.sidebarLeft) Alignment.TopStart else Alignment.TopEnd)
                .padding(top = (s.sidebarHandleOffset * 600).dp)
                .size(22.dp, 90.dp)
                .clickable(onClickLabel = "Open sidebar") { vm.overlay = Overlay.Sidebar }
                .pointerInput(Unit) { detectHorizontalDragGestures { _, d -> if ((d < -8 && !s.sidebarLeft) || (d > 8 && s.sidebarLeft)) vm.overlay = Overlay.Sidebar } },
            contentAlignment = Alignment.Center,
        ) { GlassSurface(Modifier.size(5.dp, 64.dp), shape = RoundedCornerShape(3.dp), tint = t.text.copy(alpha = 0.45f)) {} }
    }
}

/** Smart Sidebar: favourite apps, recent apps and launcher tools in a floating edge panel. */
@Composable
fun SidebarOverlay(vm: LauncherViewModel) {
    val s = LocalSettings.current
    val t = LocalLauncherTheme.current
    val apps = vm.apps.value
    val favs = s.sidebarApps.mapNotNull { k -> apps.firstOrNull { it.key == k } }.ifEmpty { apps.filter { !it.hidden }.sortedByDescending { it.launchCount }.take(8) }
    val recent = apps.filter { it.lastLaunched > 0 && !it.hidden }.sortedByDescending { it.lastLaunched }.take(5)
    Scrim({ vm.closeOverlay() }) {
        GlassSurface(Modifier.align(if (s.sidebarLeft) Alignment.CenterStart else Alignment.CenterEnd).padding(8.dp).width(96.dp).fillMaxHeight(0.8f), elevation = 18.dp) {
            LazyColumn(Modifier.fillMaxSize().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("Apps", color = t.secondaryText, fontSize = 11.sp) }
                items(favs, key = { "f" + it.key }) { a -> AppTile(vm, a, 48.dp, modifier = Modifier.width(80.dp), onLaunched = { vm.closeOverlay() }) }
                if (recent.isNotEmpty()) item { Text("Recent", color = t.secondaryText, fontSize = 11.sp) }
                items(recent, key = { "r" + it.key }) { a -> AppTile(vm, a, 40.dp, showLabel = false, onLaunched = { vm.closeOverlay() }) }
                item { Text("Tools", color = t.secondaryText, fontSize = 11.sp) }
                item { Text("Notes", color = t.text, modifier = Modifier.clickable { vm.closeOverlay(); vm.host?.openTools("notes") }.padding(4.dp)) }
                item { Text("Calc", color = t.text, modifier = Modifier.clickable { vm.closeOverlay(); vm.host?.openTools("calculator") }.padding(4.dp)) }
                item { Text("Timer", color = t.text, modifier = Modifier.clickable { vm.closeOverlay(); vm.host?.openTools("timer") }.padding(4.dp)) }
                item { Text("Edit", color = t.accent, modifier = Modifier.clickable { vm.overlay = Overlay.AppPicker(null, forSidebar = true) }.padding(4.dp)) }
            }
        }
    }
}
