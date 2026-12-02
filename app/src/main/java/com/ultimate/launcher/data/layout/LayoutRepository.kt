package com.ultimate.launcher.data.layout

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Telephony
import com.ultimate.launcher.data.apps.AppCategory
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.db.Containers
import com.ultimate.launcher.data.db.ItemEntity
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.data.db.LayoutDao
import com.ultimate.launcher.data.db.PageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * All mutations of the home screen, dock and folders. Every public mutation records an undo
 * snapshot first, runs under a mutex and inside the IO dispatcher so the layout stays consistent
 * (no duplicated or orphaned items).
 */
class LayoutRepository(private val context: Context, private val dao: LayoutDao) {
    private val mutex = Mutex()
    private val undoStack = ArrayDeque<Pair<List<PageEntity>, List<ItemEntity>>>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    val pages: Flow<List<PageEntity>> = dao.observePages()
    val items: Flow<List<ItemEntity>> = dao.observeItems()

    var cols = 4
    var rows = 6
    var autoAlign = true
    var dockCapacity = 4

    private suspend fun <T> edit(recordUndo: Boolean = true, block: suspend () -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (recordUndo) {
                undoStack.addLast(dao.pages() to dao.items())
                while (undoStack.size > 15) undoStack.removeFirst()
                _canUndo.value = true
            }
            block()
        }
    }

    suspend fun undo(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val snap = undoStack.removeLastOrNull() ?: return@withLock false
            dao.replaceAll(snap.first, snap.second)
            _canUndo.value = undoStack.isNotEmpty()
            true
        }
    }

    suspend fun snapshot(): Pair<List<PageEntity>, List<ItemEntity>> = withContext(Dispatchers.IO) { dao.pages() to dao.items() }

    suspend fun restore(pages: List<PageEntity>, items: List<ItemEntity>) = edit { dao.replaceAll(pages, items) }

    // ---------------------------------------------------------------- default layout

    suspend fun ensureDefaultLayout(apps: List<AppInfo>) = edit(recordUndo = false) {
        if (dao.pages().isNotEmpty()) return@edit
        val p0 = dao.insertPage(PageEntity(position = 0, name = "Home", isDefault = true))
        val p1 = dao.insertPage(PageEntity(position = 1, name = "Apps"))
        val visible = apps.filter { !it.hidden && !it.isWorkProfile }
        // Dock: phone, messages, browser, camera when resolvable.
        val dockPkgs = listOfNotNull(
            resolvePkg(Intent(Intent.ACTION_DIAL)),
            runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull(),
            resolvePkg(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))),
            resolvePkg(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        ).distinct()
        val dockApps = dockPkgs.mapNotNull { pkg -> visible.firstOrNull { it.packageName == pkg } }.take(dockCapacity)
        dockApps.forEachIndexed { i, a -> dao.insertItem(appItem(a, Containers.DOCK, 0, i, 0, rank = i)) }
        // Page 0: at-a-glance + clock widgets on top, then frequently useful apps.
        dao.insertItem(ItemEntity(type = ItemType.CUSTOM_WIDGET, container = Containers.DESKTOP, pageId = p0, cellX = 0, cellY = 0, spanX = 2.coerceAtMost(cols), spanY = 2, widgetKind = "CLOCK_ANALOG"))
        if (cols >= 4) dao.insertItem(ItemEntity(type = ItemType.CUSTOM_WIDGET, container = Containers.DESKTOP, pageId = p0, cellX = 2, cellY = 0, spanX = 2, spanY = 2, widgetKind = "CALENDAR"))
        val remaining = visible.filter { a -> dockApps.none { it.key == a.key } }
        val preferredOrder = listOf(AppCategory.UTILITIES, AppCategory.PRODUCTIVITY, AppCategory.SOCIAL, AppCategory.CREATIVITY, AppCategory.ENTERTAINMENT)
        val sorted = remaining.sortedWith(compareBy({ preferredOrder.indexOf(it.category).let { i -> if (i < 0) 99 else i } }, { it.label.lowercase() }))
        val pageIds = mutableListOf(p0, p1)
        var pageIdx = 0
        var occupied = dao.itemsOnPage(Containers.DESKTOP, p0).map { it.toGrid() }
        for (app in sorted) {
            var spot = GridEngine.findFirstFree(cols, rows, occupied)
            while (spot == null) {
                pageIdx++
                if (pageIdx >= 3) return@edit // remaining apps live in the App Library
                if (pageIdx >= pageIds.size) pageIds += dao.insertPage(PageEntity(position = pageIdx))
                occupied = dao.itemsOnPage(Containers.DESKTOP, pageIds[pageIdx]).map { it.toGrid() }
                spot = GridEngine.findFirstFree(cols, rows, occupied)
            }
            val id = dao.insertItem(appItem(app, Containers.DESKTOP, pageIds[pageIdx], spot.first, spot.second))
            occupied = occupied + GridItem(id, spot.first, spot.second)
        }
    }

    private fun resolvePkg(intent: Intent): String? = runCatching {
        context.packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName?.takeIf { it != "android" }
    }.getOrNull()

    fun appItem(app: AppInfo, container: Long, pageId: Long, x: Int, y: Int, rank: Int = 0) = ItemEntity(
        type = ItemType.APP, container = container, pageId = pageId, cellX = x, cellY = y, rank = rank,
        packageName = app.packageName, className = app.className, userSerial = app.userSerial,
    )

    // ---------------------------------------------------------------- pages

    suspend fun addPage(name: String = ""): Long = edit {
        val pages = dao.pages()
        dao.insertPage(PageEntity(position = (pages.maxOfOrNull { it.position } ?: -1) + 1, name = name))
    }

    suspend fun removePage(pageId: Long) = edit {
        val pages = dao.pages()
        if (pages.size <= 1) return@edit
        val page = pages.firstOrNull { it.id == pageId } ?: return@edit
        val items = dao.itemsOnPage(Containers.DESKTOP, pageId)
        deleteRecursive(items.map { it.id })
        dao.deletePage(page)
        val rest = dao.pages().sortedBy { it.position }.mapIndexed { i, p -> p.copy(position = i) }.toMutableList()
        if (rest.none { it.isDefault } && rest.isNotEmpty()) rest[0] = rest[0].copy(isDefault = true)
        dao.updatePages(rest)
    }

    suspend fun renamePage(pageId: Long, name: String) = edit {
        dao.updatePages(dao.pages().filter { it.id == pageId }.map { it.copy(name = name) })
    }

    suspend fun setPageHidden(pageId: Long, hidden: Boolean) = edit {
        val pages = dao.pages()
        if (hidden && pages.count { !it.hidden } <= 1) return@edit
        dao.updatePages(pages.filter { it.id == pageId }.map { it.copy(hidden = hidden) })
    }

    suspend fun setDefaultPage(pageId: Long) = edit {
        dao.updatePages(dao.pages().map { it.copy(isDefault = it.id == pageId) })
    }

    suspend fun movePage(pageId: Long, newIndex: Int) = edit {
        val pages = dao.pages().sortedBy { it.position }.toMutableList()
        val idx = pages.indexOfFirst { it.id == pageId }
        if (idx < 0) return@edit
        val p = pages.removeAt(idx)
        pages.add(newIndex.coerceIn(0, pages.size), p)
        dao.updatePages(pages.mapIndexed { i, pg -> pg.copy(position = i) })
    }

    suspend fun duplicatePage(pageId: Long) = edit {
        val pages = dao.pages().sortedBy { it.position }
        val src = pages.firstOrNull { it.id == pageId } ?: return@edit
        val shifted = pages.map { if (it.position > src.position) it.copy(position = it.position + 1) else it }
        dao.updatePages(shifted)
        val newId = dao.insertPage(src.copy(id = 0, position = src.position + 1, name = if (src.name.isBlank()) "" else src.name + " copy", isDefault = false))
        for (item in dao.itemsOnPage(Containers.DESKTOP, pageId)) {
            if (item.type == ItemType.APP_WIDGET) continue // native widget ids cannot be shared between hosts views
            val nid = dao.insertItem(item.copy(id = 0, pageId = newId))
            if (item.type == ItemType.FOLDER || item.type == ItemType.STACK) {
                dao.itemsIn(item.id).filter { it.type != ItemType.APP_WIDGET }.forEach { child -> dao.insertItem(child.copy(id = 0, container = nid)) }
            }
        }
    }

    /** Remove empty pages (except the last remaining one). */
    suspend fun cleanupEmptyPages() = edit(recordUndo = false) {
        val pages = dao.pages().sortedBy { it.position }
        val items = dao.items()
        val empty = pages.filter { p -> items.none { it.container == Containers.DESKTOP && it.pageId == p.id } && !p.isDefault }
        if (empty.size == pages.size) return@edit
        empty.forEach { dao.deletePage(it) }
        dao.updatePages(dao.pages().sortedBy { it.position }.mapIndexed { i, p -> p.copy(position = i) })
    }

    // ---------------------------------------------------------------- placement helpers

    private fun ItemEntity.toGrid() = GridItem(id, cellX, cellY, spanX, spanY)

    private suspend fun pageGrid(pageId: Long) = dao.itemsOnPage(Containers.DESKTOP, pageId).map { it.toGrid() }

    /** Find (pageId, x, y) for a new item of size w×h starting at [startPage]. Creates pages as needed. */
    private suspend fun findSpace(startPageId: Long?, w: Int, h: Int): Triple<Long, Int, Int> {
        val pages = dao.pages().sortedBy { it.position }
        val startIdx = pages.indexOfFirst { it.id == startPageId }.coerceAtLeast(0)
        for (p in pages.drop(startIdx) + pages.take(startIdx)) {
            if (p.hidden) continue
            GridEngine.findFirstFree(cols, rows, pageGrid(p.id), w, h)?.let { return Triple(p.id, it.first, it.second) }
        }
        val newId = dao.insertPage(PageEntity(position = (pages.maxOfOrNull { it.position } ?: -1) + 1))
        return Triple(newId, 0, 0)
    }

    private suspend fun applyPlacement(pageId: Long, result: PlacementResult, all: Map<Long, ItemEntity>) {
        val updates = result.placed.mapNotNull { g ->
            val e = all[g.id] ?: return@mapNotNull null
            if (e.cellX == g.x && e.cellY == g.y && e.pageId == pageId && e.container == Containers.DESKTOP && e.spanX == g.w && e.spanY == g.h) null
            else e.copy(container = Containers.DESKTOP, pageId = pageId, cellX = g.x, cellY = g.y, spanX = g.w, spanY = g.h)
        }
        if (updates.isNotEmpty()) dao.updateItems(updates)
        // Overflow moves to the next page with room.
        val pages = dao.pages().sortedBy { it.position }
        val idx = pages.indexOfFirst { it.id == pageId }
        for (oid in result.overflow) {
            val e = dao.item(oid) ?: all[oid] ?: continue
            val next = pages.getOrNull(idx + 1)?.id
            val (pid, x, y) = findSpace(next, e.spanX, e.spanY)
            dao.updateItems(listOf(e.copy(container = Containers.DESKTOP, pageId = pid, cellX = x, cellY = y)))
        }
    }

    /** Computes (without saving) where items would move if [itemId] (or a new item) were dropped at (x, y). */
    suspend fun previewPlacement(pageId: Long, movingId: Long, x: Int, y: Int, w: Int, h: Int): Map<Long, Pair<Int, Int>> = withContext(Dispatchers.IO) {
        val others = pageGrid(pageId).filter { it.id != movingId }
        val res = GridEngine.place(cols, rows, others, GridItem(movingId, x, y, w, h), autoAlign)
        res.placed.associate { it.id to (it.x to it.y) }
    }

    // ---------------------------------------------------------------- item operations

    suspend fun addApp(app: AppInfo, pageId: Long? = null): Long = edit {
        val (pid, x, y) = findSpace(pageId, 1, 1)
        dao.insertItem(appItem(app, Containers.DESKTOP, pid, x, y))
    }

    suspend fun addAppAt(app: AppInfo, pageId: Long, x: Int, y: Int): Long = edit {
        val id = dao.insertItem(appItem(app, Containers.DESKTOP, pageId, x, y))
        val all = dao.items().associateBy { it.id }
        val others = pageGrid(pageId).filter { it.id != id }
        applyPlacement(pageId, GridEngine.place(cols, rows, others, GridItem(id, x, y), autoAlign), all)
        id
    }

    suspend fun addWidget(item: ItemEntity, pageId: Long?): Long = edit {
        val (pid, x, y) = findSpace(pageId, item.spanX.coerceAtMost(cols), item.spanY.coerceAtMost(rows))
        dao.insertItem(item.copy(container = Containers.DESKTOP, pageId = pid, cellX = x, cellY = y, spanX = item.spanX.coerceAtMost(cols), spanY = item.spanY.coerceAtMost(rows)))
    }

    suspend fun updateItem(item: ItemEntity) = edit { dao.updateItems(listOf(item)) }

    suspend fun updateItemNoUndo(item: ItemEntity) = edit(recordUndo = false) { dao.updateItems(listOf(item)) }

    suspend fun resizeItem(id: Long, w: Int, h: Int) = edit {
        val e = dao.item(id) ?: return@edit
        if (e.container != Containers.DESKTOP) {
            dao.updateItems(listOf(e.copy(spanX = w, spanY = h))); return@edit
        }
        val all = dao.items().associateBy { it.id }
        val others = pageGrid(e.pageId).filter { it.id != id }
        val cw = w.coerceIn(1, cols); val ch = h.coerceIn(1, rows)
        val (x, y) = GridEngine.clamp(cols, rows, e.cellX, e.cellY, cw, ch)
        val res = GridEngine.place(cols, rows, others, GridItem(id, x, y, cw, ch), autoAlign)
        applyPlacement(e.pageId, res, all)
    }

    /** Moves an existing item to the desktop at (pageId, x, y), reflowing as needed. */
    suspend fun moveToDesktop(id: Long, pageId: Long, x: Int, y: Int) = edit {
        val e = dao.item(id) ?: return@edit
        val oldContainer = e.container
        val all = dao.items().associateBy { it.id }.toMutableMap()
        val moved = e.copy(container = Containers.DESKTOP, pageId = pageId)
        all[id] = moved
        val others = pageGrid(pageId).filter { it.id != id }
        val res = GridEngine.place(cols, rows, others, GridItem(id, x, y, e.spanX, e.spanY), autoAlign)
        dao.updateItems(listOf(moved))
        applyPlacement(pageId, res, all)
        afterLeaving(oldContainer, e.pageId)
    }

    /** Moves several items to a page, placing them consecutively from (x, y). */
    suspend fun moveManyToDesktop(ids: List<Long>, pageId: Long, x: Int, y: Int) = edit {
        var cx = x; var cy = y
        val containers = HashSet<Pair<Long, Long>>()
        for (id in ids) {
            val e = dao.item(id) ?: continue
            containers += e.container to e.pageId
            val all = dao.items().associateBy { it.id }.toMutableMap()
            val moved = e.copy(container = Containers.DESKTOP, pageId = pageId)
            all[id] = moved
            dao.updateItems(listOf(moved))
            val others = pageGrid(pageId).filter { it.id != id }
            val res = GridEngine.place(cols, rows, others, GridItem(id, cx, cy, e.spanX, e.spanY), autoAlign)
            applyPlacement(pageId, res, all)
            res.placed.firstOrNull { it.id == id }?.let { cx = it.x + 1; cy = it.y; if (cx >= cols) { cx = 0; cy++ } ; if (cy >= rows) cy = rows - 1 }
        }
        containers.forEach { (c, p) -> afterLeaving(c, p) }
    }

    suspend fun moveToPage(ids: List<Long>, pageId: Long) = edit {
        val containers = HashSet<Pair<Long, Long>>()
        for (id in ids) {
            val e = dao.item(id) ?: continue
            containers += e.container to e.pageId
            val (pid, x, y) = findSpace(pageId, e.spanX, e.spanY)
            dao.updateItems(listOf(e.copy(container = Containers.DESKTOP, pageId = pid, cellX = x, cellY = y)))
        }
        containers.forEach { (c, p) -> afterLeaving(c, p) }
    }

    /** Adds or moves an item into the dock at [index]. Returns false if the dock is full. */
    suspend fun moveToDock(id: Long, index: Int): Boolean = edit {
        val e = dao.item(id) ?: return@edit false
        if (e.type != ItemType.APP && e.type != ItemType.FOLDER && e.type != ItemType.SHORTCUT) return@edit false
        val dock = dao.itemsIn(Containers.DOCK).filter { it.id != id }.toMutableList()
        if (dock.size >= dockCapacity && e.container != Containers.DOCK) return@edit false
        val old = e.container to e.pageId
        dock.add(index.coerceIn(0, dock.size), e.copy(container = Containers.DOCK, pageId = 0, cellX = 0, cellY = 0))
        dao.updateItems(dock.mapIndexed { i, it -> it.copy(rank = i, cellX = i) })
        afterLeaving(old.first, old.second)
        true
    }

    suspend fun addAppToDock(app: AppInfo, index: Int = Int.MAX_VALUE): Boolean = edit {
        val dock = dao.itemsIn(Containers.DOCK).toMutableList()
        if (dock.size >= dockCapacity) return@edit false
        val id = dao.insertItem(appItem(app, Containers.DOCK, 0, 0, 0))
        val e = dao.item(id)!!
        dock.add(index.coerceIn(0, dock.size), e)
        dao.updateItems(dock.mapIndexed { i, it -> it.copy(rank = i, cellX = i) })
        true
    }

    suspend fun replaceDock(apps: List<AppInfo>) = edit {
        deleteRecursive(dao.itemsIn(Containers.DOCK).filter { it.type == ItemType.APP }.map { it.id })
        apps.take(dockCapacity).forEachIndexed { i, a -> dao.insertItem(appItem(a, Containers.DOCK, 0, i, 0, i)) }
    }

    // ---------------------------------------------------------------- folders

    /** Drops [draggedId] (an existing item) onto app [targetId] creating a folder. */
    suspend fun createFolder(targetId: Long, draggedId: Long?, newApp: AppInfo?, name: String): Long = edit {
        val target = dao.item(targetId) ?: return@edit -1L
        val folderId = dao.insertItem(
            ItemEntity(type = ItemType.FOLDER, container = target.container, pageId = target.pageId, cellX = target.cellX, cellY = target.cellY, rank = target.rank, title = name),
        )
        dao.updateItems(listOf(target.copy(container = folderId, pageId = 0, rank = 0, cellX = 0, cellY = 0)))
        if (draggedId != null) {
            val d = dao.item(draggedId)
            if (d != null) {
                dao.updateItems(listOf(d.copy(container = folderId, pageId = 0, rank = 1)))
                afterLeaving(d.container, d.pageId)
            }
        } else if (newApp != null) {
            dao.insertItem(appItem(newApp, folderId, 0, 0, 0, rank = 1))
        }
        folderId
    }

    suspend fun createFolderFromItems(ids: List<Long>, name: String): Long = edit {
        val first = ids.firstNotNullOfOrNull { dao.item(it) } ?: return@edit -1L
        val folderId = dao.insertItem(
            ItemEntity(type = ItemType.FOLDER, container = first.container, pageId = first.pageId, cellX = first.cellX, cellY = first.cellY, rank = first.rank, title = name),
        )
        val leaving = HashSet<Pair<Long, Long>>()
        ids.mapNotNull { dao.item(it) }.filter { it.type == ItemType.APP || it.type == ItemType.SHORTCUT }.forEachIndexed { i, e ->
            leaving += e.container to e.pageId
            dao.updateItems(listOf(e.copy(container = folderId, pageId = 0, rank = i)))
        }
        leaving.forEach { (c, p) -> afterLeaving(c, p) }
        folderId
    }

    suspend fun addToFolder(folderId: Long, itemId: Long) = edit {
        val e = dao.item(itemId) ?: return@edit
        val rank = dao.itemsIn(folderId).size
        dao.updateItems(listOf(e.copy(container = folderId, pageId = 0, rank = rank)))
        afterLeaving(e.container, e.pageId)
    }

    suspend fun addAppsToFolder(folderId: Long, apps: List<AppInfo>) = edit {
        var rank = dao.itemsIn(folderId).size
        apps.forEach { dao.insertItem(appItem(it, folderId, 0, 0, 0, rank = rank++)) }
    }

    suspend fun reorderInFolder(folderId: Long, itemId: Long, newIndex: Int) = edit {
        val list = dao.itemsIn(folderId).toMutableList()
        val idx = list.indexOfFirst { it.id == itemId }
        if (idx < 0) return@edit
        val e = list.removeAt(idx)
        list.add(newIndex.coerceIn(0, list.size), e)
        dao.updateItems(list.mapIndexed { i, it -> it.copy(rank = i) })
    }

    suspend fun sortFolder(folderId: Long, labelOf: (ItemEntity) -> String) = edit {
        dao.updateItems(dao.itemsIn(folderId).sortedBy { labelOf(it).lowercase() }.mapIndexed { i, it -> it.copy(rank = i) })
    }

    /** Called after an item leaves [container]: renumbers dock/folder ranks and removes empty folders. */
    private suspend fun afterLeaving(container: Long, pageId: Long) {
        when {
            container == Containers.DOCK -> dao.updateItems(dao.itemsIn(Containers.DOCK).mapIndexed { i, it -> it.copy(rank = i, cellX = i) })
            container > 0 -> {
                val children = dao.itemsIn(container)
                if (children.isEmpty()) dao.deleteItems(listOf(container))
                else dao.updateItems(children.mapIndexed { i, it -> it.copy(rank = i) })
            }
            container == Containers.DESKTOP && autoAlign -> {
                val all = dao.items().associateBy { it.id }
                applyPlacement(pageId, GridEngine.compact(cols, rows, pageGrid(pageId)), all)
            }
        }
    }

    // ---------------------------------------------------------------- removal

    suspend fun removeItems(ids: List<Long>) = edit {
        val leaving = ids.mapNotNull { dao.item(it) }.map { it.container to it.pageId }.toSet()
        deleteRecursive(ids)
        leaving.forEach { (c, p) -> afterLeaving(c, p) }
    }

    private suspend fun deleteRecursive(ids: List<Long>) {
        val all = ids.toMutableList()
        var frontier = ids
        while (frontier.isNotEmpty()) {
            val children = frontier.flatMap { dao.itemsIn(it) }.map { it.id }
            all += children
            frontier = children
        }
        dao.deleteItems(all)
    }

    /** Native widget ids held by these items (so the host can release them). */
    suspend fun widgetIdsOf(ids: List<Long>): List<Int> = withContext(Dispatchers.IO) {
        val out = ArrayList<Int>()
        var frontier = ids
        while (frontier.isNotEmpty()) {
            val es = frontier.mapNotNull { dao.item(it) }
            es.filter { it.type == ItemType.APP_WIDGET && it.appWidgetId >= 0 }.forEach { out += it.appWidgetId }
            frontier = es.flatMap { dao.itemsIn(it.id) }.map { it.id }
        }
        out
    }

    suspend fun removePackage(pkg: String, userSerial: Long) = edit(recordUndo = false) {
        val affected = dao.items().filter { it.packageName == pkg && it.userSerial == userSerial && (it.type == ItemType.APP || it.type == ItemType.SHORTCUT) }
        dao.deletePackageItems(pkg, userSerial)
        affected.map { it.container to it.pageId }.toSet().forEach { (c, p) -> afterLeaving(c, p) }
    }

    suspend fun isOnHome(app: AppInfo): Boolean = withContext(Dispatchers.IO) {
        dao.items().any { it.packageName == app.packageName && it.className == app.className && it.userSerial == app.userSerial }
    }

    // ---------------------------------------------------------------- stacks

    /** Drops widget [draggedId] onto widget [targetId] to form (or join) a widget stack. */
    suspend fun stackWidgets(targetId: Long, draggedId: Long) = edit {
        val target = dao.item(targetId) ?: return@edit
        val dragged = dao.item(draggedId) ?: return@edit
        if (target.type == ItemType.STACK) {
            val rank = dao.itemsIn(target.id).size
            dao.updateItems(listOf(dragged.copy(container = target.id, pageId = 0, rank = rank)))
        } else {
            val stackId = dao.insertItem(ItemEntity(type = ItemType.STACK, container = target.container, pageId = target.pageId, cellX = target.cellX, cellY = target.cellY, spanX = target.spanX, spanY = target.spanY, widgetKind = "MANUAL"))
            dao.updateItems(listOf(target.copy(container = stackId, pageId = 0, rank = 0), dragged.copy(container = stackId, pageId = 0, rank = 1)))
        }
        afterLeaving(dragged.container, dragged.pageId)
    }

    suspend fun addSmartStack(pageId: Long?, kinds: List<String>) = edit {
        val (pid, x, y) = findSpace(pageId, 2.coerceAtMost(cols), 2)
        val stackId = dao.insertItem(ItemEntity(type = ItemType.STACK, container = Containers.DESKTOP, pageId = pid, cellX = x, cellY = y, spanX = 2.coerceAtMost(cols), spanY = 2, widgetKind = "SMART"))
        kinds.forEachIndexed { i, k -> dao.insertItem(ItemEntity(type = ItemType.CUSTOM_WIDGET, container = stackId, rank = i, spanX = 2, spanY = 2, widgetKind = k)) }
    }

    /** Re-maps all pages to a new grid size (grid setting change). */
    suspend fun applyGridChange(oldCols: Int, newCols: Int, newRows: Int) = edit {
        cols = newCols; rows = newRows
        val all = dao.items().associateBy { it.id }
        for (p in dao.pages()) {
            val res = GridEngine.remap(oldCols, newCols, newRows, pageGrid(p.id))
            applyPlacement(p.id, res, all)
        }
    }

    suspend fun compactAll() = edit {
        val all = dao.items().associateBy { it.id }
        for (p in dao.pages()) applyPlacement(p.id, GridEngine.compact(cols, rows, pageGrid(p.id)), all)
    }

    /** "Automatic page organisation": sort single-cell items of every page alphabetically / by category. */
    suspend fun organize(labelOf: (ItemEntity) -> String, categoryOf: (ItemEntity) -> String) = edit {
        val pages = dao.pages().sortedBy { it.position }.filter { !it.hidden }
        val all = dao.items()
        val singles = all.filter { it.container == Containers.DESKTOP && it.spanX == 1 && it.spanY == 1 }
            .sortedWith(compareBy({ categoryOf(it) }, { labelOf(it).lowercase() }))
        val anchored = all.filter { it.container == Containers.DESKTOP && (it.spanX > 1 || it.spanY > 1) }
        var queue = ArrayDeque(singles)
        val updates = ArrayList<ItemEntity>()
        for (p in pages) {
            val fixed = anchored.filter { it.pageId == p.id }.map { it.toGrid() }
            val occ = GridEngine.occupancy(cols, rows, fixed)
            for (cell in 0 until cols * rows) {
                if (queue.isEmpty()) break
                if (occ[cell / cols][cell % cols]) continue
                val e = queue.removeFirst()
                updates += e.copy(pageId = p.id, cellX = cell % cols, cellY = cell / cols)
            }
        }
        while (queue.isNotEmpty()) {
            val pid = dao.insertPage(PageEntity(position = dao.pages().size))
            for (cell in 0 until cols * rows) { if (queue.isEmpty()) break; updates += queue.removeFirst().copy(pageId = pid, cellX = cell % cols, cellY = cell / cols) }
        }
        dao.updateItems(updates)
    }

    @Suppress("unused")
    private fun intentPkgForAlarm() = resolvePkg(Intent(AlarmClock.ACTION_SHOW_ALARMS))
}
