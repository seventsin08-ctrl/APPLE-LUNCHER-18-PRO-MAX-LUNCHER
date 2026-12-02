package com.ultimate.launcher.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.data.apps.AppCategory
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.search.FuzzyMatcher
import com.ultimate.launcher.data.settings.DrawerMode
import com.ultimate.launcher.data.settings.DrawerSort
import com.ultimate.launcher.ui.common.AppIconImage
import com.ultimate.launcher.ui.common.Pill
import com.ultimate.launcher.ui.common.SectionTitle
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalSettings
import kotlinx.coroutines.launch

/** App Library (grouped) and the alternative drawer styles, switchable in settings. */
@Composable
fun LibraryOverlay(vm: LauncherViewModel) {
    val s = LocalSettings.current
    val t = LocalLauncherTheme.current
    val all by vm.apps.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) } // 0 personal, 1 work, 2 hidden
    var expanded by remember { mutableStateOf<String?>(null) }
    val hasWork = all.any { it.isWorkProfile }
    val base = when (tab) {
        1 -> all.filter { it.isWorkProfile && !it.hidden }
        2 -> all.filter { it.hidden }
        else -> all.filter { !it.hidden && (s.drawerShowWork || !it.isWorkProfile) && (!hasWork || !it.isWorkProfile || !s.drawerShowWork || true) }
    }
    val sorted = when (s.drawerSort) {
        DrawerSort.NAME -> base.sortedBy { it.label.lowercase() }
        DrawerSort.INSTALL -> base.sortedByDescending { it.installTime }
        DrawerSort.USAGE -> base.sortedByDescending { it.launchCount }
        DrawerSort.CATEGORY -> base.sortedWith(compareBy({ it.category.ordinal }, { it.label.lowercase() }))
    }
    val filtered = if (query.isBlank()) sorted else sorted.map { it to FuzzyMatcher.score(query, it.label) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    val close = { vm.closeOverlay() }

    Scrim(close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(10.dp))
            GlassSurface(Modifier.fillMaxWidth()) { SearchField(query, { query = it }, if (s.drawerMode == DrawerMode.APP_LIBRARY) "App Library" else "Search apps") }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Personal", tab == 0) { tab = 0 }
                if (hasWork) Pill("Work", tab == 1) { tab = 1 }
                Pill("Hidden", tab == 2) { vm.unlockHidden { tab = 2 } }
            }
            Spacer(Modifier.height(10.dp))
            when {
                tab == 2 && !vm.unlockedHidden -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Lock, "Locked", tint = t.text, modifier = Modifier.size(48.dp)) }
                query.isNotBlank() || s.drawerMode == DrawerMode.ALPHA_LIST || s.drawerMode == DrawerMode.MINIMAL || s.drawerMode == DrawerMode.COMPACT ->
                    AlphaList(vm, filtered, minimal = s.drawerMode == DrawerMode.MINIMAL && query.isBlank(), compact = s.drawerMode == DrawerMode.COMPACT, close = close)
                expanded != null -> {
                    val cat = expanded!!
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("‹ Back", color = t.accent, modifier = Modifier.clickable { expanded = null }.padding(8.dp))
                        SectionTitle(cat)
                    }
                    Grid(vm, groups(vm, filtered)[cat].orEmpty(), close)
                }
                s.drawerMode == DrawerMode.APP_LIBRARY -> AppLibraryGrid(vm, filtered, close) { expanded = it }
                s.drawerMode == DrawerMode.CATEGORIZED -> Categorized(vm, filtered, close)
                s.drawerMode == DrawerMode.PAGED -> Paged(vm, filtered, close)
                else -> Grid(vm, filtered, close)
            }
        }
    }
}

fun groups(vm: LauncherViewModel, apps: List<AppInfo>): LinkedHashMap<String, List<AppInfo>> {
    val out = LinkedHashMap<String, List<AppInfo>>()
    val sugg = apps.filter { it.launchCount > 0 }.sortedByDescending { it.launchCount }.take(4)
    if (sugg.isNotEmpty()) out["Suggestions"] = sugg
    val recent = apps.sortedByDescending { it.installTime }.take(4)
    out["Recently Added"] = recent
    AppCategory.entries.forEach { c -> val l = apps.filter { it.category == c }; if (l.isNotEmpty()) out[c.title] = l }
    @Suppress("UNUSED_EXPRESSION") vm
    return out
}

@Composable
private fun AppLibraryGrid(vm: LauncherViewModel, apps: List<AppInfo>, close: () -> Unit, onExpand: (String) -> Unit) {
    val t = LocalLauncherTheme.current
    val g = remember(apps) { groups(vm, apps) }
    LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        g.forEach { (name, list) ->
            item(key = name) {
                Column {
                    GlassSurface(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                            val big = if (list.size <= 4) list else list.take(3)
                            listOf(0, 2).forEach { start ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    for (i in start until start + 2) {
                                        val a = big.getOrNull(i)
                                        if (a != null) AppTile(vm, a, 56.dp, showLabel = false, onLaunched = close)
                                        else if (i == 3 && list.size > 4) {
                                            // Fourth quadrant: mini icons, tap to expand the category.
                                            Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).clickable { onExpand(name) }) {
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.align(Alignment.Center)) {
                                                    list.drop(3).take(4).chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { r.forEach { AppIconImage(it, 24.dp) } } }
                                                }
                                            }
                                        } else Spacer(Modifier.size(56.dp))
                                    }
                                }
                            }
                        }
                    }
                    Text(name, color = t.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp).clickable { onExpand(name) })
                }
            }
        }
        item(span = { GridItemSpan(2) }) { Spacer(Modifier.height(120.dp)) }
    }
}

@Composable
private fun Grid(vm: LauncherViewModel, apps: List<AppInfo>, close: () -> Unit) {
    LazyVerticalGrid(GridCells.Adaptive(78.dp), verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
        items(apps, key = { it.key }) { AppTile(vm, it, 56.dp, onLaunched = close) }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(120.dp)) }
    }
}

@Composable
private fun Paged(vm: LauncherViewModel, apps: List<AppInfo>, close: () -> Unit) {
    val per = 24
    val pages = ((apps.size + per - 1) / per).coerceAtLeast(1)
    val state = rememberPagerState { pages }
    HorizontalPager(state, Modifier.fillMaxSize()) { p ->
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            apps.drop(p * per).take(per).chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { AppTile(vm, it, 56.dp, modifier = Modifier.width(76.dp), onLaunched = close) }
                    repeat(4 - row.size) { Spacer(Modifier.width(76.dp)) }
                }
            }
        }
    }
}

@Composable
private fun Categorized(vm: LauncherViewModel, apps: List<AppInfo>, close: () -> Unit) {
    val byCat = apps.groupBy { it.category }.toSortedMap(compareBy { it.ordinal })
    LazyColumn(Modifier.fillMaxSize()) {
        byCat.forEach { (cat, list) ->
            item(key = cat.name) {
                SectionTitle(cat.title)
                list.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { AppTile(vm, it, 52.dp, modifier = Modifier.width(76.dp), onLaunched = close) }
                        repeat(4 - row.size) { Spacer(Modifier.width(76.dp)) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(120.dp)) }
    }
}

/** Alphabetical list with an A–Z fast-scroll index (Niagara-style when minimal). */
@Composable
private fun AlphaList(vm: LauncherViewModel, apps: List<AppInfo>, minimal: Boolean, compact: Boolean, close: () -> Unit) {
    val t = LocalLauncherTheme.current
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val letters = apps.map { it.label.firstOrNull()?.uppercaseChar()?.takeIf { c -> c.isLetter() } ?: '#' }
    Row(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = state) {
            items(apps, key = { it.key }) { AppRow(vm, it, if (compact) 32.dp else 42.dp, minimal = minimal, onLaunched = close) }
            item { Spacer(Modifier.height(120.dp)) }
        }
        Column(Modifier.fillMaxHeight().padding(start = 4.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            letters.distinct().forEach { l ->
                Text(l.toString(), color = t.secondaryText, fontSize = 11.sp, modifier = Modifier.clickable {
                    val idx = letters.indexOf(l); if (idx >= 0) scope.launch { state.scrollToItem(idx) }
                }.padding(horizontal = 4.dp))
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") Modifier.background(t.accent)
}
