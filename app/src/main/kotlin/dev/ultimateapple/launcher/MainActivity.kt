package dev.ultimateapple.launcher

import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val Ink = Color(0xFFF6F7FB)
private val Muted = Color(0xFFB8BECD)
private val Accent = Color(0xFFB8D1FF)
private val Glass = Color(0x1FFFFFFF)
private val BackgroundTop = Color(0xFF151B2A)
private val BackgroundBottom = Color(0xFF07090F)

class MainActivity : ComponentActivity() {
    private lateinit var appSource: InstalledAppSource
    private lateinit var repository: LauncherRepository
    private val installedApps = mutableStateListOf<LauncherApp>()
    private var isDefaultHome by mutableStateOf(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val roleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshHomeRole()
    }

    private val appChanges = object : android.content.pm.LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: android.os.UserHandle) = refreshApps()
        override fun onPackageAdded(packageName: String, user: android.os.UserHandle) = refreshApps()
        override fun onPackageChanged(packageName: String, user: android.os.UserHandle) = refreshApps()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: android.os.UserHandle, replacing: Boolean) = refreshApps()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: android.os.UserHandle, replacing: Boolean) = refreshApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        appSource = InstalledAppSource(this)
        repository = LauncherRepository(this)
        refreshApps()
        refreshHomeRole()
        getSystemService(android.content.pm.LauncherApps::class.java).registerCallback(appChanges, mainHandler)
        setContent {
            MaterialTheme {
                LauncherRoot(
                    apps = installedApps,
                    repository = repository,
                    isDefaultHome = isDefaultHome,
                    onRequestHome = ::requestHomeRole,
                    onLaunch = appSource::launch,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHomeRole()
    }

    override fun onDestroy() {
        getSystemService(android.content.pm.LauncherApps::class.java).unregisterCallback(appChanges)
        super.onDestroy()
    }

    private fun refreshApps() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { appSource.load() }
            installedApps.clear()
            installedApps.addAll(result)
            repository.syncInstalledApps(result)
        }
    }

    private fun refreshHomeRole() {
        val roles = getSystemService(RoleManager::class.java)
        isDefaultHome = roles?.isRoleAvailable(RoleManager.ROLE_HOME) == true && roles.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private fun requestHomeRole() {
        val roles = getSystemService(RoleManager::class.java)
        if (roles?.isRoleAvailable(RoleManager.ROLE_HOME) == true) {
            roleRequest.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else {
            roleRequest.launch(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherRoot(
    apps: List<LauncherApp>,
    repository: LauncherRepository,
    isDefaultHome: Boolean,
    onRequestHome: () -> Unit,
    onLaunch: (LauncherApp) -> Unit,
) {
    val placements by repository.placements.collectAsState(initial = emptyList())
    val preferences by repository.preferences.collectAsState(initial = LauncherPreferences())
    val scope = rememberCoroutineScope()
    var showDrawer by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val appById = remember(apps) { apps.associateBy { it.id } }
    val dock = placements.filter { it.inDock }.sortedBy { it.ordinal }.mapNotNull { appById[it.componentId] }.take(8)
    val home = placements.filterNot { it.inDock }.sortedBy { it.ordinal }.mapNotNull { appById[it.componentId] }
    var pageColumns by remember { mutableIntStateOf(4) }

    LaunchedEffect(preferences.columns) { pageColumns = preferences.columns.coerceIn(3, 6) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BackgroundTop, Color(0xFF0D121D), BackgroundBottom)))) {
        val compact = maxHeight < 560.dp
        val rows = if (compact) 2 else 5
        val pageCapacity = pageColumns * rows
        val pageCount = (home.size + pageCapacity - 1).div(pageCapacity).coerceAtLeast(1)
        val pager = rememberPagerState(pageCount = { pageCount })
        LaunchedEffect(pageCount) { if (pager.currentPage >= pageCount) pager.scrollToPage(pageCount - 1) }
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0x345D83C3), Color.Transparent), center = Offset(900f, 160f), radius = 980f)))
        AnimatedContent(
            targetState = showDrawer,
            transitionSpec = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) },
            label = "launcher_surface",
        ) { drawer ->
            if (drawer) {
                AppDrawer(apps = apps, onBack = { showDrawer = false }, onLaunch = onLaunch)
            } else {
                HomeSurface(
                    apps = apps,
                    home = home,
                    dock = dock,
                    placements = placements,
                    columns = pageColumns,
                    rows = rows,
                    compact = compact,
                    labels = preferences.showLabels,
                    pageState = pager,
                    pageCount = pageCount,
                    editing = editing,
                    isDefaultHome = isDefaultHome,
                    onToggleEdit = { editing = !editing },
                    onToggleDock = { id -> scope.launch { repository.toggleDock(id) } },
                    onMove = { id, index -> scope.launch { repository.moveToHome(id, index) } },
                    onRequestHome = onRequestHome,
                    onOpenDrawer = { showDrawer = true },
                    onLaunch = onLaunch,
                    onGridChange = {
                        val next = if (pageColumns >= 6) 3 else pageColumns + 1
                        pageColumns = next
                        scope.launch { repository.setGridColumns(next) }
                    },
                    onLabelsChange = { scope.launch { repository.setShowLabels(!preferences.showLabels) } },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeSurface(
    apps: List<LauncherApp>,
    home: List<LauncherApp>,
    dock: List<LauncherApp>,
    placements: List<AppPlacement>,
    columns: Int,
    rows: Int,
    compact: Boolean,
    labels: Boolean,
    pageState: androidx.compose.foundation.pager.PagerState,
    pageCount: Int,
    editing: Boolean,
    isDefaultHome: Boolean,
    onToggleEdit: () -> Unit,
    onToggleDock: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onRequestHome: () -> Unit,
    onOpenDrawer: () -> Unit,
    onLaunch: (LauncherApp) -> Unit,
    onGridChange: () -> Unit,
    onLabelsChange: () -> Unit,
) {
    val today = remember { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date()) }
    Column(
        modifier = Modifier.fillMaxSize()
            .padding(WindowInsets.statusBars.asPaddingValues())
            .padding(WindowInsets.navigationBars.asPaddingValues())
            .padding(horizontal = 22.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(today.uppercase(Locale.getDefault()), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(if (compact) 3.dp else 8.dp))
                Text(
                    if (compact) "Your space" else "Make space\nfor what matters.",
                    color = Ink,
                    fontSize = if (compact) 22.sp else 30.sp,
                    lineHeight = if (compact) 26.sp else 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.7).sp,
                )
            }
            IconButton(
                onClick = onToggleEdit,
                modifier = Modifier.size(48.dp).clip(CircleShape).background(Glass).border(1.dp, Color.White.copy(alpha = .13f), CircleShape),
            ) {
                LauncherGlyph(Glyph.Tune, contentDescription = if (editing) "Finish editing" else "Edit home screen", tint = if (editing) Accent else Ink, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.height(if (compact) 8.dp else 18.dp))

        if (!isDefaultHome) {
            if (compact) {
                SmallAction("Set as Home", onRequestHome)
            } else GlassPanel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Make this your Home", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Use your apps from one calm, custom space.", color = Muted, fontSize = 12.sp)
                    }
                    Button(onClick = onRequestHome, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF101828)), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                        Text("Set up", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(if (compact) 6.dp else 14.dp))
        }

        if (editing) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text("Edit home", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    SmallAction("${columns} × $rows", onGridChange)
                    SmallAction(if (labels) "Labels on" else "Labels off", onLabelsChange)
                }
            }
            Spacer(Modifier.height(12.dp))
        } else if (!compact) {
            SearchPill(onClick = onOpenDrawer)
            Spacer(Modifier.height(13.dp))
        }

        HorizontalPager(
            state = pageState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            pageSpacing = 8.dp,
            beyondViewportPageCount = 1,
        ) { page ->
            val pageApps = home.drop(page * columns * rows).take(columns * rows)
            HomeGrid(
                apps = pageApps,
                columns = columns,
                rows = rows,
                labels = labels,
                editing = editing,
                page = page,
                onAppClick = { app -> if (editing) onToggleDock(app.id) else onLaunch(app) },
                onMove = onMove,
            )
        }

        if (pageCount > 1) {
            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = if (compact) 3.dp else 8.dp, bottom = if (compact) 4.dp else 8.dp)) {
                repeat(pageCount) { page ->
                    Box(Modifier.padding(horizontal = 3.dp).size(if (pageState.currentPage == page) 7.dp else 5.dp).clip(CircleShape).background(if (pageState.currentPage == page) Accent else Color.White.copy(alpha = .35f)))
                }
            }
        } else {
            Spacer(Modifier.height(if (compact) 5.dp else 15.dp))
        }

        DockSurface(
            apps = dock,
            editing = editing,
            compact = compact,
            onClick = { app -> if (editing) onToggleDock(app.id) else onLaunch(app) },
        )
        Spacer(Modifier.height(if (compact) 3.dp else 7.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(if (compact) 34.dp else 44.dp)) {
            Text(if (editing) "Tap an app to move it to or from the dock" else "Swipe between pages", color = Muted.copy(alpha = .8f), fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text("${pageState.currentPage + 1} / $pageCount", color = Muted, fontSize = 11.sp)
            Spacer(Modifier.width(12.dp))
            IconButton(onClick = onOpenDrawer, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = .10f))) {
                LauncherGlyph(Glyph.Apps, contentDescription = "Open app library", tint = Ink)
            }
        }
    }
}

@Composable
private fun HomeGrid(
    apps: List<LauncherApp>,
    columns: Int,
    rows: Int,
    labels: Boolean,
    editing: Boolean,
    page: Int,
    onAppClick: (LauncherApp) -> Unit,
    onMove: (String, Int) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cellWidthPx = with(density) { ((maxWidth - 4.dp) / columns + 5.dp).toPx() }
        val cellHeightPx = with(density) { ((maxHeight - 12.dp - 8.dp * (rows - 1)) / rows + 8.dp).toPx() }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(rows) { row ->
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(columns) { column ->
                        val localIndex = row * columns + column
                        val app = apps.getOrNull(localIndex)
                        if (app == null) {
                            Spacer(Modifier.weight(1f).fillMaxHeight())
                        } else {
                            DragAppCell(
                                app = app,
                                labels = labels,
                                editing = editing,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                iconSize = if (rows < 3) 46.dp else 56.dp,
                                onClick = { onAppClick(app) },
                                onMove = { delta ->
                                    val colStep = (delta.x / cellWidthPx).roundToInt()
                                    val rowStep = (delta.y / cellHeightPx).roundToInt()
                                    val target = (page * columns * rows + localIndex + rowStep * columns + colStep).coerceAtLeast(0)
                                    onMove(app.id, target)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DragAppCell(
    app: LauncherApp,
    labels: Boolean,
    editing: Boolean,
    modifier: Modifier,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onMove: (Offset) -> Unit,
) {
    val view = LocalView.current
    var drag by remember(app.id) { mutableStateOf(Offset.Zero) }
    var isDragging by remember(app.id) { mutableStateOf(false) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .then(if (editing && isDragging) Modifier.background(Color.White.copy(alpha = .12f)) else Modifier)
            .graphicsLayer {
                if (isDragging) {
                    translationX = drag.x
                    translationY = drag.y
                    shadowElevation = 18.dp.toPx()
                }
            }
            .pointerInput(app.id, editing) {
                if (editing) detectDragGesturesAfterLongPress(
                    onDragStart = {
                        drag = Offset.Zero
                        isDragging = true
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    },
                    onDragCancel = { isDragging = false },
                    onDragEnd = {
                        isDragging = false
                        if (drag != Offset.Zero) onMove(drag)
                    },
                    onDrag = { change, amount ->
                        drag += amount
                        change.consume()
                    },
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(app, size = iconSize, modifier = Modifier.shadow(if (isDragging) 14.dp else 5.dp, RoundedCornerShape(17.dp)))
        if (labels) {
            Spacer(Modifier.height(5.dp))
            Text(app.label, color = Ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 13.sp)
        }
    }
}

@Composable
private fun DockSurface(apps: List<LauncherApp>, editing: Boolean, compact: Boolean, onClick: (LauncherApp) -> Unit) {
    GlassPanel(Modifier.fillMaxWidth().height(if (compact) 68.dp else 91.dp)) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            apps.forEach { app ->
                Box(Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)).clickable { onClick(app) }, contentAlignment = Alignment.Center) {
                    AppIcon(app, 54.dp)
                    if (editing) Box(Modifier.align(Alignment.TopEnd).padding(2.dp).size(9.dp).clip(CircleShape).background(Accent))
                }
            }
            if (apps.isEmpty()) Text("Dock is empty", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun AppDrawer(apps: List<LauncherApp>, onBack: () -> Unit, onLaunch: (LauncherApp) -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) { apps.filter { it.label.contains(query.trim(), ignoreCase = true) }.sortedBy { it.label.lowercase() } }
    Column(
        modifier = Modifier.fillMaxSize().padding(WindowInsets.statusBars.asPaddingValues()).padding(WindowInsets.navigationBars.asPaddingValues()).padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.size(46.dp).clip(CircleShape).background(Glass)) {
                LauncherGlyph(Glyph.Back, contentDescription = "Return to home", tint = Ink)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("App Library", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text("${apps.size} apps on this device", color = Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        SearchPill(query = query, onQueryChange = { query = it })
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 86.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.id }) { app ->
                Column(
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { onLaunch(app) }.padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    AppIcon(app, size = 52.dp)
                    Text(app.label, color = Ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun SearchPill(query: String? = null, onQueryChange: ((String) -> Unit)? = null, onClick: (() -> Unit)? = null) {
    GlassPanel(Modifier.fillMaxWidth().height(48.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 15.dp)) {
            LauncherGlyph(Glyph.Search, contentDescription = null, tint = Accent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(10.dp))
            if (onQueryChange != null) {
                BasicTextField(
                    value = query.orEmpty(),
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Ink, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions.Default,
                    decorationBox = { field ->
                        Box {
                            if (query.isNullOrEmpty()) Text("Search apps", color = Muted, fontSize = 14.sp)
                            field()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                Text("Search apps", color = Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("⌘", color = Muted, fontSize = 14.sp)
            }
        }
    }
}

private enum class Glyph { Search, Apps, Tune, Back }

@Composable
private fun LauncherGlyph(
    glyph: Glyph,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = Modifier.size(24.dp).then(modifier).semantics {
            if (contentDescription != null) this.contentDescription = contentDescription
        },
    ) {
        val stroke = 1.8.dp.toPx()
        when (glyph) {
            Glyph.Search -> {
                drawCircle(tint, radius = size.minDimension * .27f, center = Offset(size.width * .4f, size.height * .4f), style = Stroke(stroke))
                drawLine(tint, Offset(size.width * .6f, size.height * .6f), Offset(size.width * .86f, size.height * .86f), stroke)
            }
            Glyph.Apps -> {
                val cell = size.minDimension * .24f
                val gap = size.minDimension * .14f
                listOf(.2f, .56f).forEach { x ->
                    listOf(.2f, .56f).forEach { y ->
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(size.width * x, size.height * y),
                            size = androidx.compose.ui.geometry.Size(cell, cell),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(gap, gap),
                        )
                    }
                }
            }
            Glyph.Tune -> {
                val ys = listOf(.25f, .5f, .75f)
                val knobs = listOf(.38f, .65f, .46f)
                ys.forEachIndexed { index, y ->
                    drawLine(tint.copy(alpha = .8f), Offset(size.width * .16f, size.height * y), Offset(size.width * .84f, size.height * y), stroke)
                    drawCircle(tint, radius = stroke * 1.65f, center = Offset(size.width * knobs[index], size.height * y))
                }
            }
            Glyph.Back -> {
                drawLine(tint, Offset(size.width * .84f, size.height * .5f), Offset(size.width * .2f, size.height * .5f), stroke)
                drawLine(tint, Offset(size.width * .2f, size.height * .5f), Offset(size.width * .48f, size.height * .22f), stroke)
                drawLine(tint, Offset(size.width * .2f, size.height * .5f), Offset(size.width * .48f, size.height * .78f), stroke)
            }
        }
    }
}

@Composable
private fun AppIcon(app: LauncherApp, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val bitmap: Bitmap = remember(app.id, app.icon) { app.icon.toLauncherBitmap() }
    Image(bitmap = bitmap.asImageBitmap(), contentDescription = app.label, modifier = modifier.size(size).clip(RoundedCornerShape(17.dp)))
}

@Composable
private fun GlassPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.border(BorderStroke(1.dp, Color.White.copy(alpha = .13f)), RoundedCornerShape(27.dp)),
        color = Glass,
        shape = RoundedCornerShape(27.dp),
        tonalElevation = 0.dp,
        content = content,
    )
}

@Composable
private fun SmallAction(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick),
        color = Color.White.copy(alpha = .11f),
        shape = CircleShape,
    ) {
        Text(label, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp))
    }
}
