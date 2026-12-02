package com.ultimate.launcher.ui.home

import android.app.Application
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.UserHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ultimate.launcher.core.AppGraph
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.apps.PackageEvent
import com.ultimate.launcher.data.db.Containers
import com.ultimate.launcher.data.db.ItemEntity
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.data.db.NoteEntity
import com.ultimate.launcher.data.db.PageEntity
import com.ultimate.launcher.data.db.ProfileEntity
import com.ultimate.launcher.data.layout.GridEngine
import com.ultimate.launcher.data.layout.GridItem
import com.ultimate.launcher.data.settings.GestureActions
import com.ultimate.launcher.data.settings.LauncherSettings
import com.ultimate.launcher.ui.widgets.WidgetProviderEntry
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Activity-level capabilities the view model needs (results, auth, toasts). */
interface LauncherHost {
    fun startIntent(intent: Intent, bounds: Rect? = null)
    fun requestWidgetBind(appWidgetId: Int, entry: WidgetProviderEntry)
    fun requestWidgetConfigure(appWidgetId: Int)
    fun authenticate(reason: String, onSuccess: () -> Unit)
    fun pickImage(onPicked: (Uri) -> Unit)
    fun toast(message: String)
    fun requestPermissions(perms: Array<String>, onResult: (Boolean) -> Unit)
    fun openSettings(section: String? = null)
    fun openTools(tab: String? = null)
    fun openStandBy()
    fun setWindowBlur(radius: Int)
}

sealed interface Overlay {
    data object None : Overlay
    data object Spotlight : Overlay
    data object Library : Overlay
    data class Folder(val id: Long) : Overlay
    data object ControlCenter : Overlay
    data object Notifications : Overlay
    data object WidgetGallery : Overlay
    data object PageManager : Overlay
    data object Sidebar : Overlay
    data class AppPicker(val folderId: Long?, val forDock: Boolean = false, val forSidebar: Boolean = false) : Overlay
    data class Rename(val itemId: Long?, val appKey: String?, val pageId: Long? = null) : Overlay
    data class IconPicker(val appKey: String) : Overlay
    data class WidgetEditor(val itemId: Long) : Overlay
    data object Profiles : Overlay
    data object QuickCustomize : Overlay
    data class MoveToPage(val ids: List<Long>) : Overlay
    data class FolderChooser(val ids: List<Long>) : Overlay
}

/** Long-press context menu target. */
data class MenuTarget(val item: ItemEntity?, val app: AppInfo?, val anchor: androidx.compose.ui.geometry.Rect, val fromLibrary: Boolean = false)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    val g = AppGraph.get(application)
    var host: LauncherHost? = null

    val settings: StateFlow<LauncherSettings> = g.settings.settings
    val apps: StateFlow<List<AppInfo>> = g.apps.apps
    val pages: StateFlow<List<PageEntity>> = g.layout.pages.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val items: StateFlow<List<ItemEntity>> = g.layout.items.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val profiles: StateFlow<List<ProfileEntity>> = g.db.profileDao().observe().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notes: StateFlow<List<NoteEntity>> = g.db.noteDao().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val appMap: StateFlow<Map<String, AppInfo>> = apps.combine(settings) { list, _ -> list.associateBy { it.key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val layoutReady = combine(pages, g.apps.loaded) { p, l -> p.isNotEmpty() && l }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    var overlay by mutableStateOf<Overlay>(Overlay.None)
    var editMode by mutableStateOf(false)
    var selectMode by mutableStateOf(false)
    val selection = mutableStateListOf<Long>()
    var menu by mutableStateOf<MenuTarget?>(null)
    var menuShortcuts by mutableStateOf<List<ShortcutInfo>>(emptyList())
    var currentPageId by mutableStateOf(0L)
    var requestPageIndex by mutableStateOf<Int?>(null)
    var unlockedHidden by mutableStateOf(false)
    val drag = DragController()
    var resizeTarget by mutableStateOf<Long?>(null)
    var landscapeReadOnly = false
    private var hoverJob: Job? = null
    private var edgeJob: Job? = null
    private var folderLeaveJob: Job? = null
    private var pendingWidget: Pair<Int, WidgetProviderEntry>? = null
    private var pendingWidgetPage: Long? = null

    init {
        viewModelScope.launch {
            // First run: build a default layout once apps are known.
            g.apps.loaded.first { it }
            val s = g.settings.current()
            g.layout.cols = s.gridColumns; g.layout.rows = s.gridRows; g.layout.autoAlign = s.autoAlign; g.layout.dockCapacity = s.dockCapacity
            g.layout.ensureDefaultLayout(apps.value)
        }
        viewModelScope.launch {
            g.apps.events.collect { e ->
                when (e) {
                    is PackageEvent.Removed -> g.layout.removePackage(e.packageName, g.apps.serialFor(e.user))
                    is PackageEvent.Added -> onPackageAdded(e.packageName, e.user)
                    else -> {}
                }
            }
        }
    }

    private suspend fun onPackageAdded(pkg: String, user: UserHandle) {
        if (!settings.value.addNewAppsToHome) return
        g.apps.load()
        val serial = g.apps.serialFor(user)
        apps.value.filter { it.packageName == pkg && it.userSerial == serial }.forEach { app ->
            if (!g.layout.isOnHome(app)) g.layout.addApp(app, null)
        }
    }

    fun updateSettings(t: (LauncherSettings) -> LauncherSettings) = viewModelScope.launch { g.settings.update(t) }

    fun appFor(item: ItemEntity): AppInfo? = item.appKey?.let { appMap.value[it] }

    fun labelFor(item: ItemEntity): String = when (item.type) {
        ItemType.FOLDER -> item.title ?: "Folder"
        ItemType.SHORTCUT -> item.title ?: "Shortcut"
        else -> item.title?.takeIf { it.isNotBlank() } ?: appFor(item)?.label ?: item.packageName ?: ""
    }

    fun haptic() = g.controls.haptic(settings.value.hapticStrength)

    // ------------------------------------------------------------------ launching

    fun launch(app: AppInfo, bounds: Rect? = null) {
        if (editMode) return
        haptic()
        if (!g.apps.launch(app, bounds)) host?.toast("${app.label} is not available")
    }

    fun launchItem(item: ItemEntity, bounds: Rect?) {
        when (item.type) {
            ItemType.APP -> appFor(item)?.let { launch(it, bounds) } ?: host?.toast("App not installed")
            ItemType.SHORTCUT -> {
                val u = g.apps.userForSerial(item.userSerial) ?: return
                if (item.packageName != null && item.shortcutId != null) g.apps.startShortcut(item.packageName, item.shortcutId, u)
            }
            ItemType.FOLDER -> openFolder(item.id)
        }
    }

    fun openFolder(id: Long) {
        val s = settings.value
        if (id in s.protectedFolders && !unlockedHidden) {
            host?.authenticate("Unlock folder") { unlockedHidden = true; overlay = Overlay.Folder(id) }
        } else overlay = Overlay.Folder(id)
    }

    fun closeOverlay() { overlay = Overlay.None }

    // ------------------------------------------------------------------ gestures

    fun runGesture(id: String) {
        val action = settings.value.gesture(id)
        if (action != GestureActions.NONE) haptic()
        runAction(action)
    }

    fun runAction(action: String) {
        val s = settings.value
        when (action.substringBefore(':')) {
            GestureActions.APP_LIBRARY -> if (s.swipeUpForDrawer || action != s.gesture(com.ultimate.launcher.data.settings.Gestures.SWIPE_UP)) overlay = Overlay.Library
            GestureActions.SPOTLIGHT -> overlay = Overlay.Spotlight
            GestureActions.CONTROL_CENTER -> if (s.ccEnabled) overlay = Overlay.ControlCenter
            GestureActions.NOTIFICATION_CENTER -> if (s.ncEnabled) overlay = Overlay.Notifications
            GestureActions.SETTINGS -> host?.openSettings()
            GestureActions.WIDGETS -> overlay = Overlay.WidgetGallery
            GestureActions.EDIT_MODE -> enterEditMode()
            GestureActions.WALLPAPER -> host?.openSettings("wallpaper")
            GestureActions.NEXT_PROFILE -> nextProfile()
            GestureActions.LOCK -> if (!g.controls.lockNow()) { host?.toast("Enable the lock-screen permission first"); host?.startIntent(g.controls.lockAdminIntent()) }
            GestureActions.SYSTEM_SETTINGS -> host?.startIntent(Intent(android.provider.Settings.ACTION_SETTINGS))
            GestureActions.SIDEBAR -> overlay = Overlay.Sidebar
            GestureActions.TOOLS -> host?.openTools()
            GestureActions.STANDBY -> host?.openStandBy()
            GestureActions.TOGGLE_DOCK -> updateSettings { it.copy(dockEnabled = !it.dockEnabled) }
            GestureActions.TOGGLE_LABELS -> updateSettings { it.copy(showLabels = !it.showLabels) }
            GestureActions.OPEN_APP -> appMap.value[action.substringAfter(':')]?.let { launch(it) }
        }
    }

    fun nextProfile() = viewModelScope.launch {
        val list = profiles.value
        if (list.isEmpty()) return@launch
        val cur = settings.value.activeProfileId
        val idx = list.indexOfFirst { it.id == cur }
        val next = list[(idx + 1) % list.size]
        g.automation.activateProfile(next.id)
        host?.toast("Profile: ${next.name}")
    }

    fun activateProfile(id: Long) = viewModelScope.launch { g.automation.activateProfile(id) }

    // ------------------------------------------------------------------ edit mode

    fun enterEditMode() {
        if (settings.value.layoutLocked) { host?.toast("Home Screen layout is locked"); return }
        haptic(); editMode = true; menu = null
    }

    fun exitEditMode() { editMode = false; selectMode = false; selection.clear(); resizeTarget = null; viewModelScope.launch { g.layout.cleanupEmptyPages() } }

    fun toggleSelect(id: Long) { if (id in selection) selection.remove(id) else selection.add(id) }

    fun undo() = viewModelScope.launch { if (!g.layout.undo()) host?.toast("Nothing to undo") }

    // ------------------------------------------------------------------ context menu

    fun showMenu(item: ItemEntity?, app: AppInfo?, anchor: androidx.compose.ui.geometry.Rect, fromLibrary: Boolean = false) {
        haptic()
        menu = MenuTarget(item, app, anchor, fromLibrary)
        menuShortcuts = emptyList()
        val a = app ?: item?.let { appFor(it) }
        if (a != null) viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { menuShortcuts = g.apps.shortcutsFor(a) }
    }

    fun dismissMenu() { menu = null }

    // ------------------------------------------------------------------ drag & drop

    /** Called by an icon after a long press: shows its menu and arms a potential drag. */
    fun arm(source: DragSource, pointerRoot: Offset, itemTopLeftRoot: Offset, sizePx: Float) {
        drag.armed = source
        drag.armedAt = pointerRoot
        drag.pointer = pointerRoot
        drag.grabOffset = pointerRoot - itemTopLeftRoot
        drag.dragSizePx = sizePx
    }

    fun canDrag(): Boolean = !settings.value.layoutLocked && !landscapeReadOnly

    fun beginDrag() {
        val src = drag.armed ?: return
        drag.armed = null
        if (!canDrag()) { host?.toast(if (landscapeReadOnly) "Rotate to portrait to edit the layout" else "Home Screen layout is locked"); return }
        menu = null
        haptic()
        val effective = if (src is DragSource.Item && selectMode && src.item.id in selection) src.copy(extraIds = selection.filter { it != src.item.id }) else src
        drag.active = effective
        if (!editMode) editMode = true
        when (overlay) {
            is Overlay.Library, Overlay.Spotlight, Overlay.Sidebar -> overlay = Overlay.None
            else -> {}
        }
    }

    fun onDragMove(pointer: Offset) {
        drag.pointer = pointer
        val src = drag.active ?: return
        val dragged = (src as? DragSource.Item)?.item
        // Folder overlay region
        val ov = overlay
        if (ov is Overlay.Folder) {
            if (drag.folderRect.contains(pointer)) {
                folderLeaveJob?.cancel(); folderLeaveJob = null
                val col = ((pointer.x - drag.folderRect.left) / drag.folderCellW).toInt().coerceIn(0, drag.folderCols - 1)
                val row = ((pointer.y - drag.folderRect.top) / drag.folderCellH).toInt().coerceAtLeast(0)
                drag.target = DropTarget.InFolder(ov.id, row * drag.folderCols + col)
                return
            } else if (folderLeaveJob == null) {
                folderLeaveJob = viewModelScope.launch { delay(250); overlay = Overlay.None; folderLeaveJob = null }
                drag.target = DropTarget.None
                return
            } else return
        }
        // Edge page flipping
        val edgeZone = drag.screenWidth * 0.06f
        val newEdge = when { pointer.x < edgeZone -> -1; pointer.x > drag.screenWidth - edgeZone -> 1; else -> 0 }
        if (newEdge != drag.edge) {
            drag.edge = newEdge
            edgeJob?.cancel()
            if (newEdge != 0) edgeJob = viewModelScope.launch {
                while (true) { delay(650); flipPage(newEdge) }
            }
        }
        // Dock
        val s = settings.value
        if (s.dockEnabled && drag.dockRect.contains(pointer) && (dragged == null || dragged.spanX == 1 && dragged.spanY == 1)) {
            val count = items.value.count { it.container == Containers.DOCK && it.id != dragged?.id }
            val slotW = drag.dockRect.width / (count + 1).coerceAtLeast(1)
            drag.target = DropTarget.Dock(((pointer.x - drag.dockRect.left) / slotW).toInt().coerceIn(0, count))
            drag.preview = emptyMap()
            return
        }
        // Grid
        if (!drag.gridRect.contains(pointer)) { drag.target = DropTarget.None; return }
        val w = dragged?.spanX ?: 1
        val h = dragged?.spanY ?: 1
        val ref = if (w > 1 || h > 1) pointer - drag.grabOffset + Offset(drag.cellW / 2, drag.cellH / 2) else pointer
        val cx = ((ref.x - drag.gridRect.left) / drag.cellW).toInt().coerceIn(0, g.layout.cols - w)
        val cy = ((ref.y - drag.gridRect.top) / drag.cellH).toInt().coerceIn(0, g.layout.rows - h)
        val pageId = currentPageId
        val pageItems = items.value.filter { it.container == Containers.DESKTOP && it.pageId == pageId && it.id !in drag.draggedIds }
        val under = pageItems.firstOrNull { GridItem(it.id, it.cellX, it.cellY, it.spanX, it.spanY).contains(cx, cy) }
        if (under != null && w == 1 && h == 1 && (under.type == ItemType.APP || under.type == ItemType.FOLDER || under.type == ItemType.SHORTCUT) &&
            (dragged == null || dragged.type == ItemType.APP || dragged.type == ItemType.SHORTCUT)
        ) {
            // Centre region of the cell → folder; outer region → reflow.
            val cellLeft = drag.gridRect.left + under.cellX * drag.cellW
            val cellTop = drag.gridRect.top + under.cellY * drag.cellH
            val fx = (pointer.x - cellLeft) / drag.cellW
            val fy = (pointer.y - cellTop) / drag.cellH
            if (fx in 0.2f..0.8f && fy in 0.1f..0.75f) {
                if (drag.target != DropTarget.MakeFolder(under.id)) { drag.target = DropTarget.MakeFolder(under.id); drag.preview = emptyMap(); haptic() }
                return
            }
        }
        if (under != null && dragged != null && (dragged.type == ItemType.CUSTOM_WIDGET || dragged.type == ItemType.APP_WIDGET) &&
            (under.type == ItemType.CUSTOM_WIDGET || under.type == ItemType.APP_WIDGET || under.type == ItemType.STACK) &&
            under.spanX == dragged.spanX && under.spanY == dragged.spanY && under.cellX == cx && under.cellY == cy
        ) {
            drag.target = DropTarget.Stack(under.id); drag.preview = emptyMap(); return
        }
        val newTarget = DropTarget.Cell(pageId, cx, cy)
        if (drag.target != newTarget) {
            drag.target = newTarget
            hoverJob?.cancel()
            val movingId = dragged?.id ?: -1L
            hoverJob = viewModelScope.launch {
                delay(90)
                drag.preview = g.layout.previewPlacement(pageId, movingId, cx, cy, w, h)
            }
        }
    }

    var pageCount = 1
    private fun flipPage(dir: Int) {
        val visible = visiblePages()
        val idx = visible.indexOfFirst { it.id == currentPageId }
        val next = idx + dir
        if (next in visible.indices) requestPageIndex = next
        else if (next == visible.size && drag.active != null) {
            viewModelScope.launch { g.layout.addPage(); delay(120); requestPageIndex = next }
        }
    }

    fun onDrop() {
        edgeJob?.cancel(); hoverJob?.cancel(); folderLeaveJob?.cancel(); folderLeaveJob = null
        val src = drag.active
        val target = drag.target
        drag.reset()
        if (src == null) return
        viewModelScope.launch {
            val L = g.layout
            when (target) {
                is DropTarget.Cell -> when (src) {
                    is DragSource.Item -> if (src.extraIds.isEmpty()) L.moveToDesktop(src.item.id, target.pageId, target.x, target.y)
                    else L.moveManyToDesktop(listOf(src.item.id) + src.extraIds, target.pageId, target.x, target.y)
                    is DragSource.NewApp -> L.addAppAt(src.app, target.pageId, target.x, target.y)
                }
                is DropTarget.Dock -> {
                    val ok = when (src) {
                        is DragSource.Item -> L.moveToDock(src.item.id, target.index)
                        is DragSource.NewApp -> L.addAppToDock(src.app, target.index)
                    }
                    if (!ok) host?.toast("The dock is full (${settings.value.dockCapacity} apps)")
                }
                is DropTarget.MakeFolder -> {
                    val targetItem = items.value.firstOrNull { it.id == target.targetId } ?: return@launch
                    if (targetItem.type == ItemType.FOLDER) when (src) {
                        is DragSource.Item -> (listOf(src.item.id) + src.extraIds).forEach { L.addToFolder(targetItem.id, it) }
                        is DragSource.NewApp -> L.addAppsToFolder(targetItem.id, listOf(src.app))
                    } else {
                        val name = autoFolderName(listOfNotNull(appFor(targetItem), (src as? DragSource.Item)?.item?.let { appFor(it) } ?: (src as? DragSource.NewApp)?.app))
                        val fid = when (src) {
                            is DragSource.Item -> L.createFolder(targetItem.id, src.item.id, null, name).also { f -> src.extraIds.forEach { L.addToFolder(f, it) } }
                            is DragSource.NewApp -> L.createFolder(targetItem.id, null, src.app, name)
                        }
                        if (fid > 0) haptic()
                    }
                }
                is DropTarget.Stack -> if (src is DragSource.Item) L.stackWidgets(target.targetId, src.item.id)
                is DropTarget.InFolder -> if (src is DragSource.Item && src.item.container == target.folderId) L.reorderInFolder(target.folderId, src.item.id, target.index)
                else if (src is DragSource.Item) L.addToFolder(target.folderId, src.item.id)
                else if (src is DragSource.NewApp) L.addAppsToFolder(target.folderId, listOf(src.app))
                DropTarget.None -> {}
            }
            selection.clear()
        }
    }

    fun cancelDrag() { edgeJob?.cancel(); hoverJob?.cancel(); drag.reset() }

    fun autoFolderName(list: List<AppInfo>): String {
        if (!settings.value.folderAutoName) return "Folder"
        val cats = list.map { it.category }.distinct()
        return if (cats.size == 1) cats[0].title.substringBefore(" &") else "Folder"
    }

    fun visiblePages(): List<PageEntity> {
        val s = settings.value
        val profile = profiles.value.firstOrNull { it.id == s.activeProfileId }
        val allowed = profile?.pageIds?.split(',')?.mapNotNull { it.trim().toLongOrNull() }?.toSet().orEmpty()
        return pages.value.filter { !it.hidden && (allowed.isEmpty() || it.id in allowed) }.sortedBy { it.position }
    }

    // ------------------------------------------------------------------ item actions

    fun removeItems(ids: List<Long>) = viewModelScope.launch {
        val widgetIds = g.layout.widgetIdsOf(ids)
        g.layout.removeItems(ids)
        widgetIds.forEach { g.widgets.deleteId(it) }
        selection.removeAll(ids.toSet())
    }

    fun hideApps(keys: List<String>, hidden: Boolean = true) = viewModelScope.launch {
        g.apps.setHidden(keys, hidden)
        host?.toast(if (hidden) "Hidden from the launcher (still available in Android Settings)" else "App unhidden")
    }

    fun uninstall(app: AppInfo) {
        val i = Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.packageName)).putExtra(Intent.EXTRA_USER, app.user)
        host?.startIntent(i)
    }

    fun addToHome(app: AppInfo) = viewModelScope.launch { g.layout.addApp(app, currentPageId); host?.toast("Added to Home Screen") }

    fun pinToDock(app: AppInfo) = viewModelScope.launch { if (!g.layout.addAppToDock(app)) host?.toast("The dock is full") }

    fun moveItemToDock(item: ItemEntity) = viewModelScope.launch { if (!g.layout.moveToDock(item.id, Int.MAX_VALUE)) host?.toast("The dock is full") }

    fun renameItem(itemId: Long?, appKey: String?, newName: String) = viewModelScope.launch {
        if (itemId != null) {
            val it = items.value.firstOrNull { e -> e.id == itemId } ?: return@launch
            if (it.type == ItemType.APP) g.apps.updateMeta(it.appKey ?: return@launch) { m -> m.copy(customLabel = newName.ifBlank { null }) }
            else g.layout.updateItem(it.copy(title = newName))
        } else if (appKey != null) g.apps.updateMeta(appKey) { m -> m.copy(customLabel = newName.ifBlank { null }) }
    }

    fun renamePage(pageId: Long, name: String) = viewModelScope.launch { g.layout.renamePage(pageId, name) }

    fun setCustomIcon(appKey: String, spec: String?) = viewModelScope.launch {
        g.apps.updateMeta(appKey) { it.copy(customIcon = spec) }
        g.icons.clear()
    }

    fun shareApp(app: AppInfo) {
        val text = "${app.label}\nhttps://play.google.com/store/apps/details?id=${app.packageName}"
        host?.startIntent(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share app"))
    }

    fun openSplit(app: AppInfo) {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component).addFlags(g.controls.splitScreenIntentFlags())
        host?.startIntent(i)
        host?.toast("Split screen depends on your device; it opens next to the current app when supported")
    }

    fun openFloating(app: AppInfo) {
        if (!g.controls.supportsFreeform()) { host?.toast("Floating windows are not supported on this device"); return }
        val dm = getApplication<Application>().resources.displayMetrics
        val b = Rect(dm.widthPixels / 8, dm.heightPixels / 5, dm.widthPixels * 7 / 8, dm.heightPixels * 3 / 5)
        runCatching {
            getApplication<Application>().startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                g.controls.freeformOptions(b),
            )
        }
    }

    fun createFolderFromSelection() = viewModelScope.launch {
        val ids = selection.toList()
        if (ids.size < 2) { host?.toast("Select at least two apps"); return@launch }
        val name = autoFolderName(ids.mapNotNull { id -> items.value.firstOrNull { it.id == id }?.let { appFor(it) } })
        g.layout.createFolderFromItems(ids, name)
        selection.clear()
    }

    fun moveSelectionToPage(pageId: Long) = viewModelScope.launch { g.layout.moveToPage(selection.toList(), pageId); selection.clear() }

    fun addAppsToFolder(folderId: Long, list: List<AppInfo>) = viewModelScope.launch { g.layout.addAppsToFolder(folderId, list) }

    fun addAppsToHome(list: List<AppInfo>) = viewModelScope.launch { list.forEach { g.layout.addApp(it, currentPageId) } }

    fun removeFromFolder(child: ItemEntity) = viewModelScope.launch {
        val (pid, _) = currentPageId to 0
        g.layout.moveToPage(listOf(child.id), pid)
    }

    // ------------------------------------------------------------------ widgets

    fun addCustomWidget(kind: String, w: Int, h: Int, config: String? = null) = viewModelScope.launch {
        g.layout.addWidget(ItemEntity(type = ItemType.CUSTOM_WIDGET, container = Containers.DESKTOP, spanX = w, spanY = h, widgetKind = kind, config = config), currentPageId)
        overlay = Overlay.None
    }

    fun addSmartStack() = viewModelScope.launch {
        g.layout.addSmartStack(currentPageId, listOf("AT_A_GLANCE", "CALENDAR", "BATTERY", "WEATHER", "NOTES"))
        overlay = Overlay.None
    }

    fun beginAddAppWidget(entry: WidgetProviderEntry) {
        val id = g.widgets.allocateId()
        pendingWidget = id to entry
        pendingWidgetPage = currentPageId
        overlay = Overlay.None
        if (g.widgets.bind(id, entry)) onWidgetBound(true) else host?.requestWidgetBind(id, entry)
    }

    fun onWidgetBound(ok: Boolean) {
        val (id, entry) = pendingWidget ?: return
        if (!ok) { g.widgets.deleteId(id); pendingWidget = null; return }
        if (g.widgets.needsConfigure(entry.info)) host?.requestWidgetConfigure(id) else onWidgetConfigured(true)
    }

    fun onWidgetConfigured(ok: Boolean) {
        val (id, entry) = pendingWidget ?: return
        pendingWidget = null
        if (!ok) { g.widgets.deleteId(id); return }
        val dm = getApplication<Application>().resources.displayMetrics
        val (sx, sy) = g.widgets.defaultSpans(entry.info, drag.cellW / dm.density, drag.cellH / dm.density, dm.density, g.layout.cols, g.layout.rows)
        viewModelScope.launch {
            g.layout.addWidget(
                ItemEntity(type = ItemType.APP_WIDGET, container = Containers.DESKTOP, spanX = sx, spanY = sy, appWidgetId = id, widgetProvider = entry.info.provider.flattenToString()),
                pendingWidgetPage,
            )
        }
    }

    fun resizeItem(id: Long, w: Int, h: Int) = viewModelScope.launch { g.layout.resizeItem(id, w, h) }

    fun duplicateWidget(item: ItemEntity) = viewModelScope.launch {
        if (item.type != ItemType.CUSTOM_WIDGET) { host?.toast("Only launcher widgets can be duplicated"); return@launch }
        g.layout.addWidget(item.copy(id = 0), item.pageId)
    }

    fun updateItem(item: ItemEntity) = viewModelScope.launch { g.layout.updateItem(item) }

    // ------------------------------------------------------------------ notes (sticky / to-do widgets)

    fun saveNote(n: NoteEntity) = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { g.db.noteDao().upsert(n) }
    fun deleteNote(n: NoteEntity) = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { g.db.noteDao().delete(n) }

    // ------------------------------------------------------------------ pages

    fun addPage() = viewModelScope.launch { g.layout.addPage() }
    fun removePage(id: Long) = viewModelScope.launch {
        val widgetIds = g.layout.widgetIdsOf(items.value.filter { it.pageId == id && it.container == Containers.DESKTOP }.map { it.id })
        g.layout.removePage(id); widgetIds.forEach { g.widgets.deleteId(it) }
    }
    fun movePage(id: Long, to: Int) = viewModelScope.launch { g.layout.movePage(id, to) }
    fun duplicatePage(id: Long) = viewModelScope.launch { g.layout.duplicatePage(id) }
    fun setPageHidden(id: Long, hidden: Boolean) = viewModelScope.launch { g.layout.setPageHidden(id, hidden) }
    fun setDefaultPage(id: Long) = viewModelScope.launch { g.layout.setDefaultPage(id) }
    fun organizePages() = viewModelScope.launch {
        g.layout.organize({ labelFor(it) }, { e -> appFor(e)?.category?.ordinal?.toString()?.padStart(2, '0') ?: "99" })
    }

    fun unlockHidden(then: () -> Unit) {
        val s = settings.value
        if (!s.protectHiddenApps || unlockedHidden) { unlockedHidden = true; then(); return }
        host?.authenticate("Show hidden apps") { unlockedHidden = true; then() }
    }

    fun viewModelScopeLaunch(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) = viewModelScope.launch(block = block)

    /** Home button pressed while already home: close everything and go to the default page. */
    fun goHome() {
        if (menu != null) { menu = null; return }
        if (overlay != Overlay.None) { overlay = Overlay.None; return }
        if (editMode) { exitEditMode(); return }
        requestPageIndex = -1
    }

    override fun onCleared() { host = null; super.onCleared() }

}
