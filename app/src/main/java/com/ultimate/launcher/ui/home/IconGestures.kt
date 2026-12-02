package com.ultimate.launcher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates

/** Holder for an item's latest layout coordinates (read in gesture callbacks only). */
class CoordsRef { var coords: LayoutCoordinates? = null }

private sealed interface PressResult {
    data object Tap : PressResult
    data object Moved : PressResult
}

/**
 * Tap / long-press detection for icons and widgets. A long press (or a short hold in edit mode)
 * reports the pointer position in root coordinates; the root drag tracker then turns movement
 * into a drag. Moves before the timeout are left unconsumed so pages still scroll.
 */
fun Modifier.iconGestures(
    key: Any,
    editMode: Boolean,
    ref: CoordsRef,
    onTap: () -> Unit,
    onLongPress: (pointerRoot: Offset, topLeftRoot: Offset) -> Unit,
): Modifier = pointerInput(key, editMode) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val hold = if (editMode) 170L else viewConfiguration.longPressTimeoutMillis
        val slop = viewConfiguration.touchSlop
        val result = withTimeoutOrNull(hold) {
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Main)
                val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull PressResult.Moved
                if (!c.pressed) return@withTimeoutOrNull PressResult.Tap
                if (c.isConsumed || (c.position - down.position).getDistance() > slop) return@withTimeoutOrNull PressResult.Moved
            }
            @Suppress("UNREACHABLE_CODE") PressResult.Moved
        }
        when (result) {
            PressResult.Tap -> onTap()
            PressResult.Moved -> {}
            null -> {
                val c = ref.coords
                if (c != null && c.isAttached) {
                    val root = c.localToRoot(down.position)
                    val topLeft = c.localToRoot(Offset.Zero)
                    onLongPress(root, topLeft)
                }
            }
        }
    }
}
