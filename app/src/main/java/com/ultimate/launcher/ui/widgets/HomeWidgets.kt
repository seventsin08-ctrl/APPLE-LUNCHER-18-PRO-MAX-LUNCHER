package com.ultimate.launcher.ui.widgets

import android.content.ContentUris
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.data.db.ItemEntity
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.data.db.NoteEntity
import com.ultimate.launcher.data.search.Calculator
import com.ultimate.launcher.data.settings.LauncherJson
import com.ultimate.launcher.ui.common.AppIconImage
import com.ultimate.launcher.ui.common.DeviceInfo
import com.ultimate.launcher.ui.common.rememberBattery
import com.ultimate.launcher.ui.common.rememberNow
import com.ultimate.launcher.ui.home.CoordsRef
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.home.iconGestures
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

fun parseConfig(json: String?): WidgetConfig = json?.let { runCatching { LauncherJson.decodeFromString(WidgetConfig.serializer(), it) }.getOrNull() } ?: WidgetConfig()
fun encodeConfig(c: WidgetConfig): String = LauncherJson.encodeToString(WidgetConfig.serializer(), c)

/** Entry point used by the home grid for widget-type items. */
@Composable
fun HomeWidget(
    vm: LauncherViewModel,
    item: ItemEntity,
    all: List<ItemEntity>,
    cellW: Dp,
    cellH: Dp,
    ref: CoordsRef,
    longPress: (Offset, Offset) -> Unit,
) {
    val gestures = Modifier.iconGestures(item.id, vm.editMode, ref, onTap = {}, onLongPress = longPress)
    when (item.type) {
        ItemType.APP_WIDGET -> NativeWidget(vm, item, ref, longPress)
        ItemType.STACK -> WidgetStack(vm, item, all, cellW, cellH, gestures)
        else -> Box(Modifier.fillMaxSize().then(gestures)) { CustomWidget(vm, item, Modifier.fillMaxSize()) }
    }
}

@Composable
fun NativeWidget(vm: LauncherViewModel, item: ItemEntity, ref: CoordsRef, longPress: (Offset, Offset) -> Unit) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val info = remember(item.appWidgetId) { vm.g.widgets.info(item.appWidgetId) }
    var lastDown by remember { mutableStateOf(Offset.Zero) }
    if (info == null) {
        GlassSurface(Modifier.fillMaxSize()) {
            Text("Widget unavailable\nLong-press to remove", color = LocalLauncherTheme.current.secondaryText, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(8.dp))
        }
        return
    }
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.firstOrNull()?.let { lastDown = it.position } } }
        },
    ) {
        AndroidView(
            factory = { c ->
                (vm.g.widgets.host.createView(c.applicationContext, item.appWidgetId, info) as LongPressWidgetHostView).apply {
                    setAppWidget(item.appWidgetId, info)
                }
            },
            update = { v ->
                v.onLongPress = {
                    val coords = ref.coords
                    if (coords != null && coords.isAttached) longPress(coords.localToRoot(lastDown), coords.localToRoot(Offset.Zero))
                }
            },
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).onSizeChanged { sz ->
                val v = vm.g.widgets.host
                @Suppress("UNUSED_VARIABLE") val unused = v
            },
        )
        LaunchedEffect(item.spanX, item.spanY, item.appWidgetId) {
            // Tell the provider its size so it can choose a responsive layout.
            val wDp = with(density) { (vm.drag.cellW * item.spanX).toDp().value.toInt() }
            val hDp = with(density) { (vm.drag.cellH * item.spanY).toDp().value.toInt() }
            runCatching {
                val opts = vm.g.widgets.manager.getAppWidgetOptions(item.appWidgetId)
                opts.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
                opts.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
                opts.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp)
                opts.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
                vm.g.widgets.manager.updateAppWidgetOptions(item.appWidgetId, opts)
            }
        }
        if (vm.editMode) {
            // In edit mode the widget's own content is not interactive; this layer handles drag.
            Box(Modifier.fillMaxSize().iconGestures(item.id, true, ref, onTap = {}, onLongPress = longPress))
        }
    }
    @Suppress("UNUSED_EXPRESSION") ctx
}

/** Smart Stack / manual stack: vertical pager of child widgets with dots and optional rotation. */
@Composable
fun WidgetStack(vm: LauncherViewModel, item: ItemEntity, all: List<ItemEntity>, cellW: Dp, cellH: Dp, gestures: Modifier) {
    val children = all.filter { it.container == item.id }.sortedBy { it.rank }
    if (children.isEmpty()) { GlassSurface(Modifier.fillMaxSize().then(gestures)) {}; return }
    val state = rememberPagerState { children.size }
    val smart = item.widgetKind == "SMART"
    LaunchedEffect(smart, children.size) {
        if (!smart || children.size < 2) return@LaunchedEffect
        // Pick the most relevant widget for the time of day, then rotate slowly.
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val preferred = when (h) { in 5..10 -> listOf("AT_A_GLANCE", "AGENDA", "WEATHER"); in 11..17 -> listOf("CALENDAR", "TODO", "NOTES"); else -> listOf("MUSIC", "BATTERY", "NOTES") }
        val idx = children.indexOfFirst { it.widgetKind in preferred }
        if (idx >= 0) state.scrollToPage(idx)
        while (true) { delay(20_000); state.animateScrollToPage((state.currentPage + 1) % children.size) }
    }
    Box(Modifier.fillMaxSize().then(gestures)) {
        VerticalPager(state, Modifier.fillMaxSize(), userScrollEnabled = !vm.editMode) { page ->
            val c = children[page]
            Box(Modifier.fillMaxSize()) {
                if (c.type == ItemType.APP_WIDGET) NativeWidget(vm, c, CoordsRef(), { _, _ -> }) else CustomWidget(vm, c, Modifier.fillMaxSize())
            }
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(children.size) { i -> Box(Modifier.size(4.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == state.currentPage) 0.95f else 0.35f))) }
        }
    }
}

/** Frame applying per-widget opacity, corner radius and background. */
@Composable
fun WidgetFrame(cfg: WidgetConfig, modifier: Modifier = Modifier, defaultBg: Color? = null, content: @Composable () -> Unit) {
    val t = LocalLauncherTheme.current
    val shape = RoundedCornerShape(cfg.corner.dp)
    val bg = if (cfg.background != 0L) Color(cfg.background) else defaultBg
    if (bg != null) {
        Box(modifier.clip(shape).background(bg.copy(alpha = bg.alpha * cfg.opacity))) { content() }
    } else {
        GlassSurface(modifier, shape = shape, tint = t.glassTint.copy(alpha = t.glassTint.alpha * cfg.opacity)) { content() }
    }
}

@Composable
fun wText(cfg: WidgetConfig): Color { val t = LocalLauncherTheme.current; return if (cfg.textColor != 0L) Color(cfg.textColor) else t.text }

@Composable
fun CustomWidget(vm: LauncherViewModel, item: ItemEntity, modifier: Modifier) {
    val cfg = remember(item.config) { parseConfig(item.config) }
    val kind = item.widgetKind ?: "TEXT"
    val ctx = LocalContext.current
    when (kind) {
        "SPACER" -> Box(modifier.then(if (vm.editMode) Modifier.border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(16.dp)) else Modifier))
        "IMAGE" -> ImageWidget(vm, item, cfg, modifier, framed = false)
        "PHOTO" -> WidgetFrame(cfg, modifier) { ImageWidget(vm, item, cfg, Modifier.fillMaxSize(), framed = true) }
        "SLIDESHOW" -> WidgetFrame(cfg, modifier) { SlideshowWidget(vm, item, cfg) }
        "STICKY" -> WidgetFrame(cfg, modifier, defaultBg = Color(0xFFFFE066)) {
            Text(cfg.text.ifBlank { "Tap and hold › Edit widget to write a note" }, color = if (cfg.textColor != 0L) Color(cfg.textColor) else Color(0xFF3A2E00), fontSize = 15.sp, modifier = Modifier.padding(14.dp))
        }
        else -> WidgetFrame(cfg, modifier) {
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                when (kind) {
                    "CLOCK_ANALOG" -> AnalogClock(cfg, Modifier.align(Alignment.Center))
                    "CLOCK_DIGITAL" -> DigitalClock(cfg, item.spanY >= 2)
                    "FLIP_CLOCK" -> FlipClock(cfg)
                    "WORLD_CLOCK" -> WorldClock(cfg)
                    "CALENDAR" -> MonthCalendar(cfg, item.spanX >= 4)
                    "AGENDA" -> Agenda(cfg, today = false)
                    "SCHEDULE" -> Agenda(cfg, today = true)
                    "AT_A_GLANCE" -> AtAGlance(vm, cfg)
                    "WEATHER" -> WeatherWidget(vm, cfg)
                    "BATTERY" -> BatteryWidget(cfg, item.spanX >= 2)
                    "CHARGING" -> ChargingWidget(cfg)
                    "STORAGE" -> { val (u, t) = remember { DeviceInfo.storage() }; MeterWidget(cfg, "Storage", u.toFloat() / t, "${DeviceInfo.formatBytes(u)} of ${DeviceInfo.formatBytes(t)}") }
                    "MEMORY" -> { val now by rememberNow(5000); val (u, t) = remember(now) { DeviceInfo.memory(ctx) }; MeterWidget(cfg, "Memory", u.toFloat() / t, "${DeviceInfo.formatBytes(u)} of ${DeviceInfo.formatBytes(t)}") }
                    "DEVICE_INFO" -> DeviceInfoWidget(cfg)
                    "CPU" -> CpuWidget(cfg)
                    "NETWORK" -> { val now by rememberNow(5000); val label = remember(now) { vm.g.controls.networkLabel() }; LabelValue(cfg, "Network", label) }
                    "MUSIC" -> MusicWidget(vm, cfg)
                    "NOTES" -> NotesWidget(vm, cfg)
                    "TODO" -> TodoWidget(vm, cfg)
                    "REMINDERS" -> RemindersWidget(vm, cfg)
                    "HABITS" -> HabitsWidget(vm, cfg)
                    "COUNTDOWN" -> CountdownWidget(cfg)
                    "TIMER" -> TimerWidget(vm, cfg)
                    "STOPWATCH" -> StopwatchWidget(vm, cfg)
                    "CALCULATOR" -> CalculatorWidget(cfg)
                    "SCREEN_TIME" -> ScreenTimeWidget(vm, cfg)
                    "SHORTCUTS" -> AppsRowWidget(vm, cfg, cfg.apps.mapNotNull { vm.appMap.value[it] }, "Hold › Edit widget to choose apps")
                    "FREQUENT" -> AppsRowWidget(vm, cfg, vm.apps.collectAsState().value.filter { !it.hidden && it.launchCount > 0 }.sortedByDescending { it.launchCount }.take(8), "Apps you open often appear here")
                    "SUGGESTIONS" -> SuggestionsWidget(vm, cfg)
                    "CONTACTS" -> ContactsWidget(vm, cfg)
                    "QUICK_SETTINGS" -> QuickSettingsWidget(vm, cfg)
                    "FLASHLIGHT" -> FlashlightWidget(vm)
                    "QUOTE" -> QuoteWidget(cfg)
                    "TEXT" -> Text(cfg.text.ifBlank { "Your text" }, color = wText(cfg), fontSize = if (item.spanY >= 2) 22.sp else 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center), textAlign = TextAlign.Center)
                    "DESIGNED" -> DesignedWidget(vm, cfg)
                    else -> Text(kind, color = wText(cfg))
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------------- clocks

@Composable
fun AnalogClock(cfg: WidgetConfig, modifier: Modifier = Modifier) {
    val now by rememberNow(if (cfg.showSeconds) 1000 else 15_000)
    val t = LocalLauncherTheme.current
    val c = Calendar.getInstance().apply { timeInMillis = now }
    val h = c.get(Calendar.HOUR) + c.get(Calendar.MINUTE) / 60f
    val m = c.get(Calendar.MINUTE) + c.get(Calendar.SECOND) / 60f
    val sec = c.get(Calendar.SECOND)
    val fg = wText(cfg)
    Canvas(modifier.fillMaxSize().aspectRatio(1f)) {
        val r = size.minDimension / 2
        val center = Offset(size.width / 2, size.height / 2)
        drawCircle(fg.copy(alpha = 0.08f), r)
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90)
            val len = if (i % 5 == 0) r * 0.12f else r * 0.05f
            val start = Offset(center.x + (r - len) * cos(a).toFloat(), center.y + (r - len) * sin(a).toFloat())
            val end = Offset(center.x + r * 0.96f * cos(a).toFloat(), center.y + r * 0.96f * sin(a).toFloat())
            drawLine(fg.copy(alpha = if (i % 5 == 0) 0.9f else 0.35f), start, end, strokeWidth = if (i % 5 == 0) r * 0.025f else r * 0.012f, cap = StrokeCap.Round)
        }
        rotate(h * 30f, center) { drawLine(fg, center, Offset(center.x, center.y - r * 0.5f), strokeWidth = r * 0.07f, cap = StrokeCap.Round) }
        rotate(m * 6f, center) { drawLine(fg, center, Offset(center.x, center.y - r * 0.78f), strokeWidth = r * 0.045f, cap = StrokeCap.Round) }
        if (cfg.showSeconds) rotate(sec * 6f, center) { drawLine(t.accent, Offset(center.x, center.y + r * 0.15f), Offset(center.x, center.y - r * 0.85f), strokeWidth = r * 0.02f, cap = StrokeCap.Round) }
        drawCircle(t.accent, r * 0.05f, center)
    }
}

@Composable
fun DigitalClock(cfg: WidgetConfig, large: Boolean) {
    val now by rememberNow(if (cfg.showSeconds) 1000 else 10_000)
    val t = LocalLauncherTheme.current
    val fmt = remember { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (cfg.showSeconds) SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(now)) else fmt.format(Date(now)), color = wText(cfg), fontSize = if (large) 52.sp else 30.sp, fontWeight = FontWeight.Light, fontFamily = if (t.dotMatrix) FontFamily.Monospace else FontFamily.Default)
        Text(SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(now)), color = wText(cfg).copy(alpha = 0.75f), fontSize = 13.sp)
    }
}

@Composable
fun FlipClock(cfg: WidgetConfig) {
    val now by rememberNow(1000)
    val s = SimpleDateFormat("HHmm", Locale.getDefault()).format(Date(now))
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        s.forEachIndexed { i, ch ->
            if (i == 2) Text(":", color = wText(cfg), fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.weight(1f).fillMaxHeight(0.85f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1C1C1E)), contentAlignment = Alignment.Center) {
                AnimatedContent(ch, transitionSpec = { slideInVertically { -it } togetherWith slideOutVertically { it } }, label = "flip") { c ->
                    Text(c.toString(), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black.copy(alpha = 0.6f)))
            }
        }
    }
}

@Composable
fun WorldClock(cfg: WidgetConfig) {
    val now by rememberNow(30_000)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        cfg.zones.take(4).forEach { z ->
            val tz = TimeZone.getTimeZone(z)
            val f = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = tz }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(z.substringAfterLast('/').replace('_', ' '), color = wText(cfg), fontSize = 14.sp)
                Text(f.format(Date(now)), color = wText(cfg), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ----------------------------------------------------------------------------------- calendar

@Composable
fun MonthCalendar(cfg: WidgetConfig, wide: Boolean) {
    val now by rememberNow(60_000)
    val ctx = LocalContext.current
    val t = LocalLauncherTheme.current
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val month = SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time)
    val first = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val offset = (first.get(Calendar.DAY_OF_WEEK) - first.firstDayOfWeek + 7) % 7
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val fg = wText(cfg)
    Column(Modifier.fillMaxSize().clickable {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also { ContentUris.appendId(it, now) }.build()
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }) {
        Text(month.uppercase(), color = Color(0xFFFF453A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (!wide && cfg.text != "grid") {
            Text(SimpleDateFormat("EEEE", Locale.getDefault()).format(cal.time), color = fg.copy(alpha = 0.7f), fontSize = 12.sp)
        }
        val weeks = (offset + days + 6) / 7
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) {
            for (w in 0 until weeks) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (d in 0 until 7) {
                        val day = w * 7 + d - offset + 1
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (day in 1..days) {
                                val isToday = day == today
                                Box(Modifier.size(18.dp).clip(CircleShape).background(if (isToday) Color(0xFFFF453A) else Color.Transparent), contentAlignment = Alignment.Center) {
                                    Text(day.toString(), color = if (isToday) Color.White else fg, fontSize = 9.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }
        }
        @Suppress("UNUSED_EXPRESSION") t
    }
}

@Composable
fun PermissionPrompt(cfg: WidgetConfig, text: String, perm: String, vm: LauncherViewModel) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = wText(cfg), fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text("Allow", color = LocalLauncherTheme.current.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { vm.host?.requestPermissions(arrayOf(perm)) {} }.padding(6.dp))
    }
}

@Composable
fun Agenda(cfg: WidgetConfig, today: Boolean) {
    val ctx = LocalContext.current
    if (!DeviceInfo.has(ctx, android.Manifest.permission.READ_CALENDAR)) { Text("Allow calendar access in Settings › Permissions", color = wText(cfg).copy(alpha = 0.75f), fontSize = 12.sp); return }
    val now by rememberNow(60_000)
    val events by produceState(emptyList<com.ultimate.launcher.ui.common.CalEvent>(), now) {
        value = withContext(Dispatchers.IO) {
            if (today) DeviceInfo.todayRange().let { DeviceInfo.events(ctx, it.first, it.second) } else DeviceInfo.events(ctx, now, now + 7 * 86_400_000L, 6)
        }
    }
    val fmt = remember { SimpleDateFormat("EEE HH:mm", Locale.getDefault()) }
    Column(Modifier.fillMaxSize()) {
        Text(if (today) "Today" else "Up Next", color = Color(0xFFFF453A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        if (events.isEmpty()) Text("No upcoming events", color = wText(cfg).copy(alpha = 0.7f), fontSize = 13.sp)
        events.forEach { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) {
                Box(Modifier.width(3.dp).height(30.dp).background(Color(e.color or 0xFF000000.toInt()), RoundedCornerShape(2.dp)))
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(e.title, color = wText(cfg), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (e.allDay) "All day" else fmt.format(Date(e.begin)), color = wText(cfg).copy(alpha = 0.7f), fontSize = 11.sp)
                }
            }
        }
    }
}

/** Agenda without a view model (used by StandBy). */
@Composable
fun AgendaPlain() {
    val ctx = LocalContext.current
    val now by rememberNow(60_000)
    val events by produceState(emptyList<com.ultimate.launcher.ui.common.CalEvent>(), now) { value = withContext(Dispatchers.IO) { DeviceInfo.events(ctx, now, now + 2 * 86_400_000L, 6) } }
    Column {
        Text("Up Next", color = Color(0xFFFF453A), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (events.isEmpty()) Text("No upcoming events (or calendar access not allowed)", color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
        events.forEach { e -> Text(SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(e.begin)) + "  " + e.title, color = Color.White, fontSize = 22.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
fun AtAGlance(vm: LauncherViewModel, cfg: WidgetConfig) {
    val ctx = LocalContext.current
    val now by rememberNow(60_000)
    val battery by rememberBattery()
    val weather by vm.g.weather.weather.collectAsStateWithLifecycle()
    val s = LocalSettings.current
    val next by produceState<com.ultimate.launcher.ui.common.CalEvent?>(null, now) { value = withContext(Dispatchers.IO) { DeviceInfo.events(ctx, now, now + 86_400_000L, 1).firstOrNull() } }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(now)), color = wText(cfg), fontSize = 20.sp, fontWeight = FontWeight.Medium)
        val parts = buildList {
            weather?.let { add("${tempString(it.tempC, s.weatherCelsius)} ${it.description}") }
            add("${battery.level}%" + if (battery.charging) " ⚡" else "")
            next?.let { add(it.title + " · " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.begin))) }
        }
        Text(parts.joinToString("  ·  "), color = wText(cfg).copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

fun tempString(c: Double, celsius: Boolean) = if (celsius) "${c.toInt()}°" else "${(c * 9 / 5 + 32).toInt()}°"

@Composable
fun WeatherWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val s = LocalSettings.current
    val w by vm.g.weather.weather.collectAsStateWithLifecycle()
    val err by vm.g.weather.error.collectAsStateWithLifecycle()
    LaunchedEffect(s.weatherEnabled, s.weatherLat, s.weatherLon) {
        if (!s.weatherEnabled) return@LaunchedEffect
        val loc = if (!s.weatherLat.isNaN()) s.weatherLat to s.weatherLon else vm.g.weather.lastKnownLocation()
        if (loc != null) vm.g.weather.refresh(loc.first, loc.second)
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        if (!s.weatherEnabled) {
            Text("Weather", color = wText(cfg), fontWeight = FontWeight.SemiBold)
            Text("Off by default. Enable it in Settings › Widgets (uses open-meteo.com).", color = wText(cfg).copy(alpha = 0.75f), fontSize = 12.sp)
        } else if (w == null) {
            Text("Weather", color = wText(cfg), fontWeight = FontWeight.SemiBold)
            Text(err ?: "Waiting for location…", color = wText(cfg).copy(alpha = 0.75f), fontSize = 12.sp)
        } else {
            val x = w!!
            Text(tempString(x.tempC, s.weatherCelsius), color = wText(cfg), fontSize = 40.sp, fontWeight = FontWeight.Light)
            Column {
                Text(x.description, color = wText(cfg), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("H:${tempString(x.highC, s.weatherCelsius)} L:${tempString(x.lowC, s.weatherCelsius)}", color = wText(cfg).copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }
    }
}

// ----------------------------------------------------------------------------------- device

@Composable
fun BatteryWidget(cfg: WidgetConfig, large: Boolean) {
    val b by rememberBattery()
    val t = LocalLauncherTheme.current
    val color = when { b.charging -> Color(0xFF30D158); b.level <= 20 -> Color(0xFFFF453A); else -> t.accent }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(if (large) 70.dp else 44.dp)) {
                drawCircle(color.copy(alpha = 0.2f), style = Stroke(size.minDimension * 0.1f))
                drawArc(color, -90f, 360f * b.level / 100f, false, style = Stroke(size.minDimension * 0.1f, cap = StrokeCap.Round))
            }
            if (b.charging) Icon(Icons.Rounded.Bolt, "Charging", tint = color, modifier = Modifier.size(20.dp))
        }
        if (large) Column {
            Text("${b.level}%", color = wText(cfg), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text(if (b.charging) "Charging" else "${b.temperature}°C", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
        }
    }
}

@Composable
fun ChargingWidget(cfg: WidgetConfig) {
    val b by rememberBattery()
    val inf = rememberInfiniteTransition(label = "charge")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Restart), label = "wave")
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            val level = b.level / 100f
            val top = size.height * (1 - level)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, size.height); lineTo(0f, top)
                var x = 0f
                while (x <= size.width) { lineTo(x, top + 6f * sin((x / size.width * 6.28f) + phase * 6.28f)); x += 6f }
                lineTo(size.width, size.height); close()
            }
            drawPath(path, Brush.verticalGradient(listOf(Color(0xFF30D158), Color(0xFF0A84FF))))
        }
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${b.level}%", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(if (b.charging) "Charging" else "Not charging", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
    }
}

@Composable
fun MeterWidget(cfg: WidgetConfig, title: String, fraction: Float, detail: String) {
    val t = LocalLauncherTheme.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = wText(cfg), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text("${(fraction * 100).toInt()}%", color = wText(cfg), fontSize = 28.sp, fontWeight = FontWeight.Light)
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(wText(cfg).copy(alpha = 0.15f))) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp).clip(CircleShape).background(t.accent))
        }
        Text(detail, color = wText(cfg).copy(alpha = 0.75f), fontSize = 11.sp)
    }
}

@Composable
fun LabelValue(cfg: WidgetConfig, label: String, value: String) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(label, color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
        Text(value, color = wText(cfg), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun DeviceInfoWidget(cfg: WidgetConfig) {
    val ctx = LocalContext.current
    val dm = ctx.resources.displayMetrics
    val rate = remember { runCatching { ctx.display?.refreshRate ?: 60f }.getOrDefault(60f) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        Text("${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}", color = wText(cfg), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
        Text("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", color = wText(cfg).copy(alpha = 0.8f), fontSize = 12.sp)
        Text("${dm.widthPixels}×${dm.heightPixels} · ${dm.densityDpi} dpi · ${rate.toInt()} Hz", color = wText(cfg).copy(alpha = 0.8f), fontSize = 12.sp)
    }
}

@Composable
fun CpuWidget(cfg: WidgetConfig) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        Text("Processor", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
        Text("${Runtime.getRuntime().availableProcessors()} cores", color = wText(cfg), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE, color = wText(cfg).copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1)
        Text(Build.SUPPORTED_ABIS.firstOrNull() ?: "", color = wText(cfg).copy(alpha = 0.6f), fontSize = 11.sp)
    }
}

// ----------------------------------------------------------------------------------- media

@Composable
fun MusicWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val media by vm.g.media.media.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.g.media.refresh() }
    val m = media
    if (m == null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Text("Not Playing", color = wText(cfg), fontWeight = FontWeight.SemiBold)
            Text(if (vm.g.notifications.isAccessGranted()) "Play something to see it here" else "Allow notification access to show media", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
        }
        return
    }
    Row(Modifier.fillMaxSize().clickable { vm.g.media.openApp() }, verticalAlignment = Alignment.CenterVertically) {
        val art = remember(m.art) { m.art?.asImageBitmap() }
        if (art != null) Image(art, null, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        else Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Color.Gray.copy(alpha = 0.3f)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(m.title, color = wText(cfg), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.artist, color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = wText(cfg), modifier = Modifier.size(32.dp).clickable { vm.g.media.previous() })
                Icon(if (m.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = wText(cfg), modifier = Modifier.size(32.dp).clickable { vm.g.media.playPause() })
                Icon(Icons.Rounded.SkipNext, "Next", tint = wText(cfg), modifier = Modifier.size(32.dp).clickable { vm.g.media.next() })
            }
        }
    }
}

@Composable
fun rememberImage(path: String, maxPx: Int = 1024): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(null, path) {
        value = if (path.isEmpty()) null else withContext(Dispatchers.IO) {
            runCatching {
                val p = path.removePrefix("file:")
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(p, o)
                var sample = 1
                while (o.outWidth / (sample * 2) >= maxPx) sample *= 2
                BitmapFactory.decodeFile(p, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bmp
}

@Composable
fun ImageWidget(vm: LauncherViewModel, item: ItemEntity, cfg: WidgetConfig, modifier: Modifier, framed: Boolean) {
    val img = rememberImage(cfg.image)
    Box(modifier.clip(RoundedCornerShape(if (framed) 0.dp else cfg.corner.dp)).clickable(enabled = cfg.image.isEmpty()) { pickInto(vm, item, cfg, multiple = false) }) {
        if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text("Tap to choose a photo", color = wText(cfg), fontSize = 12.sp, modifier = Modifier.align(Alignment.Center), textAlign = TextAlign.Center)
    }
}

fun pickInto(vm: LauncherViewModel, item: ItemEntity, cfg: WidgetConfig, multiple: Boolean) {
    vm.host?.pickImage { uri ->
        vm.viewModelScopeLaunch {
            val path = vm.g.wallpaper.importImage(uri, "widget-${item.id}-${System.currentTimeMillis()}.jpg") ?: return@viewModelScopeLaunch
            val n = if (multiple) cfg.copy(images = cfg.images + path) else cfg.copy(image = path)
            vm.updateItem(item.copy(config = encodeConfig(n)))
        }
    }
}

@Composable
fun SlideshowWidget(vm: LauncherViewModel, item: ItemEntity, cfg: WidgetConfig) {
    val now by rememberNow((cfg.intervalSec.coerceAtLeast(3) * 1000).toLong())
    if (cfg.images.isEmpty()) {
        Box(Modifier.fillMaxSize().clickable { pickInto(vm, item, cfg, multiple = true) }) {
            Text("Tap to add photos", color = wText(cfg), fontSize = 12.sp, modifier = Modifier.align(Alignment.Center))
        }
        return
    }
    val idx = ((now / 1000 / cfg.intervalSec.coerceAtLeast(3)) % cfg.images.size).toInt()
    val img = rememberImage(cfg.images[idx])
    AnimatedContent(img, label = "slide") { b -> if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Box(Modifier.fillMaxSize()) }
}

// ----------------------------------------------------------------------------------- productivity

@Composable
fun NotesWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val list = notes.filter { it.kind == "NOTE" || it.kind == "STICKY" }.take(3)
    Column(Modifier.fillMaxSize().clickable { vm.host?.openTools("notes") }) {
        Text("Notes", color = Color(0xFFFFD60A), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (list.isEmpty()) Text("No notes yet. Tap to write one.", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
        list.forEach { n ->
            Text(n.title.ifBlank { n.body.lineSequence().firstOrNull() ?: "" }, color = wText(cfg), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun TodoWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val list = notes.filter { it.kind == "TODO" }.take(6)
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("To-Do", color = Color(0xFF0A84FF), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.Add, "Add task", tint = wText(cfg), modifier = Modifier.size(22.dp).clickable { vm.host?.openTools("todo") })
        }
        if (list.isEmpty()) Text("All done!", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
        list.forEach { n -> TodoRow(n, cfg) { vm.saveNote(n.copy(done = !n.done)) } }
    }
}

@Composable
fun TodoRow(n: NoteEntity, cfg: WidgetConfig, toggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = toggle).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (n.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (n.done) "Done" else "Not done", tint = if (n.done) Color(0xFF30D158) else wText(cfg).copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(n.title, color = wText(cfg).copy(alpha = if (n.done) 0.5f else 1f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun RemindersWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val list = notes.filter { it.kind == "REMINDER" && !it.done }.sortedBy { it.dueAt }.take(4)
    val fmt = remember { SimpleDateFormat("EEE HH:mm", Locale.getDefault()) }
    Column(Modifier.fillMaxSize().clickable { vm.host?.openTools("reminders") }) {
        Text("Reminders", color = Color(0xFFFF9F0A), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (list.isEmpty()) Text("No reminders", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
        list.forEach { r -> Text("${r.title} · ${fmt.format(Date(r.dueAt))}", color = wText(cfg), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp)) }
    }
}

@Composable
fun HabitsWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val today = remember { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }
    val list = notes.filter { it.kind == "HABIT" }.take(5)
    Column(Modifier.fillMaxSize()) {
        Text("Habits", color = Color(0xFF30D158), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (list.isEmpty()) Text("Add habits in Tools", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.clickable { vm.host?.openTools("habits") })
        list.forEach { h ->
            val doneToday = h.data.split(',').contains(today)
            TodoRow(h.copy(done = doneToday), cfg) {
                val days = h.data.split(',').filter { it.isNotBlank() }.toMutableSet()
                if (doneToday) days.remove(today) else days.add(today)
                vm.saveNote(h.copy(data = days.joinToString(",")))
            }
        }
    }
}

@Composable
fun CountdownWidget(cfg: WidgetConfig) {
    val now by rememberNow(60_000)
    val days = if (cfg.targetDate > 0) ((cfg.targetDate - now) / 86_400_000L).coerceAtLeast(0) else null
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(days?.toString() ?: "—", color = wText(cfg), fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Text(if (days != null) "days until ${cfg.text.ifBlank { SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(cfg.targetDate)) }}" else "Edit widget to set a date", color = wText(cfg).copy(alpha = 0.75f), fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

fun formatClock(ms: Long, tenths: Boolean = false): String {
    val total = ms / 1000
    val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
    val base = if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    return if (tenths) base + "." + ((ms % 1000) / 100) else base
}

@Composable
fun TimerWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val timer by vm.g.timers.timer.collectAsStateWithLifecycle()
    val now by rememberNow(if (timer.running) 250 else 60_000)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (timer.active) formatClock(timer.remaining(now)) else "Timer", color = wText(cfg), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        if (timer.active) Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (timer.running) "Pause" else "Resume", color = LocalLauncherTheme.current.accent, modifier = Modifier.clickable { if (timer.running) vm.g.timers.pauseTimer() else vm.g.timers.resumeTimer() })
            Text("Cancel", color = Color(0xFFFF453A), modifier = Modifier.clickable { vm.g.timers.cancelTimer() })
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 5, 10).forEach { m ->
                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(wText(cfg).copy(alpha = 0.12f)).clickable { vm.g.timers.startTimer(m * 60_000L) }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("${m}m", color = wText(cfg), fontSize = 13.sp)
                }
            }
        }
        if (timer.running && timer.remaining(now) == 0L) LaunchedEffect(Unit) { vm.haptic(); vm.host?.toast("Timer finished"); vm.g.timers.cancelTimer() }
    }
}

@Composable
fun StopwatchWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val sw by vm.g.timers.stopwatch.collectAsStateWithLifecycle()
    val now by rememberNow(if (sw.running) 100 else 60_000)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formatClock(sw.elapsed(now), tenths = true), color = wText(cfg), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (sw.running) "Stop" else "Start", color = LocalLauncherTheme.current.accent, modifier = Modifier.clickable { if (sw.running) vm.g.timers.pauseStopwatch() else vm.g.timers.startStopwatch() })
            Text(if (sw.running) "Lap" else "Reset", color = wText(cfg), modifier = Modifier.clickable { if (sw.running) vm.g.timers.lap() else vm.g.timers.resetStopwatch() })
        }
        sw.laps.firstOrNull()?.let { Text("Lap ${sw.laps.size}: ${formatClock(it, true)}", color = wText(cfg).copy(alpha = 0.7f), fontSize = 11.sp) }
    }
}

@Composable
fun CalculatorWidget(cfg: WidgetConfig) {
    var expr by remember { mutableStateOf("") }
    val result = remember(expr) { if (expr.isBlank()) "" else Calculator.evaluate(expr)?.let { Calculator.format(it) } ?: "" }
    Column(Modifier.fillMaxSize()) {
        Text(expr.ifEmpty { "0" }, color = wText(cfg).copy(alpha = 0.7f), fontSize = 13.sp, maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
        Text(result, color = wText(cfg), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
        val keys = listOf("7", "8", "9", "/", "4", "5", "6", "*", "1", "2", "3", "-", "C", "0", ".", "+")
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            keys.chunked(4).forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    row.forEach { k ->
                        Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(if (k in "/*-+") Color(0xFFFF9F0A) else wText(cfg).copy(alpha = 0.12f)).clickable { expr = if (k == "C") "" else expr + k }, contentAlignment = Alignment.Center) {
                            Text(k, color = wText(cfg), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScreenTimeWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val ctx = LocalContext.current
    val now by rememberNow(5 * 60_000)
    if (!DeviceInfo.hasUsageAccess(ctx)) {
        Column(Modifier.fillMaxSize().clickable { vm.host?.startIntent(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)) }, verticalArrangement = Arrangement.Center) {
            Text("Screen Time", color = wText(cfg), fontWeight = FontWeight.SemiBold)
            Text("Tap to allow usage access", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
        }
        return
    }
    val usage by produceState(emptyList<com.ultimate.launcher.ui.common.UsageEntry>(), now) { value = withContext(Dispatchers.IO) { DeviceInfo.usageToday(ctx) } }
    val total = usage.sumOf { it.millis }
    Column(Modifier.fillMaxSize()) {
        Text("Screen Time · ${DeviceInfo.formatDuration(total)}", color = wText(cfg), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        usage.take(3).forEach { u ->
            val label = vm.appMap.value.values.firstOrNull { it.packageName == u.packageName }?.label ?: u.packageName
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(label, color = wText(cfg), fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
                Text(DeviceInfo.formatDuration(u.millis), color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun AppsRowWidget(vm: LauncherViewModel, cfg: WidgetConfig, apps: List<com.ultimate.launcher.data.apps.AppInfo>, empty: String) {
    if (apps.isEmpty()) { Text(empty, color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp); return }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val perRow = (maxWidth / 64.dp).toInt().coerceAtLeast(1)
        val size = minOf(maxWidth / perRow - 12.dp, 52.dp)
        val rowsFit = (maxHeight / (size + 12.dp)).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            apps.chunked(perRow).take(rowsFit).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { a -> Box(Modifier.clickable(onClickLabel = a.label) { vm.launch(a) }) { AppIconImage(a, size) } }
                }
            }
        }
    }
}

@Composable
fun SuggestionsWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val now by rememberNow(15 * 60_000)
    val suggested = remember(apps, now) {
        apps.filter { !it.hidden && it.launchCount > 0 }
            .sortedByDescending { it.launchCount * 0.5 + if (now - it.lastLaunched < 3 * 3_600_000) 30.0 else 0.0 }
            .take(8)
    }
    Column(Modifier.fillMaxSize()) {
        Text("Suggestions", color = wText(cfg).copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        AppsRowWidget(vm, cfg, suggested, "Suggestions appear as you use apps")
    }
}

@Composable
fun ContactsWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val ctx = LocalContext.current
    if (!DeviceInfo.has(ctx, android.Manifest.permission.READ_CONTACTS)) { PermissionPrompt(cfg, "Show your favourite contacts", android.Manifest.permission.READ_CONTACTS, vm); return }
    val contacts by produceState(emptyList<com.ultimate.launcher.ui.common.StarredContact>()) { value = withContext(Dispatchers.IO) { DeviceInfo.starredContacts(ctx) } }
    if (contacts.isEmpty()) { Text("Star contacts in your Contacts app to show them here", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp); return }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        contacts.take(4).forEach { c ->
            Column(Modifier.clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, c.uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(LocalLauncherTheme.current.accent.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                    Text(c.name.take(1), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Text(c.name.substringBefore(' '), color = wText(cfg), fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun QuickSettingsWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val torch by vm.g.controls.torch.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        QsButton(if (torch) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff, "Flashlight", torch) { vm.g.controls.toggleTorch() }
        QsButton(Icons.Rounded.Wifi, "Wi-Fi", vm.g.controls.isWifiOn()) { vm.g.controls.openPanel("wifi") }
        QsButton(Icons.Rounded.Bluetooth, "Bluetooth", vm.g.controls.isBluetoothOn()) { vm.g.controls.openPanel("bluetooth") }
        QsButton(Icons.Rounded.DoNotDisturbOn, "Do Not Disturb", vm.g.controls.isDnd()) {
            if (vm.g.controls.hasDndAccess()) vm.g.controls.setDnd(!vm.g.controls.isDnd()) else vm.host?.startIntent(vm.g.controls.dndAccessIntent())
        }
    }
}

@Composable
fun QsButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(if (on) LocalLauncherTheme.current.accent else Color.White.copy(alpha = 0.15f)).clickable(onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun FlashlightWidget(vm: LauncherViewModel) {
    val torch by vm.g.controls.torch.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (!vm.g.controls.hasFlash) Text("No flash", color = Color.Gray, fontSize = 11.sp)
        else QsButton(if (torch) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff, "Flashlight", torch) { vm.g.controls.toggleTorch() }
    }
}

@Composable
fun QuoteWidget(cfg: WidgetConfig) {
    val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val (q, a) = DeviceInfo.quotes[day % DeviceInfo.quotes.size]
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text("“$q”", color = wText(cfg), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text("— $a", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Renders widget-designer output: freely positioned elements in fractional coordinates. */
@Composable
fun DesignedWidget(vm: LauncherViewModel, cfg: WidgetConfig) {
    val now by rememberNow(30_000)
    val battery by rememberBattery()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        cfg.design.forEach { e -> DesignElementView(vm, e, maxWidth, maxHeight, now, battery.level) }
        if (cfg.design.isEmpty()) Text("Open Settings › Widgets › Widget Designer", color = wText(cfg).copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
fun DesignElementView(vm: LauncherViewModel?, e: DesignElement, w: Dp, h: Dp, now: Long, battery: Int) {
    val m = Modifier.offset(w * e.x, h * e.y).size(w * e.w, h * e.h)
    val color = Color(e.color)
    val text = e.text.replace("{time}", SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)))
        .replace("{date}", SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(now)))
        .replace("{battery}", "$battery%")
    when (e.type) {
        "RECT" -> Box(m.clip(RoundedCornerShape(12.dp)).background(color))
        "CIRCLE" -> Box(m.clip(CircleShape).background(color))
        "CLOCK" -> Box(m) { Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)), color = color, fontSize = e.size.sp, fontWeight = if (e.bold) FontWeight.Bold else FontWeight.Normal) }
        "DATE" -> Box(m) { Text(SimpleDateFormat("EEEE d", Locale.getDefault()).format(Date(now)), color = color, fontSize = e.size.sp, fontWeight = if (e.bold) FontWeight.Bold else FontWeight.Normal) }
        "BATTERY" -> Box(m) { Text("$battery%", color = color, fontSize = e.size.sp, fontWeight = if (e.bold) FontWeight.Bold else FontWeight.Normal) }
        "IMAGE" -> { val img = rememberImage(e.image, 512); Box(m.clip(RoundedCornerShape(10.dp))) { if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
        "APP" -> { val app = vm?.appMap?.value?.get(e.app); Box(m.clickable(enabled = app != null) { app?.let { vm.launch(it) } }, contentAlignment = Alignment.Center) { if (app != null) AppIconImage(app, minOf(w * e.w, h * e.h)) } }
        else -> Box(m) { Text(text, color = color, fontSize = e.size.sp, fontWeight = if (e.bold) FontWeight.Bold else FontWeight.Normal) }
    }
}
