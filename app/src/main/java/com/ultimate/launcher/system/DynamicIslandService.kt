package com.ultimate.launcher.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ultimate.launcher.R
import com.ultimate.launcher.core.AppGraph
import com.ultimate.launcher.data.notifications.LauncherNotification
import com.ultimate.launcher.ui.common.rememberBattery
import com.ultimate.launcher.ui.common.rememberNow
import com.ultimate.launcher.ui.widgets.formatClock
import kotlinx.coroutines.delay

/**
 * Optional Dynamic Island: a small TYPE_APPLICATION_OVERLAY window centred on the camera cutout.
 * It only appears with the user's "display over other apps" permission, is not focusable (so it
 * never steals input from apps), and Android automatically hides it over permission dialogs.
 */
class DynamicIslandService : LifecycleService(), SavedStateRegistryOwner {
    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    private var view: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onCreate() {
        savedState.performRestore(null)
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("island", getString(R.string.island_channel), NotificationManager.IMPORTANCE_MIN))
        val n: Notification = NotificationCompat.Builder(this, "island").setSmallIcon(R.drawable.ic_stat_island).setContentTitle("Dynamic Island is on").setPriority(NotificationCompat.PRIORITY_MIN).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(7, n)
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        addOverlay()
    }

    private fun addOverlay() {
        val wm = getSystemService(WindowManager::class.java)
        val g = AppGraph.get(this)
        val s = g.settings.settings.value
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            // Centre over the camera cutout when there is one.
            val cutout = runCatching { wm.currentWindowMetrics.windowInsets.displayCutout }.getOrNull()
            val rect = cutout?.boundingRectTop
            val dm = resources.displayMetrics
            x = (if (rect != null && !rect.isEmpty) rect.centerX() - dm.widthPixels / 2 else 0) + (s.islandOffsetX * dm.density).toInt()
            y = ((rect?.top ?: 0) + (6 + s.islandOffsetY) * dm.density).toInt().coerceAtLeast(0)
        }
        val v = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@DynamicIslandService)
            setViewTreeSavedStateRegistryOwner(this@DynamicIslandService)
            setContent { Island(this@DynamicIslandService) }
        }
        runCatching { wm.addView(v, lp); view = v; params = lp }.onFailure { stopSelf() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val hide = AppGraph.get(this).settings.settings.value.islandHideInLandscape && newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        view?.visibility = if (hide) android.view.View.GONE else android.view.View.VISIBLE
    }

    override fun onBind(intent: Intent): IBinder? { super.onBind(intent); return null }

    override fun onDestroy() {
        view?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        view = null
        super.onDestroy()
    }

    companion object {
        fun start(ctx: Context) {
            if (!Settings.canDrawOverlays(ctx)) return
            runCatching { androidx.core.content.ContextCompat.startForegroundService(ctx, Intent(ctx, DynamicIslandService::class.java)) }
        }
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, DynamicIslandService::class.java)) }
    }
}

private sealed interface Activity {
    data class Media(val title: String, val artist: String, val playing: Boolean) : Activity
    data class Charging(val level: Int) : Activity
    data class Timer(val remaining: Long) : Activity
    data class Stopwatch(val elapsed: Long) : Activity
    data class Progress(val n: LauncherNotification) : Activity
    data class Alert(val n: LauncherNotification) : Activity
}

@Composable
private fun Island(ctx: Context) {
    val g = AppGraph.get(ctx)
    val s by g.settings.settings.collectAsStateWithLifecycle()
    LaunchedEffect(s.islandEnabled) { if (!s.islandEnabled) DynamicIslandService.stop(ctx) }
    val media by g.media.media.collectAsStateWithLifecycle()
    val notifs by g.notifications.active.collectAsStateWithLifecycle()
    val latest by g.notifications.latest.collectAsStateWithLifecycle()
    val timer by g.timers.timer.collectAsStateWithLifecycle()
    val sw by g.timers.stopwatch.collectAsStateWithLifecycle()
    val battery by rememberBattery()
    val now by rememberNow(500)
    var expanded by remember { mutableStateOf(false) }
    var index by remember { mutableIntStateOf(0) }
    var chargeFlashUntil by remember { mutableStateOf(0L) }
    var lastCharging by remember { mutableStateOf(battery.charging) }
    LaunchedEffect(battery.charging) { if (battery.charging && !lastCharging) chargeFlashUntil = System.currentTimeMillis() + 4000; lastCharging = battery.charging }
    var alertUntil by remember { mutableStateOf(0L) }
    LaunchedEffect(latest) { if (latest != null) { alertUntil = System.currentTimeMillis() + 3500; delay(3600); g.notifications.clearLatest() } }

    val list = buildList {
        val m = media
        if (s.islandMedia && m != null && (m.isPlaying || m.title.isNotBlank())) add(Activity.Media(m.title, m.artist, m.isPlaying))
        if (s.islandTimers && timer.active) add(Activity.Timer(timer.remaining(now)))
        if (s.islandTimers && sw.running) add(Activity.Stopwatch(sw.elapsed(now)))
        if (s.islandProgress) notifs.filter { it.hasProgress || it.category == Notification.CATEGORY_NAVIGATION || (s.islandCalls && it.category == Notification.CATEGORY_CALL) }.take(2).forEach { add(Activity.Progress(it)) }
        if (s.islandCharging && (now < chargeFlashUntil || (battery.level <= 15 && !battery.charging))) add(0, Activity.Charging(battery.level))
        val l = latest
        if (s.islandNotifications && l != null && now < alertUntil && !l.hasProgress) add(0, Activity.Alert(l))
    }
    val current = list.getOrNull(index.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
    val shape = RoundedCornerShape(if (expanded) 32.dp else s.islandCorner.dp)
    Box(
        Modifier.padding(6.dp)
            .then(if (s.islandGlow && current != null) Modifier.shadow(12.dp, shape, ambientColor = Color(0xFF0A84FF), spotColor = Color(0xFF0A84FF)) else Modifier)
            .clip(shape).background(Color.Black)
            .animateContentSize(spring(dampingRatio = 0.7f, stiffness = 400f))
            .pointerInput(list.size) {
                detectTapGestures(
                    onTap = {
                        when (val c = current) {
                            is Activity.Media -> g.media.openApp()
                            is Activity.Progress -> g.notifications.open(c.n)
                            is Activity.Alert -> g.notifications.open(c.n)
                            else -> expanded = !expanded
                        }
                    },
                    onLongPress = { expanded = !expanded },
                )
            }
            .pointerInput(list.size) {
                detectHorizontalDragGestures { _, d ->
                    if (list.size > 1 && kotlin.math.abs(d) > 12) index = ((index + if (d < 0) 1 else -1) + list.size) % list.size
                    else if (list.size == 1 && kotlin.math.abs(d) > 24 && current is Activity.Alert) g.notifications.clearLatest()
                }
            },
    ) {
        if (current == null) { Box(Modifier.width(s.islandWidth.dp).height(s.islandHeight.dp)); return@Box }
        if (!expanded) Row(Modifier.widthIn(min = s.islandWidth.dp).height(s.islandHeight.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            when (current) {
                is Activity.Media -> { ArtOrDot(g); Spacer(Modifier.width(30.dp)); if (s.islandWaveform && current.playing) Waveform() }
                is Activity.Charging -> { Text("⚡", color = Color(0xFF30D158)); Spacer(Modifier.width(30.dp)); Text("${current.level}%", color = if (current.level <= 15) Color(0xFFFF453A) else Color(0xFF30D158), fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                is Activity.Timer -> { Text("⏱", color = Color(0xFFFF9F0A)); Spacer(Modifier.width(30.dp)); Text(formatClock(current.remaining), color = Color(0xFFFF9F0A), fontSize = 13.sp) }
                is Activity.Stopwatch -> { Text("⏱", color = Color.White); Spacer(Modifier.width(30.dp)); Text(formatClock(current.elapsed), color = Color.White, fontSize = 13.sp) }
                is Activity.Progress -> { Text(current.n.appLabel.take(10), color = Color.White, fontSize = 12.sp); Spacer(Modifier.width(30.dp)); Text(if (current.n.progressMax > 0) "${current.n.progress * 100 / current.n.progressMax}%" else "•", color = Color(0xFF0A84FF), fontSize = 12.sp) }
                is Activity.Alert -> { Text(current.n.appLabel.take(12), color = Color.White, fontSize = 12.sp, maxLines = 1); Spacer(Modifier.width(20.dp)); Text(current.n.title.take(18), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1) }
            }
        } else Column(Modifier.width(320.dp).padding(16.dp)) {
            when (current) {
                is Activity.Media -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val art = g.media.media.value?.art
                        if (art != null) Image(remember(art) { art.asImageBitmap() }, null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(current.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(current.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1)
                        }
                        if (s.islandWaveform && current.playing) Waveform()
                    }
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        Text("⏮", color = Color.White, fontSize = 24.sp, modifier = Modifier.pointerInput(Unit) { detectTapGestures { g.media.previous() } })
                        Text(if (current.playing) "⏸" else "▶", color = Color.White, fontSize = 24.sp, modifier = Modifier.pointerInput(Unit) { detectTapGestures { g.media.playPause() } })
                        Text("⏭", color = Color.White, fontSize = 24.sp, modifier = Modifier.pointerInput(Unit) { detectTapGestures { g.media.next() } })
                    }
                }
                is Activity.Timer -> Text("Timer · ${formatClock(current.remaining)}", color = Color(0xFFFF9F0A), fontSize = 22.sp)
                is Activity.Stopwatch -> Text("Stopwatch · ${formatClock(current.elapsed, true)}", color = Color.White, fontSize = 22.sp)
                is Activity.Charging -> Text("Battery ${current.level}%" + if (battery.charging) " · charging" else " · low", color = Color(0xFF30D158), fontSize = 20.sp)
                is Activity.Progress -> { Text(current.n.appLabel, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp); Text(current.n.title, color = Color.White, fontWeight = FontWeight.SemiBold); Text(current.n.text, color = Color.White, fontSize = 13.sp, maxLines = 2) }
                is Activity.Alert -> { Text(current.n.appLabel, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp); Text(current.n.title, color = Color.White, fontWeight = FontWeight.SemiBold); Text(current.n.text, color = Color.White, fontSize = 13.sp, maxLines = 3) }
            }
            if (list.size > 1) Text("${index + 1} / ${list.size} · swipe for more", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun ArtOrDot(g: AppGraph) {
    val art = g.media.media.value?.art
    if (art != null) Image(remember(art) { art.asImageBitmap() }, null, Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
    else Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF30D158)))
}

@Composable
private fun Waveform() {
    val inf = rememberInfiniteTransition(label = "wave")
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(5) { i ->
            val h by inf.animateFloat(4f, 16f, infiniteRepeatable(tween(300 + i * 90), RepeatMode.Reverse), label = "bar$i")
            Box(Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFFF375F)))
        }
    }
}

@Suppress("unused") private val keep = listOf(Lifecycle.State.CREATED, LifecycleRegistry::class)
