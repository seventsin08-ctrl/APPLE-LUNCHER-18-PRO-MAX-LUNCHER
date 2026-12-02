package com.ultimate.launcher.data.layout

/** A rectangle of cells occupied by an item on a home-screen page. */
data class GridItem(val id: Long, val x: Int, val y: Int, val w: Int = 1, val h: Int = 1) {
    val isSingle: Boolean get() = w == 1 && h == 1
    fun overlaps(o: GridItem) = x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h
    fun contains(cx: Int, cy: Int) = cx in x until x + w && cy in y until y + h
}

data class PlacementResult(
    /** Final positions of every item that remains on the page (including the moved one). */
    val placed: List<GridItem>,
    /** Items that no longer fit on this page and must move to the next page. */
    val overflow: List<Long>,
)

/**
 * Pure grid layout engine, independent of Android so it can be unit tested.
 *
 * - Multi-cell items (widgets) are "anchored": they keep their position unless they are the moved item.
 * - Single-cell items (apps, folders) are reflowed in reading order when space is needed.
 * - In auto-align mode, single-cell items are compacted into reading order (iOS behaviour).
 * - In free mode, only the chain of items that must move to make space is shifted.
 */
object GridEngine {

    fun occupancy(cols: Int, rows: Int, items: List<GridItem>, excludeId: Long? = null): Array<BooleanArray> {
        val occ = Array(rows) { BooleanArray(cols) }
        for (it in items) {
            if (it.id == excludeId) continue
            for (yy in it.y until (it.y + it.h).coerceAtMost(rows)) for (xx in it.x until (it.x + it.w).coerceAtMost(cols)) {
                if (yy >= 0 && xx >= 0) occ[yy][xx] = true
            }
        }
        return occ
    }

    fun isAreaFree(occ: Array<BooleanArray>, x: Int, y: Int, w: Int, h: Int): Boolean {
        val rows = occ.size
        val cols = if (rows == 0) 0 else occ[0].size
        if (x < 0 || y < 0 || x + w > cols || y + h > rows) return false
        for (yy in y until y + h) for (xx in x until x + w) if (occ[yy][xx]) return false
        return true
    }

    fun findFirstFree(cols: Int, rows: Int, items: List<GridItem>, w: Int = 1, h: Int = 1): Pair<Int, Int>? {
        val occ = occupancy(cols, rows, items)
        for (y in 0..rows - h) for (x in 0..cols - w) if (isAreaFree(occ, x, y, w, h)) return x to y
        return null
    }

    fun itemAt(items: List<GridItem>, x: Int, y: Int): GridItem? = items.firstOrNull { it.contains(x, y) }

    /** Clamp a requested position so an item of size w×h stays inside the grid. */
    fun clamp(cols: Int, rows: Int, x: Int, y: Int, w: Int, h: Int): Pair<Int, Int> =
        x.coerceIn(0, (cols - w).coerceAtLeast(0)) to y.coerceIn(0, (rows - h).coerceAtLeast(0))

    /**
     * Places [moving] at its (x, y) on a page that currently holds [others] (which must not include
     * the moving item). Returns the resulting arrangement.
     */
    fun place(cols: Int, rows: Int, others: List<GridItem>, moving: GridItem, autoAlign: Boolean): PlacementResult {
        val (mx, my) = clamp(cols, rows, moving.x, moving.y, moving.w, moving.h)
        val target = moving.copy(x = mx, y = my)
        val anchored = others.filter { !it.isSingle }.toMutableList()
        val singles = others.filter { it.isSingle }.sortedBy { it.y * cols + it.x }.toMutableList()
        val overflow = ArrayList<Long>()

        if (!target.isSingle) {
            // A widget: it may not overlap other anchored items. If it does, find the nearest free area.
            var t = target
            if (anchored.any { it.overlaps(t) }) {
                val occ = occupancy(cols, rows, anchored)
                val spot = nearestFree(occ, cols, rows, t.x, t.y, t.w, t.h)
                if (spot == null) {
                    // No room at all: keep everything as is and push the widget to overflow.
                    return PlacementResult(others, listOf(moving.id))
                }
                t = t.copy(x = spot.first, y = spot.second)
            }
            anchored += t
            // Re-place single items that collide with anchored ones.
            val fixedOcc = occupancy(cols, rows, anchored)
            val kept = ArrayList<GridItem>()
            val displaced = ArrayList<GridItem>()
            for (s in singles) if (fixedOcc[s.y.coerceIn(0, rows - 1)][s.x.coerceIn(0, cols - 1)] || s.x >= cols || s.y >= rows) displaced += s else kept += s
            val result = ArrayList<GridItem>(anchored)
            if (autoAlign) {
                val all = (kept + displaced).sortedBy { it.y * cols + it.x }
                flowInto(cols, rows, fixedOcc, all, result, overflow)
            } else {
                result += kept
                val occ = occupancy(cols, rows, result)
                for (d in displaced) {
                    val spot = nearestFree(occ, cols, rows, d.x, d.y, 1, 1)
                    if (spot == null) overflow += d.id else { result += d.copy(x = spot.first, y = spot.second); occ[spot.second][spot.first] = true }
                }
            }
            return PlacementResult(result, overflow)
        }

        val fixedOcc = occupancy(cols, rows, anchored)
        if (fixedOcc[target.y][target.x]) {
            // Dropped on a widget cell: move to nearest free single cell.
            val occAll = occupancy(cols, rows, anchored + singles)
            val spot = nearestFree(occAll, cols, rows, target.x, target.y, 1, 1)
            return if (spot != null) PlacementResult(anchored + singles + target.copy(x = spot.first, y = spot.second), emptyList())
            else PlacementResult(others, listOf(moving.id))
        }
        val targetIndex = target.y * cols + target.x
        if (autoAlign) {
            // Insert into the reading-order list and compact.
            val insertAt = singles.count { it.y * cols + it.x < targetIndex }
            val ordered = singles.toMutableList().apply { add(insertAt, target) }
            val result = ArrayList<GridItem>(anchored)
            // Items before the insertion keep their order; the dropped item lands as close as possible to target.
            flowInto(cols, rows, fixedOcc, ordered, result, overflow)
            return PlacementResult(result, overflow)
        }
        // Free mode: ripple only the contiguous chain starting at the target cell.
        val byCell = singles.associateBy { it.y * cols + it.x }.toMutableMap()
        val result = HashMap<Long, GridItem>()
        anchored.forEach { result[it.id] = it }
        singles.forEach { result[it.id] = it }
        var carry: GridItem? = target
        var cell = targetIndex
        while (carry != null) {
            while (cell < cols * rows && fixedOcc[cell / cols][cell % cols]) cell++
            if (cell >= cols * rows) { overflow += carry.id; result.remove(carry.id); break }
            val occupant = byCell[cell]
            val placedCarry = carry.copy(x = cell % cols, y = cell / cols)
            result[placedCarry.id] = placedCarry
            byCell[cell] = placedCarry
            carry = occupant
            cell++
        }
        return PlacementResult(result.values.toList(), overflow)
    }

    /** Compacts all single-cell items of a page into reading order around anchored items. */
    fun compact(cols: Int, rows: Int, items: List<GridItem>): PlacementResult {
        val anchored = items.filter { !it.isSingle }
        val singles = items.filter { it.isSingle }.sortedBy { it.y * cols + it.x }
        val result = ArrayList<GridItem>(anchored)
        val overflow = ArrayList<Long>()
        flowInto(cols, rows, occupancy(cols, rows, anchored), singles, result, overflow)
        return PlacementResult(result, overflow)
    }

    private fun flowInto(cols: Int, rows: Int, fixedOcc: Array<BooleanArray>, ordered: List<GridItem>, out: MutableList<GridItem>, overflow: MutableList<Long>) {
        var cell = 0
        for (s in ordered) {
            while (cell < cols * rows && fixedOcc[cell / cols][cell % cols]) cell++
            if (cell >= cols * rows) { overflow += s.id; continue }
            out += s.copy(x = cell % cols, y = cell / cols)
            cell++
        }
    }

    /** Nearest free area (by Manhattan distance) for a w×h item, or null. */
    fun nearestFree(occ: Array<BooleanArray>, cols: Int, rows: Int, x: Int, y: Int, w: Int, h: Int): Pair<Int, Int>? {
        var best: Pair<Int, Int>? = null
        var bestD = Int.MAX_VALUE
        for (yy in 0..rows - h) for (xx in 0..cols - w) {
            if (isAreaFree(occ, xx, yy, w, h)) {
                val d = kotlin.math.abs(xx - x) + kotlin.math.abs(yy - y)
                if (d < bestD) { bestD = d; best = xx to yy }
            }
        }
        return best
    }

    /** Re-maps items from one grid size to another preserving reading order (used for landscape / grid changes). */
    fun remap(fromCols: Int, toCols: Int, toRows: Int, items: List<GridItem>): PlacementResult {
        val anchored = items.filter { !it.isSingle }.map { a ->
            val w = a.w.coerceAtMost(toCols); val h = a.h.coerceAtMost(toRows)
            val (x, y) = clamp(toCols, toRows, a.x, a.y, w, h)
            a.copy(x = x, y = y, w = w, h = h)
        }
        val fixed = ArrayList<GridItem>()
        val overflow = ArrayList<Long>()
        for (a in anchored) {
            if (fixed.any { it.overlaps(a) }) {
                val spot = nearestFree(occupancy(toCols, toRows, fixed), toCols, toRows, a.x, a.y, a.w, a.h)
                if (spot == null) overflow += a.id else fixed += a.copy(x = spot.first, y = spot.second)
            } else fixed += a
        }
        val singles = items.filter { it.isSingle }.sortedBy { it.y * fromCols + it.x }
        val out = ArrayList<GridItem>(fixed)
        flowInto(toCols, toRows, occupancy(toCols, toRows, fixed), singles, out, overflow)
        return PlacementResult(out, overflow)
    }

    /** Folder preview layout: how many mini icons and their grid size given the item count. */
    fun folderPreviewGrid(count: Int): Int = when {
        count <= 1 -> 1
        count <= 4 -> 2
        else -> 3
    }

    /** Number of folder pages for [count] apps with [perPage] apps per page. */
    fun folderPages(count: Int, perPage: Int): Int = if (count == 0) 1 else (count + perPage - 1) / perPage
}
