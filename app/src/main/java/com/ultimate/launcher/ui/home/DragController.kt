package com.ultimate.launcher.ui.home

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.db.ItemEntity

sealed interface DragSource {
    /** An existing home/dock/folder item (plus any other selected items moved together). */
    data class Item(val item: ItemEntity, val extraIds: List<Long> = emptyList()) : DragSource
    /** An app dragged from the App Library / drawer / Spotlight. */
    data class NewApp(val app: AppInfo) : DragSource
}

/** Where the dragged item would land if released now. */
sealed interface DropTarget {
    data object None : DropTarget
    data class Cell(val pageId: Long, val x: Int, val y: Int) : DropTarget
    data class Dock(val index: Int) : DropTarget
    data class MakeFolder(val targetId: Long) : DropTarget
    data class Stack(val targetId: Long) : DropTarget
    data class InFolder(val folderId: Long, val index: Int) : DropTarget
}

/**
 * Drag state shared by the home screen, dock, folders and drawers. Pointer tracking happens at the
 * root of the window, so a drag survives page changes and overlays closing underneath it.
 */
@Stable
class DragController {
    var armed by mutableStateOf<DragSource?>(null)
    var armedAt = Offset.Zero
    var active by mutableStateOf<DragSource?>(null)
    var pointer by mutableStateOf(Offset.Zero)
    var grabOffset = Offset.Zero
    var target by mutableStateOf<DropTarget>(DropTarget.None)
    var preview by mutableStateOf<Map<Long, Pair<Int, Int>>>(emptyMap())
    var edge by mutableStateOf(0) // -1 left, 1 right, 0 none

    // Geometry reported by the UI (root coordinates).
    var gridRect = Rect.Zero
    var cellW = 1f
    var cellH = 1f
    var dockRect = Rect.Zero
    var folderRect = Rect.Zero
    var folderCellW = 1f
    var folderCellH = 1f
    var folderCols = 3
    var screenWidth = 1f
    var dragSizePx = 0f

    val isDragging get() = active != null

    val draggedIds: Set<Long>
        get() = when (val a = active) {
            is DragSource.Item -> (listOf(a.item.id) + a.extraIds).toSet()
            else -> emptySet()
        }

    fun reset() {
        armed = null; active = null; target = DropTarget.None; preview = emptyMap(); edge = 0
    }
}
