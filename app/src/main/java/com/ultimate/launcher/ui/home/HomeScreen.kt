package com.ultimate.launcher.ui.home

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.core.CrashGuard
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.db.Containers
import com.ultimate.launcher.data.db.ItemEntity
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.data.db.PageEntity
import com.ultimate.launcher.data.settings.Gestures
import com.ultimate.launcher.data.settings.LauncherSettings
import com.ultimate.launcher.data.settings.PageIndicatorStyle
import com.ultimate.launcher.data.settings.PageScroll
import com.ultimate.launcher.data.settings.SearchBarStyle
import com.ultimate.launcher.data.settings.SurfaceStyle
import com.ultimate.launcher.data.settings.TransitionPreset
import com.ultimate.launcher.data.settings.WallpaperMode
import com.ultimate.launcher.ui.common.AppIconImage
import com.ultimate.launcher.ui.common.GlassButton
import com.ultimate.launcher.ui.common.GlassIconButton
import com.ultimate.launcher.ui.common.pressable
import com.ultimate.launcher.ui.overlays.Overlays
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LauncherThemeProvider
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalMotion
import com.ultimate.launcher.ui.theme.LocalSettings
import com.ultimate.launcher.ui.theme.LocalWallpaper
import com.ultimate.launcher.ui.theme.WallpaperImages
import com.ultimate.launcher.ui.widgets.HomeWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/** Grid dimensions for the current device class and orientation. */
data class GridSpec(val cols: Int, val rows: Int, val readOnly: Boolean)

fun gridSpec(s: LauncherSettings, widthDp: Int, heightDp: Int): GridSpec {
    val tablet = minOf(widthDp, heightDp) >= 600
    val landscape = widthDp > heightDp
    return when {
        s.seniorMode -> GridSpec(3, 4, false)
        s.simplifiedMode -> GridSpec(4, 5, false)
        tablet -> GridSpec(s.tabletColumns, s.tabletRows, false)
        landscape -> GridSpec(s.landscapeColumns, s.landscapeRows, true)
        else -> GridSpec(s.gridColumns, s.gridRows, false)
    }
}

@Composable
fun LauncherRoot(vm: LauncherViewModel, safeMode: Boolean) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val wp by vm.g.wallpaper.current.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth
        val hPx = constraints.maxHeight
        LaunchedEffect(s.wallpaperMode, s.gradientPreset, s.wallpaperImage, s.slideshowImages, s.dayImage, s.nightImage, s.wpBlur, s.wpBrightness, s.wpSaturation, s.wpContrast, wPx, hPx) {
            vm.g.wallpaper.ensure(s, wPx, hPx)
        }
        // Slideshow / time-based rotation, checked once a minute while the launcher is visible.
        LaunchedEffect(s.wallpaperMode, s.slideshowMinutes) {
            if (s.wallpaperMode == WallpaperMode.SLIDESHOW || s.wallpaperMode == WallpaperMode.TIME_BASED) while (true) { delay(60_000); vm.g.wallpaper.ensure(s, wPx, hPx) }
        }
        val images = remember(wp, wPx, hPx) { WallpaperImages(wp?.full?.asImageBitmap(), wp?.blurred?.asImageBitmap(), wPx.toFloat(), hPx.toFloat()) }
        LauncherThemeProvider(s, wp?.isDark, wp?.accent?.let { Color(it) }, images, safeMode) {
            val scroll = remember { mutableFloatStateOf(0f) }
            val viewConfig = LocalViewConfiguration.current
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    // Root drag tracker: sees every pointer event first while a drag is armed or active.
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val d = vm.drag
                            if (d.armed == null && d.active == null) continue
                            val ch = ev.changes.firstOrNull() ?: continue
                            if (d.active == null) {
                                if (!ch.pressed) { d.armed = null; continue }
                                if ((ch.position - d.armedAt).getDistance() > viewConfig.touchSlop) {
                                    vm.beginDrag()
                                    if (vm.drag.active != null) ev.changes.forEach { it.consume() }
                                }
                            } else {
                                ev.changes.forEach { it.consume() }
                                if (ch.pressed) vm.onDragMove(ch.position) else vm.onDrop()
                            }
                        }
                    }
                },
            ) {
                vm.drag.screenWidth = wPx.toFloat()
                WallpaperLayer(s, images, scroll.floatValue)
                val overlayOpen = vm.overlay != Overlay.None || vm.menu != null
                val t = LocalLauncherTheme.current
                val motion = LocalMotion.current
                val p by animateFloatAsState(if (overlayOpen) 1f else 0f, motion.spring(), label = "backdrop")
                LaunchedEffect(overlayOpen, t.useBlur, s.windowBlur, images.full) {
                    // System wallpaper: blur it through the window (Android 12+ cross-window blur).
                    vm.host?.setWindowBlur(if (overlayOpen && s.windowBlur && images.full == null && t.useBlur) s.glassBlur.toInt() else 0)
                }
                HomeContent(
                    vm, s,
                    onScroll = { scroll.floatValue = it },
                    modifier = Modifier
                        .graphicsLayer { val sc = 1f - 0.06f * p; scaleX = sc; scaleY = sc; alpha = 1f - 0.25f * p }
                        .then(if (t.useBlur && p > 0.01f && Build.VERSION.SDK_INT >= 31) Modifier.blur((24 * p).dp) else Modifier),
                )
                // Frosted backdrop behind overlays
                if (p > 0.01f) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = p }) {
                        images.blurred?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = if (t.useBlur) 0.0f else 0.85f) }
                        Box(Modifier.fillMaxSize().background(t.panelBackdrop))
                    }
                }
                Overlays(vm)
                ContextMenuLayer(vm)
                DragLayer(vm)
            }
            LaunchedEffect(Unit) { delay(3000); CrashGuard.markHealthy(vm.getApplication()) }
        }
    }
}

@Composable
fun WallpaperLayer(s: LauncherSettings, images: WallpaperImages, scroll: Float) {
    val full = images.full ?: return
    val zoom = if (s.parallax) s.wpZoom.coerceIn(1f, 1.4f) else 1f
    val t = LocalLauncherTheme.current
    val animated = s.wallpaperMode == WallpaperMode.ANIMATED && !LocalMotion.current.reduce
    val phase = if (animated) {
        val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "wp")
        inf.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(24000), androidx.compose.animation.core.RepeatMode.Reverse), label = "wpPhase").value
    } else 0f
    Image(
        full, null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            val extra = size.width * (zoom - 1f)
            scaleX = zoom + phase * 0.08f; scaleY = zoom + phase * 0.08f
            translationX = if (s.parallax) extra / 2f - scroll.coerceIn(0f, 1f) * extra else 0f
            rotationZ = phase * 2f
        },
    )
    if (s.dimWallpaperInDark && t.isDark) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
}

@Composable
fun HomeContent(vm: LauncherViewModel, s: LauncherSettings, onScroll: (Float) -> Unit, modifier: Modifier = Modifier) {
    val conf = LocalConfiguration.current
    val spec = gridSpec(s, conf.screenWidthDp, conf.screenHeightDp)
    vm.landscapeReadOnly = spec.readOnly
    LaunchedEffect(spec, s.autoAlign, s.dockCapacity) {
        if (!spec.readOnly) {
            val L = vm.g.layout
            val old = L.cols
            if (old != spec.cols || L.rows != spec.rows) {
                if (vm.layoutReady.value) L.applyGridChange(old, spec.cols, spec.rows) else { L.cols = spec.cols; L.rows = spec.rows }
            }
            L.autoAlign = s.autoAlign; L.dockCapacity = s.dockCapacity
        }
    }
    val allPages by vm.pages.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val badges by vm.g.notifications.badges.collectAsStateWithLifecycle()
    val appMap by vm.appMap.collectAsStateWithLifecycle()
    val pages = remember(allPages, s.activeProfileId, profiles) { vm.visiblePages() }
    val t = LocalLauncherTheme.current
    var dockShown by remember { mutableStateOf(!s.dockAutoHide) }
    LaunchedEffect(s.dockAutoHide, dockShown) { if (s.dockAutoHide && dockShown) { delay(5000); dockShown = false } else if (!s.dockAutoHide) dockShown = true }

    Column(
        modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = if (s.oneHandedMode) 0.dp else 0.dp)
            .homeGestures(
                enabled = { !vm.editMode && !vm.drag.isDragging && vm.drag.armed == null && vm.overlay == Overlay.None && vm.menu == null },
                sensitivity = { s.gestureSensitivity },
                topRegion = { s.topRegionFraction },
                dockRect = { vm.drag.dockRect },
                onGesture = { g -> if (g == Gestures.DOCK_SWIPE_UP && s.dockAutoHide && !dockShown) dockShown = true else vm.runGesture(g) },
            ),
    ) {
        if (s.oneHandedMode) Spacer(Modifier.weight(0.35f))
        if (vm.editMode) EditTopBar(vm, s) else Spacer(Modifier.height(8.dp))
        if (pages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth())
        } else {
            HomePager(vm, s, spec, pages, items, appMap, badges, onScroll, Modifier.weight(1f).fillMaxWidth())
        }
        if (vm.editMode && vm.selectMode) SelectionBar(vm)
        else if (vm.editMode) EditBottomBar(vm, s)
        if (s.dockEnabled && !s.minimalHome) {
            AnimatedVisibility(dockShown || vm.drag.isDragging, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                Dock(vm, s, items, appMap, badges)
            }
            if (s.dockAutoHide && !dockShown && !vm.drag.isDragging) {
                Box(Modifier.fillMaxWidth().height(28.dp).clickable(onClickLabel = "Show dock") { dockShown = true }, contentAlignment = Alignment.Center) {
                    Box(Modifier.width(48.dp).height(5.dp).background(t.text.copy(alpha = 0.5f), CircleShape))
                }
            }
        } else Spacer(Modifier.height(12.dp))
    }
}

private fun pageCount(n: Int, infinite: Boolean) = if (infinite && n > 1) n * 1000 else n

@Composable
fun HomePager(
    vm: LauncherViewModel,
    s: LauncherSettings,
    spec: GridSpec,
    pages: List<PageEntity>,
    items: List<ItemEntity>,
    appMap: Map<String, AppInfo>,
    badges: Map<String, Int>,
    onScroll: (Float) -> Unit,
    modifier: Modifier,
) {
    val n = pages.size
    val infinite = s.infiniteScroll && n > 1
    val defaultIdx = pages.indexOfFirst { it.isDefault }.coerceAtLeast(0)
    val state = rememberPagerState(initialPage = if (infinite) n * 500 + defaultIdx else defaultIdx) { pageCount(n, infinite) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(state, n) {
        snapshotFlow { state.currentPage }.collect { idx -> pages.getOrNull(idx % n)?.let { vm.currentPageId = it.id } }
    }
    LaunchedEffect(state, n) {
        snapshotFlow { state.currentPage + state.currentPageOffsetFraction }.collect { f ->
            val real = if (infinite) ((f % n) + n) % n else f
            onScroll(if (n <= 1) 0.5f else real / (n - 1))
        }
    }
    LaunchedEffect(vm.requestPageIndex) {
        val r = vm.requestPageIndex ?: return@LaunchedEffect
        vm.requestPageIndex = null
        val target = if (r == -1) defaultIdx else r
        if (infinite) {
            val base = state.currentPage - state.currentPage % n
            scope.launch { state.animateScrollToPage(base + target.coerceIn(0, n - 1)) }
        } else state.animateScrollToPage(target.coerceIn(0, (n - 1).coerceAtLeast(0)))
    }
    Column(modifier) {
        val pageContent: @Composable (Int) -> Unit = { index ->
            val page = pages[index % n]
            val offset = (state.currentPage - index) + state.currentPageOffsetFraction
            Box(Modifier.fillMaxSize().pageTransition(s.transition, offset, LocalMotion.current.reduce)) {
                GridPage(vm, s, spec, page, items, appMap, badges, isCurrent = { vm.currentPageId == page.id })
            }
        }
        val pagerModifier = Modifier.weight(1f).fillMaxWidth()
        if (s.pageScroll == PageScroll.VERTICAL) {
            VerticalPager(state, pagerModifier, beyondViewportPageCount = 1, userScrollEnabled = !vm.drag.isDragging) { pageContent(it) }
        } else {
            HorizontalPager(state, pagerModifier, beyondViewportPageCount = 1, userScrollEnabled = !vm.drag.isDragging) { pageContent(it) }
        }
        PageIndicatorOrSearch(vm, s, state, n, infinite)
    }
}

/** Page transition presets applied with graphicsLayer (cheap, GPU only). */
fun Modifier.pageTransition(preset: TransitionPreset, offset: Float, reduce: Boolean): Modifier = graphicsLayer {
    val o = offset.coerceIn(-1f, 1f)
    val a = o.absoluteValue
    if (reduce || preset == TransitionPreset.MINIMAL) { alpha = 1f - a * 0.6f; return@graphicsLayer }
    when (preset) {
        TransitionPreset.FADE -> { translationX = o * size.width; alpha = 1f - a }
        TransitionPreset.SCALE -> { val sc = 1f - 0.18f * a; scaleX = sc; scaleY = sc; alpha = 1f - a * 0.4f }
        TransitionPreset.CUBE -> { cameraDistance = 12f * density; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (o > 0) 1f else 0f, 0.5f); rotationY = -o * 70f }
        TransitionPreset.STACK -> if (o < 0) { translationX = o * size.width; val sc = 1f - 0.15f * a; scaleX = sc; scaleY = sc; alpha = 1f - a * 0.5f }
        TransitionPreset.DEPTH -> { val sc = 1f - 0.25f * a; scaleX = sc; scaleY = sc; alpha = 1f - a * 0.7f }
        TransitionPreset.PARALLAX -> { translationX = o * size.width * 0.35f }
        TransitionPreset.SLIDE, TransitionPreset.APPLE_SPRING, TransitionPreset.MINIMAL -> {}
    }
}

@Composable
fun GridPage(
    vm: LauncherViewModel,
    s: LauncherSettings,
    spec: GridSpec,
    page: PageEntity,
    items: List<ItemEntity>,
    appMap: Map<String, AppInfo>,
    badges: Map<String, Int>,
    isCurrent: () -> Boolean,
) {
    val density = LocalDensity.current
    val hiddenFolders = s.hiddenFolders
    var pageItems = items.filter { it.container == Containers.DESKTOP && it.pageId == page.id && it.id !in hiddenFolders }
        .filter { it.type != ItemType.APP || appMap[it.appKey]?.hidden != true }
    if (spec.readOnly) {
        // Phone landscape shows the portrait layout remapped by reading order.
        val res = com.ultimate.launcher.data.layout.GridEngine.remap(s.gridColumns, spec.cols, spec.rows, pageItems.map { com.ultimate.launcher.data.layout.GridItem(it.id, it.cellX, it.cellY, it.spanX, it.spanY) })
        val pos = res.placed.associateBy { it.id }
        pageItems = pageItems.mapNotNull { e -> pos[e.id]?.let { e.copy(cellX = it.x, cellY = it.y, spanX = it.w, spanY = it.h) } }
    }
    val tapState = remember { TapCounter() }
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .padding(horizontal = s.horizontalMargin.dp)
            .onGloballyPositioned { c ->
                if (isCurrent()) {
                    vm.drag.gridRect = c.boundsInRoot()
                    vm.drag.cellW = c.size.width.toFloat() / spec.cols
                    vm.drag.cellH = c.size.height.toFloat() / spec.rows
                }
            }
            .pointerInput(vm.editMode) {
                detectTapGestures(
                    onLongPress = { vm.enterEditMode() },
                    onTap = {
                        if (vm.editMode) { vm.exitEditMode(); return@detectTapGestures }
                        if (tapState.onTap()) { tapState.pending?.cancel(); tapState.pending = null; vm.runGesture(Gestures.TRIPLE_TAP) }
                    },
                    onDoubleTap = {
                        tapState.lastDouble = System.currentTimeMillis()
                        tapState.pending?.cancel()
                        tapState.pending = scope.launch { delay(320); tapState.pending = null; vm.runGesture(Gestures.DOUBLE_TAP) }
                    },
                )
            },
    ) {
        val cellW = maxWidth / spec.cols
        val cellH = maxHeight / spec.rows
        val iconSize = iconSizeFor(cellW, cellH, s)
        if (s.devShowGrid) DevGrid(spec.cols, spec.rows, cellW, cellH)
        if (vm.drag.isDragging && isCurrent()) {
            val tgt = vm.drag.target
            if (tgt is DropTarget.Cell) {
                val w = (vm.drag.active as? DragSource.Item)?.item?.spanX ?: 1
                val h = (vm.drag.active as? DragSource.Item)?.item?.spanY ?: 1
                Box(
                    Modifier.offset(cellW * tgt.x, cellH * tgt.y).size(cellW * w, cellH * h).padding(4.dp)
                        .border(1.5.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                )
            }
        }
        val preview = if (isCurrent()) vm.drag.preview else emptyMap()
        val dragged = vm.drag.draggedIds
        for (item in pageItems) {
            val target = preview[item.id] ?: (item.cellX to item.cellY)
            val px = with(density) { IntOffset((cellW * target.first).roundToPx(), (cellH * target.second).roundToPx()) }
            val off by animateIntOffsetAsState(px, LocalMotion.current.spring(), label = "cell${item.id}")
            Box(
                Modifier
                    .offset { off }
                    .size(cellW * item.spanX, cellH * item.spanY)
                    .graphicsLayer { alpha = if (item.id in dragged) 0f else 1f },
            ) {
                HomeItemView(vm, s, item, items, appMap, badges, iconSize, cellW, cellH)
            }
        }
    }
}

class TapCounter {
    var lastDouble = 0L
    var pending: kotlinx.coroutines.Job? = null
    fun onTap(): Boolean = System.currentTimeMillis() - lastDouble < 450
}

fun iconSizeFor(cellW: Dp, cellH: Dp, s: LauncherSettings): Dp {
    val base = minOf(cellW.value * 0.66f, cellH.value * (if (s.showLabels) 0.56f else 0.72f))
    val scaled = base * s.iconScale * (if (s.seniorMode) 1.15f else 1f) * (if (s.largeTargets) 1.08f else 1f)
    return scaled.coerceIn(28f, 96f).dp
}

@Composable
private fun DevGrid(cols: Int, rows: Int, cellW: Dp, cellH: Dp) {
    for (y in 0 until rows) for (x in 0 until cols) {
        Box(Modifier.offset(cellW * x, cellH * y).size(cellW, cellH).border(0.5.dp, Color.Red.copy(alpha = 0.4f)))
    }
}

/** Renders one home item (app, folder, shortcut, widget, stack) with its gestures. */
@Composable
fun HomeItemView(
    vm: LauncherViewModel,
    s: LauncherSettings,
    item: ItemEntity,
    all: List<ItemEntity>,
    appMap: Map<String, AppInfo>,
    badges: Map<String, Int>,
    iconSize: Dp,
    cellW: Dp,
    cellH: Dp,
    inDock: Boolean = false,
) {
    val ref = remember { CoordsRef() }
    val app = item.appKey?.let { appMap[it] }
    val label = vm.labelFor(item)
    val selected = if (vm.selectMode) item.id in vm.selection else null
    val baseModifier = Modifier.fillMaxSize().onGloballyPositioned { ref.coords = it }
    val tapAction: () -> Unit = {
        when {
            vm.selectMode -> vm.toggleSelect(item.id)
            item.type == ItemType.FOLDER -> vm.openFolder(item.id)
            vm.editMode -> {}
            else -> vm.launchItem(item, ref.coords?.boundsInRoot()?.let { android.graphics.Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) })
        }
    }
    val longPress: (Offset, Offset) -> Unit = { p, tl ->
        val bounds = ref.coords?.boundsInRoot() ?: androidx.compose.ui.geometry.Rect(tl, tl)
        vm.arm(DragSource.Item(item), p, tl, bounds.width)
        if (!vm.editMode || item.type == ItemType.CUSTOM_WIDGET || item.type == ItemType.APP_WIDGET || item.type == ItemType.STACK) {
            if (!vm.selectMode) vm.showMenu(item, app, bounds)
        }
    }
    when (item.type) {
        ItemType.APP, ItemType.SHORTCUT -> {
            val badge = badges[item.packageName] ?: 0
            AppIconCell(
                app = app, label = label, iconSize = iconSize, badge = badge, editMode = vm.editMode, selected = selected,
                seed = item.id, showLabel = !inDock,
                onRemove = { vm.removeItems(listOf(item.id)) },
                modifier = baseModifier.iconGestures(item.id, vm.editMode, ref, tapAction, longPress),
            )
        }
        ItemType.FOLDER -> {
            val children = remember(all, item.id, appMap) { all.filter { it.container == item.id }.sortedBy { it.rank }.map { it to it.appKey?.let { k -> appMap[k] } } }
            val badge = children.sumOf { (c, _) -> badges[c.packageName] ?: 0 }
            val locked = item.id in s.protectedFolders && !vm.unlockedHidden
            if (item.spanX >= 2 && item.spanY >= 2 && !locked) {
                LargeFolder(children, label, vm.editMode, item.id, onLaunch = { vm.launchItem(it, null) }, onOpen = { vm.openFolder(item.id) },
                    modifier = baseModifier.iconGestures(item.id, vm.editMode, ref, tapAction, longPress))
            } else {
                FolderIcon(
                    children, label, iconSize, badge, vm.editMode, item.id,
                    highlighted = vm.drag.target == DropTarget.MakeFolder(item.id), locked = locked, selected = selected, showLabel = !inDock,
                    onRemove = { vm.removeItems(listOf(item.id)) },
                    modifier = baseModifier.iconGestures(item.id, vm.editMode, ref, tapAction, longPress),
                )
            }
        }
        else -> {
            val highlighted = vm.drag.target == DropTarget.MakeFolder(item.id) || vm.drag.target == DropTarget.Stack(item.id)
            Box(
                baseModifier.padding(6.dp).jiggle(vm.editMode, item.id)
                    .then(if (highlighted) Modifier.border(2.dp, Color.White, RoundedCornerShape(24.dp)) else Modifier),
            ) {
                HomeWidget(vm, item, all, cellW, cellH, ref, longPress)
                if (vm.editMode && vm.resizeTarget == item.id) ResizeHandles(vm, item, cellW, cellH)
            }
        }
    }
}

/** Drag the corner handle to resize a widget; spans snap to the grid. */
@Composable
fun ResizeHandles(vm: LauncherViewModel, item: ItemEntity, cellW: Dp, cellH: Dp) {
    val density = LocalDensity.current
    var dx by remember { mutableFloatStateOf(0f) }
    var dy by remember { mutableFloatStateOf(0f) }
    val cw = with(density) { cellW.toPx() }
    val ch = with(density) { cellH.toPx() }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().border(2.dp, Color(0xFFFFD60A), RoundedCornerShape(22.dp)))
        Box(
            Modifier.align(Alignment.BottomEnd).offset(8.dp, 8.dp).size(30.dp).clip(CircleShape).background(Color(0xFFFFD60A))
                .pointerInput(item.id) {
                    detectDragGestures(
                        onDragEnd = {
                            val nw = (item.spanX + Math.round(dx / cw)).coerceIn(1, vm.g.layout.cols)
                            val nh = (item.spanY + Math.round(dy / ch)).coerceIn(1, vm.g.layout.rows)
                            dx = 0f; dy = 0f
                            if (nw != item.spanX || nh != item.spanY) vm.resizeItem(item.id, nw, nh)
                        },
                        onDragCancel = { dx = 0f; dy = 0f },
                    ) { change, amount -> change.consume(); dx += amount.x; dy += amount.y }
                },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.AutoAwesomeMosaic, "Resize", tint = Color.Black, modifier = Modifier.size(16.dp)) }
        val nw = (item.spanX + Math.round(dx / cw)).coerceIn(1, vm.g.layout.cols)
        val nh = (item.spanY + Math.round(dy / ch)).coerceIn(1, vm.g.layout.rows)
        if (dx != 0f || dy != 0f) Text("$nw × $nh", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp)).padding(6.dp))
    }
}

@Composable
fun PageIndicatorOrSearch(vm: LauncherViewModel, s: LauncherSettings, state: PagerState, n: Int, infinite: Boolean) {
    val t = LocalLauncherTheme.current
    val scrolling = state.isScrollInProgress
    val current = if (n == 0) 0 else state.currentPage % n
    Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
        val showPill = s.searchBarStyle != SearchBarStyle.NONE && !scrolling && !vm.editMode
        if (showPill) {
            if (s.searchBarStyle == SearchBarStyle.PILL) {
                GlassSurface(Modifier.pressable(label = "Search") { vm.overlay = Overlay.Spotlight }, shape = RoundedCornerShape(50)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = t.text, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Search", color = t.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            } else {
                GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(38.dp).pressable(label = "Search") { vm.overlay = Overlay.Spotlight }, shape = RoundedCornerShape(50)) {
                    Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = t.secondaryText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Search apps, contacts, web…", color = t.secondaryText, fontSize = 14.sp)
                    }
                }
            }
        } else if (s.pageIndicator != PageIndicatorStyle.NONE && n > 1) {
            when (s.pageIndicator) {
                PageIndicatorStyle.NUMBERS -> Text("${current + 1} / $n", color = t.text, fontSize = 12.sp)
                PageIndicatorStyle.LINE -> Box(Modifier.width(80.dp).height(3.dp).background(t.text.copy(alpha = 0.25f), CircleShape)) {
                    Box(Modifier.width(80.dp / n).height(3.dp).offset(x = 80.dp / n * current).background(t.text, CircleShape))
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(n) { i ->
                        val sel = i == current
                        Box(Modifier.size(if (sel) 7.dp else 6.dp).clip(if (t.dotMatrix) RoundedCornerShape(1.dp) else CircleShape).background(t.text.copy(alpha = if (sel) 1f else 0.4f)))
                    }
                }
            }
        }
    }
}

@Composable
fun Dock(vm: LauncherViewModel, s: LauncherSettings, items: List<ItemEntity>, appMap: Map<String, AppInfo>, badges: Map<String, Int>) {
    val t = LocalLauncherTheme.current
    val dockItems = items.filter { it.container == Containers.DOCK }.sortedBy { it.rank }
        .filter { it.type != ItemType.APP || appMap[it.appKey]?.hidden != true }
    val profile = vm.profiles.collectAsState().value.firstOrNull { it.id == s.activeProfileId }
    val profileDock = profile?.dockKeys?.split(',')?.mapNotNull { appMap[it.trim()] }.orEmpty()
    val suggestions = if (s.dockSuggestions) appMap.values.filter { a -> !a.hidden && dockItems.none { it.appKey == a.key } && a.launchCount > 0 }
        .sortedByDescending { it.lastLaunched }.take(2) else emptyList()
    val dockH = (86 * s.dockHeight).dp
    val shape = RoundedCornerShape(s.dockCorner.dp)
    val tint = when (s.dockStyle) {
        SurfaceStyle.GLASS -> t.glassTint.copy(alpha = t.glassTint.alpha * s.dockOpacity)
        SurfaceStyle.TRANSPARENT -> Color.Transparent
        SurfaceStyle.SOLID -> Color(s.dockColor).copy(alpha = s.dockOpacity)
    }
    val pad = if (s.dockFloating) 12.dp else 0.dp
    Box(
        Modifier.fillMaxWidth().padding(start = pad, end = pad, bottom = if (s.dockFloating) 8.dp else 0.dp)
            .onGloballyPositioned { vm.drag.dockRect = it.boundsInRoot() },
    ) {
        val inner: @Composable () -> Unit = {
            val iconSize = (58 * s.iconScale * s.dockHeight).coerceIn(36f, 78f).dp
            val tgt = vm.drag.target
            val dropIndex = (tgt as? DropTarget.Dock)?.index
            Row(
                Modifier.fillMaxWidth().height(dockH).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (profileDock.isNotEmpty()) {
                    profileDock.forEach { a ->
                        Box(Modifier.size(iconSize).pressable(label = a.label) { vm.launch(a) }) { AppIconImage(a, iconSize) }
                    }
                } else {
                    val visible = dockItems.filter { it.id !in vm.drag.draggedIds }
                    visible.forEachIndexed { i, item ->
                        if (dropIndex == i) Spacer(Modifier.width(iconSize))
                        Box(Modifier.size(iconSize + 8.dp)) {
                            HomeItemView(vm, s, item, items, appMap, badges, iconSize, iconSize, iconSize, inDock = true)
                        }
                    }
                    if (dropIndex != null && dropIndex >= visible.size) Spacer(Modifier.width(iconSize))
                    if (visible.isEmpty() && dropIndex == null) Text(if (vm.editMode) "Drag apps here" else "", color = t.secondaryText, fontSize = 13.sp)
                }
                if (suggestions.isNotEmpty()) {
                    Box(Modifier.width(1.dp).height(iconSize * 0.7f).background(t.text.copy(alpha = 0.25f)))
                    suggestions.forEach { a -> Box(Modifier.size(iconSize).pressable(label = a.label) { vm.launch(a) }) { AppIconImage(a, iconSize) } }
                }
            }
        }
        if (s.dockStyle == SurfaceStyle.TRANSPARENT) inner()
        else GlassSurface(Modifier.fillMaxWidth(), shape = if (s.dockFloating) shape else RoundedCornerShape(topStart = s.dockCorner.dp, topEnd = s.dockCorner.dp), tint = tint, elevation = 12.dp) { inner() }
    }
}

@Composable
fun EditTopBar(vm: LauncherViewModel, s: LauncherSettings) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassIconButton(Icons.Rounded.Add, "Add widget", size = 40.dp) { vm.overlay = Overlay.WidgetGallery }
        Spacer(Modifier.width(8.dp))
        GlassIconButton(Icons.Rounded.SelectAll, "Select apps", size = 40.dp, tint = if (vm.selectMode) Color(0xFF0A84FF) else null) {
            vm.selectMode = !vm.selectMode; vm.selection.clear()
        }
        Spacer(Modifier.width(8.dp))
        GlassIconButton(Icons.AutoMirrored.Rounded.Undo, "Undo", size = 40.dp) { vm.undo() }
        Spacer(Modifier.weight(1f))
        GlassButton("Done") { vm.exitEditMode() }
    }
}

@Composable
fun EditBottomBar(vm: LauncherViewModel, s: LauncherSettings) {
    LazyRow(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    ) {
        item { GlassButton("Pages", icon = Icons.Rounded.ViewCarousel) { vm.overlay = Overlay.PageManager } }
        item { GlassButton("Wallpaper", icon = Icons.Rounded.Wallpaper) { vm.host?.openSettings("wallpaper") } }
        item { GlassButton("Customize", icon = Icons.Rounded.Palette) { vm.overlay = Overlay.QuickCustomize } }
        item { GlassButton("Grid", icon = Icons.Rounded.GridView) { vm.host?.openSettings("home") } }
        item { GlassButton("Organize", icon = Icons.Rounded.AutoAwesomeMosaic) { vm.organizePages() } }
        item { GlassButton("Lock layout", icon = Icons.Rounded.Lock) { vm.updateSettings { it.copy(layoutLocked = true) }; vm.exitEditMode() } }
    }
}

@Composable
fun SelectionBar(vm: LauncherViewModel) {
    val t = LocalLauncherTheme.current
    val n = vm.selection.size
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (n == 0) "Tap apps to select" else "$n selected", color = t.text, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)) {
            item { GlassButton("Folder", icon = Icons.Rounded.CreateNewFolder) { vm.createFolderFromSelection() } }
            item { GlassButton("Move", icon = Icons.Rounded.DriveFileMove) { if (n > 0) vm.overlay = Overlay.MoveToPage(vm.selection.toList()) } }
            item { GlassButton("Remove", icon = Icons.Rounded.Delete) { vm.removeItems(vm.selection.toList()) } }
            item {
                GlassButton("Hide", icon = Icons.Rounded.VisibilityOff) {
                    val keys = vm.selection.mapNotNull { id -> vm.items.value.firstOrNull { it.id == id }?.appKey }
                    vm.hideApps(keys); vm.selection.clear()
                }
            }
            item {
                GlassButton("Uninstall", icon = Icons.Rounded.Delete) {
                    vm.selection.mapNotNull { id -> vm.items.value.firstOrNull { it.id == id }?.let { vm.appFor(it) } }.forEach { vm.uninstall(it) }
                }
            }
        }
    }
}

/** The item following the finger while dragging. */
@Composable
fun DragLayer(vm: LauncherViewModel) {
    val src = vm.drag.active ?: return
    val s = LocalSettings.current
    val density = LocalDensity.current
    val pos = vm.drag.pointer - vm.drag.grabOffset
    val appMap by vm.appMap.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val sizeDp = with(density) { vm.drag.dragSizePx.toDp() }.coerceAtLeast(48.dp)
    Box(
        Modifier.offset { IntOffset(pos.x.toInt(), pos.y.toInt()) }
            .graphicsLayer { scaleX = 1.1f; scaleY = 1.1f; shadowElevation = 24f; alpha = 0.95f },
    ) {
        when (src) {
            is DragSource.NewApp -> AppIconImage(src.app, 60.dp)
            is DragSource.Item -> {
                val it = src.item
                when (it.type) {
                    ItemType.APP, ItemType.SHORTCUT -> {
                        val app = appMap[it.appKey]
                        val icon = iconSizeFor(with(density) { vm.drag.cellW.toDp() }, with(density) { vm.drag.cellH.toDp() }, s)
                        Box(Modifier.size(sizeDp), contentAlignment = Alignment.TopCenter) { if (app != null) AppIconImage(app, icon) }
                        if (src.extraIds.isNotEmpty()) com.ultimate.launcher.ui.common.Badge(src.extraIds.size + 1, Modifier.offset(sizeDp - 14.dp, (-6).dp))
                    }
                    ItemType.FOLDER -> {
                        val children = items.filter { c -> c.container == it.id }.sortedBy { c -> c.rank }.map { c -> c to appMap[c.appKey] }
                        val icon = iconSizeFor(with(density) { vm.drag.cellW.toDp() }, with(density) { vm.drag.cellH.toDp() }, s)
                        Box(Modifier.size(sizeDp), contentAlignment = Alignment.TopCenter) { FolderIcon(children, "", icon, 0, false, it.id, false, false, null, showLabel = false) }
                    }
                    else -> {
                        val w = with(density) { (vm.drag.cellW * it.spanX).toDp() }
                        val h = with(density) { (vm.drag.cellH * it.spanY).toDp() }
                        GlassSurface(Modifier.size(w, h).padding(6.dp)) { Text(vm.labelFor(it).ifBlank { "Widget" }, color = Color.White, modifier = Modifier.align(Alignment.Center)) }
                    }
                }
            }
        }
    }
}

