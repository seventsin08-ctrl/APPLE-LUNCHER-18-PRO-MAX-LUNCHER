package com.ultimate.launcher.ui.overlays

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.data.notifications.LauncherNotification
import com.ultimate.launcher.ui.common.AppIconImage
import com.ultimate.launcher.ui.common.GlassButton
import com.ultimate.launcher.ui.common.Pill
import com.ultimate.launcher.ui.common.rememberNow
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Notification dashboard backed by the user-enabled notification listener. */
@Composable
fun NotificationCenterOverlay(vm: LauncherViewModel) {
    val t = LocalLauncherTheme.current
    val s = LocalSettings.current
    val connected by vm.g.notifications.connected.collectAsStateWithLifecycle()
    val active by vm.g.notifications.active.collectAsStateWithLifecycle()
    val history by vm.g.db.notificationLogDao().observe().collectAsStateWithLifecycle(emptyList())
    val now by rememberNow(60_000)
    var tab by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var expandedGroup by remember { mutableStateOf<String?>(null) }
    val profileMuted = vm.profiles.value.firstOrNull { it.id == s.activeProfileId }?.mutedPackages?.split(',')?.map { it.trim() }.orEmpty()
    val visible = active.filter { !it.isGroupSummary && it.packageName !in s.ncBlacklist && it.packageName !in profileMuted }
        .filter { query.isBlank() || (it.title + " " + it.text + " " + it.appLabel).contains(query, true) }
        .let { l -> if (s.ncSortByPriority) l.sortedWith(compareByDescending<LauncherNotification> { it.priority }.thenByDescending { it.postTime }) else l.sortedByDescending { it.postTime } }

    Scrim({ vm.closeOverlay() }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            Spacer(Modifier.height(16.dp))
            Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)), color = t.text, fontSize = 64.sp, fontWeight = FontWeight.Light, modifier = Modifier.align(Alignment.CenterHorizontally))
            Text(SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(now)), color = t.text, fontSize = 16.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(14.dp))
            if (!connected && !vm.g.notifications.isAccessGranted()) {
                GlassSurface(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Notification access needed", color = t.text, fontWeight = FontWeight.SemiBold)
                        Text("Android only shares notifications with apps you allow. The launcher keeps them on this device.", color = t.secondaryText, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        GlassButton("Open settings") { vm.host?.startIntent(vm.g.notifications.accessSettingsIntent()) }
                    }
                }
                return@Column
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill("Notifications (${visible.size})", tab == 0) { tab = 0 }
                Pill("History", tab == 1) { tab = 1 }
                Spacer(Modifier.weight(1f))
                if (tab == 0 && visible.any { it.isClearable }) Text("Clear all", color = t.accent, modifier = Modifier.clickable { vm.g.notifications.dismissAll() }.padding(6.dp))
            }
            Spacer(Modifier.height(8.dp))
            GlassSurface(Modifier.fillMaxWidth()) { SearchField(query, { query = it }, "Search notifications") }
            Spacer(Modifier.height(8.dp))
            if (tab == 1) {
                if (!s.ncHistory) Text("Turn on notification history in Settings › Notification Center.", color = t.secondaryText)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(history.filter { query.isBlank() || (it.title + it.text + it.appLabel).contains(query, true) }, key = { it.id }) { h ->
                        GlassSurface(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("${h.appLabel} · ${DateUtils.getRelativeTimeSpanString(h.postTime)}", color = t.secondaryText, fontSize = 11.sp)
                                Text(if (s.ncMaskSensitive) "Notification" else h.title, color = t.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                if (!s.ncMaskSensitive) Text(h.text, color = t.text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                return@Column
            }
            if (visible.isEmpty()) { Text("No Notifications", color = t.secondaryText, modifier = Modifier.align(Alignment.CenterHorizontally).padding(24.dp)); return@Column }
            val groups = if (s.ncGroupByApp) visible.groupBy { it.packageName } else visible.associateBy { it.key }.mapValues { listOf(it.value) }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.ncSummary && visible.size >= 4) item {
                    GlassSurface(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Summary", color = t.text, fontWeight = FontWeight.Bold)
                            Text(groups.entries.sortedByDescending { it.value.size }.take(4).joinToString(" · ") { "${it.value.first().appLabel} ${it.value.size}" }, color = t.secondaryText, fontSize = 13.sp)
                        }
                    }
                }
                groups.forEach { (key, list) ->
                    val expanded = expandedGroup == key || list.size == 1
                    val shown = if (expanded) list else list.take(1)
                    items(shown, key = { it.key }) { n -> NotifCard(vm, n, count = if (!expanded) list.size else 1, compact = s.ncCompact, mask = s.ncMaskSensitive, large = s.ncLargePreviews) {
                        if (!expanded) expandedGroup = key else if (!vm.g.notifications.open(n)) vm.host?.toast("Can't open this notification") else vm.closeOverlay()
                    } }
                    if (expanded && list.size > 1) item(key = "less$key") { Text("Show less", color = t.accent, fontSize = 13.sp, modifier = Modifier.clickable { expandedGroup = null }.padding(4.dp)) }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun NotifCard(vm: LauncherViewModel, n: LauncherNotification, count: Int, compact: Boolean, mask: Boolean, large: Boolean, onClick: () -> Unit) {
    val t = LocalLauncherTheme.current
    var dx by remember { mutableFloatStateOf(0f) }
    var replyFor by remember { mutableStateOf<Int?>(null) }
    var reply by remember { mutableStateOf("") }
    val app = vm.apps.value.firstOrNull { it.packageName == n.packageName && !it.isWorkProfile }
    GlassSurface(
        Modifier.fillMaxWidth().offset { IntOffset(dx.toInt(), 0) }
            .pointerInput(n.key) {
                detectHorizontalDragGestures(onDragEnd = {
                    if (kotlin.math.abs(dx) > size.width * 0.35f && n.isClearable) vm.g.notifications.dismiss(n.key)
                    dx = 0f
                }) { _, d -> dx += d }
            }
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(if (compact) 8.dp else 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (app != null) AppIconImage(app, 20.dp)
                Spacer(Modifier.width(6.dp))
                Text(n.appLabel.uppercase(), color = t.secondaryText, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text(DateUtils.getRelativeTimeSpanString(n.postTime).toString(), color = t.secondaryText, fontSize = 11.sp)
            }
            Text(if (mask) "Notification" else n.title, color = t.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!mask && n.text.isNotBlank()) Text(n.text, color = t.text, fontSize = 14.sp, maxLines = if (compact) 1 else 4, overflow = TextOverflow.Ellipsis)
            if (n.hasProgress) androidx.compose.material3.LinearProgressIndicator(progress = { if (n.progressMax > 0) n.progress.toFloat() / n.progressMax else 0f }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            if (!mask && large && n.picture != null) {
                val img = remember(n.picture) { n.picture.asImageBitmap() }
                Image(img, null, Modifier.fillMaxWidth().heightIn(max = 180.dp).padding(top = 6.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
            }
            if (count > 1) Text("+${count - 1} more", color = t.secondaryText, fontSize = 12.sp)
            if (!compact && count == 1) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                n.actions.take(3).forEachIndexed { i, a ->
                    Text(a.title, color = t.accent, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable {
                        if (a.remoteInput != null) replyFor = i else vm.g.notifications.runAction(a)
                    })
                }
                Text("Snooze 1h", color = t.secondaryText, fontSize = 13.sp, modifier = Modifier.clickable { vm.g.notifications.snooze(n.key, 3_600_000L) })
                if (n.isClearable) Text("Dismiss", color = t.secondaryText, fontSize = 13.sp, modifier = Modifier.clickable { vm.g.notifications.dismiss(n.key) })
            }
            replyFor?.let { idx ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(reply, { reply = it }, Modifier.weight(1f), placeholder = { Text("Reply") }, colors = textFieldColors(), singleLine = true)
                    Text("Send", color = t.accent, modifier = Modifier.clickable {
                        if (vm.g.notifications.reply(n.actions[idx], reply)) { reply = ""; replyFor = null; vm.host?.toast("Sent") } else vm.host?.toast("Reply failed")
                    }.padding(8.dp))
                }
            }
        }
    }
}
