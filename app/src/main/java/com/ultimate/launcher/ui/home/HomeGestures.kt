package com.ultimate.launcher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.ultimate.launcher.data.settings.Gestures
import kotlin.math.abs

/**
 * Detects launcher-surface gestures: single-finger vertical swipes (region aware), two-finger
 * swipes and pinches. Horizontal single-finger swipes are left to the page scroller, and anything
 * consumed by a child (scrolling, dragging) is ignored, so it never conflicts with Android's own
 * edge navigation gestures, which the system handles before the app sees them.
 */
fun Modifier.homeGestures(
    enabled: () -> Boolean,
    sensitivity: () -> Float,
    topRegion: () -> Float,
    dockRect: () -> Rect,
    onGesture: (String) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!enabled()) return@awaitEachGesture
        val start = down.position
        var maxPointers = 1
        var pan = Offset.Zero
        var zoom = 1f
        var single = Offset.Zero
        var consumedByChild = false
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Main)
            val pressed = ev.changes.count { it.pressed }
            if (pressed == 0) break
            maxPointers = maxOf(maxPointers, pressed)
            if (ev.changes.any { it.isConsumed }) consumedByChild = true
            if (pressed >= 2) {
                pan += ev.calculatePan()
                zoom *= ev.calculateZoom()
            } else {
                val c = ev.changes.first { it.pressed }
                if (c.id == down.id) single = c.position - start
            }
        }
        val threshold = 56.dp.toPx() / sensitivity().coerceIn(0.4f, 3f)
        if (maxPointers >= 2) {
            when {
                zoom < 0.72f -> onGesture(Gestures.PINCH_IN)
                zoom > 1.38f -> onGesture(Gestures.PINCH_OUT)
                abs(pan.y) > abs(pan.x) && abs(pan.y) > threshold -> onGesture(if (pan.y < 0) Gestures.TWO_UP else Gestures.TWO_DOWN)
                abs(pan.x) > threshold -> onGesture(if (pan.x < 0) Gestures.TWO_LEFT else Gestures.TWO_RIGHT)
            }
            return@awaitEachGesture
        }
        if (consumedByChild) return@awaitEachGesture
        if (abs(single.y) > threshold && abs(single.y) > abs(single.x) * 1.6f) {
            if (single.y > 0) {
                val inTop = start.y < size.height * topRegion()
                onGesture(
                    when {
                        inTop && start.x < size.width * 0.34f -> Gestures.SWIPE_DOWN_LEFT
                        inTop && start.x > size.width * 0.66f -> Gestures.SWIPE_DOWN_RIGHT
                        else -> Gestures.SWIPE_DOWN
                    },
                )
            } else {
                onGesture(if (dockRect().contains(start)) Gestures.DOCK_SWIPE_UP else Gestures.SWIPE_UP)
            }
        }
    }
}

