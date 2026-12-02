package com.ultimate.launcher.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.db.Containers
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.data.search.FuzzyMatcher
import com.ultimate.launcher.ui.common.AppIconImage
import com.ultimate.launcher.ui.common.GlassButton
import com.ultimate.launcher.ui.common.GlassIconButton
import com.ultimate.launcher.ui.common.Pill
import com.ultimate.launcher.ui.home.HomeItemView
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.home.Overlay
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalSettings

/** Opened folder: editable title, paged grid, search for large folders, sort, add apps, colour. */
@Composable
fun FolderOverlay(vm: LauncherViewModel, folderId: Long) {
    val t = LocalLauncherTheme.current
    val s = LocalSettings.current
    val items by vm.items.collectAsStateWithLifecycle()
    val appMap by vm.appMap.collectAsStateWithLifecycle()
    val badges by vm.g.notifications.badges.collectAsStateWithLifecycle()
    val folder = items.firstOrNull { it.id == folderId }
    if (folder == null || folder.type != ItemType.FOLDER) { vm.closeOverlay(); return }
    val children = items.filter { it.container == folderId }.sortedBy { it.rank }
    var title by remember(folderId) { mutableStateOf(folder.title ?: "Folder") }
    var query by remember { mutableStateOf("") }
    val cols = s.folderColumns.coerceIn(3, 5)
    val perPage = cols * cols
    val shown = if (query.isBlank()) children else children.filter { FuzzyMatcher.score(query, vm.labelFor(it)) > 0 }
    val pages = ((shown.size + perPage - 1) / perPage).coerceAtLeast(1)
    val pager = rememberPagerState { pages }
    var showColors by remember { mutableStateOf(false) }
    val save = { if (title != folder.title) vm.updateItem(folder.copy(title = title)) }

    Scrim({ save(); vm.closeOverlay() }) {
        Column(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicTextField(
                title, { title = it }, singleLine = true,
                textStyle = TextStyle(color = t.text, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(t.accent),
                modifier = Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } },
            )
            Text("${children.size} apps", color = t.secondaryText, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            if (children.size > perPage) GlassSurface(Modifier.fillMaxWidth().padding(bottom = 10.dp)) { SearchField(query, { query = it }, "Search in folder") }
            val folderTint = if (folder.color != 0) Color(folder.color) else null
            GlassSurface(
                Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }.onGloballyPositioned {
                    val r = it.boundsInRoot()
                    vm.drag.folderRect = r; vm.drag.folderCols = cols
                    vm.drag.folderCellW = r.width / cols; vm.drag.folderCellH = r.width / cols
                },
                tint = folderTint ?: t.glassTint,
                elevation = 24.dp,
            ) {
                HorizontalPager(pager, Modifier.fillMaxWidth().padding(12.dp)) { p ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        shown.drop(p * perPage).take(perPage).chunked(cols).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { c ->
                                    Box(Modifier.weight(1f).height(92.dp)) { HomeItemView(vm, s, c, items, appMap, badges, 54.dp, 80.dp, 92.dp) }
                                }
                                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            if (pages > 1) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(pages) { i -> Box(Modifier.size(6.dp).clip(CircleShape).background(t.text.copy(alpha = if (i == pager.currentPage) 1f else 0.35f))) }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Add apps", icon = Icons.Rounded.Add) { save(); vm.overlay = Overlay.AppPicker(folderId) }
                GlassIconButton(Icons.AutoMirrored.Rounded.Sort, "Sort A–Z", size = 42.dp) { vm.viewModelScopeLaunch { vm.g.layout.sortFolder(folderId) { vm.labelFor(it) } } }
                GlassIconButton(Icons.Rounded.Palette, "Folder colour", size = 42.dp) { showColors = !showColors }
            }
            if (showColors) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 0x55FF453A, 0x55FF9F0A, 0x5530D158, 0x550A84FF, 0x55BF5AF2, 0x66000000, 0x33FFFFFF).forEach { c ->
                    Box(Modifier.size(30.dp).clip(CircleShape).background(if (c == 0) t.glassTint else Color(c)).clickable { vm.updateItem(folder.copy(color = c)) })
                }
            }
        }
    }
}

/** Multi-select app chooser with search (folder add, dock, sidebar, home). */
@Composable
fun AppPickerOverlay(vm: LauncherViewModel, ov: Overlay.AppPicker) {
    val t = LocalLauncherTheme.current
    val s = LocalSettings.current
    val apps by vm.apps.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }
    val inThisFolder = ov.folderId?.let { fid -> items.filter { it.container == fid }.mapNotNull { it.appKey }.toSet() }.orEmpty()
    val folderIds = items.filter { it.type == ItemType.FOLDER }.map { it.id }.toSet()
    val inOtherFolders = if (s.exclusiveGrouping && ov.folderId != null) items.filter { it.container in folderIds && it.container != ov.folderId }.mapNotNull { it.appKey }.toSet() else emptySet()
    val candidates = apps.filter { !it.hidden && it.key !in inThisFolder && it.key !in inOtherFolders }
        .filter { query.isBlank() || FuzzyMatcher.score(query, it.label) > 0 }
    Sheet(if (ov.folderId != null) "Add Apps" else "Choose Apps", { vm.closeOverlay() }, actions = {
        Text("Add (${selected.size})", color = t.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(enabled = selected.isNotEmpty()) {
            val chosen = selected.mapNotNull { k -> apps.firstOrNull { it.key == k } }
            when {
                ov.folderId != null -> { vm.addAppsToFolder(ov.folderId, chosen); vm.overlay = Overlay.Folder(ov.folderId); return@clickable }
                ov.forDock -> vm.viewModelScopeLaunch { vm.g.layout.replaceDock(chosen) }
                ov.forSidebar -> vm.updateSettings { it.copy(sidebarApps = chosen.map { a -> a.key }) }
                else -> vm.addAppsToHome(chosen)
            }
            vm.closeOverlay()
        }.padding(6.dp))
    }) {
        SearchField(query, { query = it }, "Search")
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.heightIn(max = 460.dp)) {
            items(candidates, key = { it.key }) { a -> PickRow(a, a.key in selected) { if (a.key in selected) selected.remove(a.key) else selected.add(a.key) } }
        }
    }
}

@Composable
fun PickRow(app: AppInfo, checked: Boolean, onClick: () -> Unit) {
    val t = LocalLauncherTheme.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIconImage(app, 40.dp)
        Spacer(Modifier.width(12.dp))
        Text(app.label, color = t.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Box(Modifier.size(24.dp).clip(CircleShape).background(if (checked) t.accent else t.text.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            if (checked) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun FolderChooserOverlay(vm: LauncherViewModel, ids: List<Long>) {
    val items by vm.items.collectAsStateWithLifecycle()
    val folders = items.filter { it.type == ItemType.FOLDER }
    Sheet("Add to Folder", { vm.closeOverlay() }) {
        GlassButton("New folder") { vm.viewModelScopeLaunch { vm.g.layout.createFolderFromItems(ids, "Folder") }; vm.closeOverlay() }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.heightIn(max = 400.dp)) {
            items(folders, key = { it.id }) { f ->
                Text(f.title ?: "Folder", color = LocalLauncherTheme.current.text, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable {
                    vm.viewModelScopeLaunch { ids.forEach { vm.g.layout.addToFolder(f.id, it) } }; vm.closeOverlay()
                }.padding(vertical = 12.dp))
            }
        }
    }
}

@Composable
fun MoveToPageOverlay(vm: LauncherViewModel, ids: List<Long>) {
    val pages = vm.visiblePages()
    Sheet("Move to Page", { vm.closeOverlay() }) {
        pages.forEachIndexed { i, p ->
            Text(p.name.ifBlank { "Page ${i + 1}" }, color = LocalLauncherTheme.current.text, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable {
                vm.viewModelScopeLaunch { vm.g.layout.moveToPage(ids, p.id) }; vm.selection.clear(); vm.closeOverlay()
            }.padding(vertical = 12.dp))
        }
        Pill("New page", false) { vm.viewModelScopeLaunch { val id = vm.g.layout.addPage(); vm.g.layout.moveToPage(ids, id) }; vm.selection.clear(); vm.closeOverlay() }
    }
    @Suppress("UNUSED_EXPRESSION") Containers.DESKTOP
}
