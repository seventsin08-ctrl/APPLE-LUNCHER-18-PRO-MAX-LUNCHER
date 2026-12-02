package com.ultimate.launcher.ui.tools

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ultimate.launcher.core.AppGraph
import com.ultimate.launcher.data.db.NoteEntity
import com.ultimate.launcher.data.search.Calculator
import com.ultimate.launcher.data.search.UnitConverter
import com.ultimate.launcher.system.ReminderReceiver
import com.ultimate.launcher.ui.common.DeviceInfo
import com.ultimate.launcher.ui.common.rememberBattery
import com.ultimate.launcher.ui.common.rememberNow
import com.ultimate.launcher.ui.widgets.formatClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Lightweight productivity tools: notes, to-do, reminders, habits, countdowns, timer, stopwatch, calculator, planner, device info. */
class ToolsActivity : FragmentActivity() {
    val g by lazy { AppGraph.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val start = intent.getStringExtra("tab") ?: "notes"
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(if (dark) darkColorScheme(primary = Color(0xFF0A84FF)) else lightColorScheme(primary = Color(0xFF007AFF))) {
                var tab by remember { mutableStateOf(start) }
                Column(Modifier.fillMaxSize().background(if (dark) Color.Black else Color(0xFFF2F2F7)).windowInsetsPadding(WindowInsets.safeDrawing)) {
                    LazyRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TABS) { (id, label) ->
                            Text(label, color = if (id == tab) Color.White else MaterialTheme.colorScheme.onSurface, modifier = Modifier.clip(RoundedCornerShape(50)).background(if (id == tab) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.15f)).clickable { tab = id }.padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                    }
                    Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        when (tab) {
                            "notes" -> NoteList("NOTE", "Note", showBody = true)
                            "todo" -> NoteList("TODO", "Task", checkable = true)
                            "reminders" -> Reminders()
                            "habits" -> Habits()
                            "countdown" -> NoteList("COUNTDOWN", "Countdown (title)", countdown = true)
                            "planner" -> NoteList("PLAN", "Plan item (e.g. 09:00 Gym)")
                            "timer" -> TimerTool()
                            "calculator" -> CalcTool()
                            "dashboard" -> Dashboard()
                        }
                    }
                }
            }
        }
    }

    private fun save(n: NoteEntity) = lifecycleScope.launch(Dispatchers.IO) { g.db.noteDao().upsert(n) }
    private fun delete(n: NoteEntity) = lifecycleScope.launch(Dispatchers.IO) { g.db.noteDao().delete(n) }

    @Composable
    private fun NoteList(kind: String, hint: String, showBody: Boolean = false, checkable: Boolean = false, countdown: Boolean = false) {
        val notes by g.db.noteDao().observeKind(kind).collectAsStateWithLifecycle(emptyList())
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var days by remember { mutableStateOf("") }
        LazyColumn {
            item {
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(hint) })
                if (showBody) OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), label = { Text("Text") }, minLines = 3)
                if (countdown) OutlinedTextField(days, { days = it.filter { c -> c.isDigit() } }, Modifier.fillMaxWidth(), label = { Text("Days from today") })
                TextButton({
                    if (title.isNotBlank() || body.isNotBlank()) save(NoteEntity(kind = kind, title = title.trim(), body = body.trim(), dueAt = if (countdown) System.currentTimeMillis() + (days.toLongOrNull() ?: 0) * 86_400_000L else 0))
                    title = ""; body = ""; days = ""
                }) { Text("Add") }
            }
            items(notes, key = { it.id }) { n ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (checkable) Checkbox(n.done, { save(n.copy(done = it)) })
                    Column(Modifier.weight(1f)) {
                        Text(n.title.ifBlank { "(untitled)" }, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (n.done) 0.5f else 1f))
                        if (n.body.isNotBlank()) Text(n.body, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        if (countdown && n.dueAt > 0) Text("${((n.dueAt - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0)} days left", color = MaterialTheme.colorScheme.primary)
                    }
                    TextButton({ delete(n) }) { Text("Delete", color = Color(0xFFFF3B30)) }
                }
            }
        }
    }

    @Composable
    private fun Reminders() {
        val notes by g.db.noteDao().observeKind("REMINDER").collectAsStateWithLifecycle(emptyList())
        var title by remember { mutableStateOf("") }
        var minutes by remember { mutableStateOf("60") }
        LazyColumn {
            item {
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Remind me to…") })
                OutlinedTextField(minutes, { minutes = it.filter { c -> c.isDigit() } }, Modifier.fillMaxWidth(), label = { Text("In minutes") })
                TextButton({
                    val due = System.currentTimeMillis() + (minutes.toLongOrNull() ?: 60) * 60_000L
                    val n = NoteEntity(kind = "REMINDER", title = title.trim(), dueAt = due)
                    lifecycleScope.launch(Dispatchers.IO) { val id = g.db.noteDao().upsert(n); schedule(id, n.title, due) }
                    if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
                    title = ""
                }) { Text("Add reminder") }
                Text("Reminders use an inexact alarm (battery friendly), so they may arrive a few minutes late.", fontSize = 12.sp, color = Color.Gray)
            }
            items(notes, key = { it.id }) { n ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(n.done, { save(n.copy(done = it)) })
                    Column(Modifier.weight(1f)) {
                        Text(n.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text(SimpleDateFormat("EEE d MMM HH:mm", Locale.getDefault()).format(Date(n.dueAt)), fontSize = 13.sp, color = Color.Gray)
                    }
                    TextButton({ delete(n) }) { Text("Delete", color = Color(0xFFFF3B30)) }
                }
            }
        }
    }

    private fun schedule(id: Long, title: String, at: Long) {
        val am = getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(this, id.toInt(), Intent(this, ReminderReceiver::class.java).putExtra("id", id).putExtra("title", title), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    @Composable
    private fun Habits() {
        val notes by g.db.noteDao().observeKind("HABIT").collectAsStateWithLifecycle(emptyList())
        var title by remember { mutableStateOf("") }
        val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        LazyColumn {
            item {
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("New habit") })
                TextButton({ if (title.isNotBlank()) save(NoteEntity(kind = "HABIT", title = title.trim())); title = "" }) { Text("Add") }
            }
            items(notes, key = { it.id }) { h ->
                val days = h.data.split(',').filter { it.isNotBlank() }.toMutableSet()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(today in days, { on -> if (on) days.add(today) else days.remove(today); save(h.copy(data = days.joinToString(","))) })
                    Column(Modifier.weight(1f)) {
                        Text(h.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("${days.size} check-ins · streak ${streak(days)}", fontSize = 13.sp, color = Color.Gray)
                    }
                    TextButton({ delete(h) }) { Text("Delete", color = Color(0xFFFF3B30)) }
                }
            }
        }
    }

    private fun streak(days: Set<String>): Int {
        val f = SimpleDateFormat("yyyyMMdd", Locale.US)
        val c = java.util.Calendar.getInstance()
        var n = 0
        while (f.format(c.time) in days) { n++; c.add(java.util.Calendar.DAY_OF_YEAR, -1) }
        return n
    }

    @Composable
    private fun TimerTool() {
        val timer by g.timers.timer.collectAsStateWithLifecycle()
        val sw by g.timers.stopwatch.collectAsStateWithLifecycle()
        val now by rememberNow(100)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Timer", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(if (timer.active) formatClock(timer.remaining(now)) else "00:00", fontSize = 48.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface)
            Row { listOf(1, 3, 5, 10, 15, 30).forEach { m -> TextButton({ g.timers.startTimer(m * 60_000L) }) { Text("${m}m") } } }
            Row {
                TextButton({ if (timer.running) g.timers.pauseTimer() else g.timers.resumeTimer() }) { Text(if (timer.running) "Pause" else "Resume") }
                TextButton({ g.timers.cancelTimer() }) { Text("Cancel") }
            }
            Spacer(Modifier.height(16.dp))
            Text("Stopwatch", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(formatClock(sw.elapsed(now), true), fontSize = 40.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface)
            Row {
                TextButton({ if (sw.running) g.timers.pauseStopwatch() else g.timers.startStopwatch() }) { Text(if (sw.running) "Stop" else "Start") }
                TextButton({ g.timers.lap() }) { Text("Lap") }
                TextButton({ g.timers.resetStopwatch() }) { Text("Reset") }
            }
            sw.laps.forEachIndexed { i, l -> Text("Lap ${sw.laps.size - i}: ${formatClock(l, true)}", color = MaterialTheme.colorScheme.onSurface) }
        }
    }

    @Composable
    private fun CalcTool() {
        var expr by remember { mutableStateOf("") }
        val res = Calculator.evaluate(expr)?.let { Calculator.format(it) } ?: UnitConverter.convert(expr)?.text ?: ""
        Column {
            OutlinedTextField(expr, { expr = it }, Modifier.fillMaxWidth(), label = { Text("Expression or conversion (e.g. 12% * 300, 5 km to mi)") })
            Text(res, fontSize = 40.sp, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(vertical = 12.dp))
            listOf(listOf("7", "8", "9", "/"), listOf("4", "5", "6", "*"), listOf("1", "2", "3", "-"), listOf("C", "0", ".", "+"), listOf("(", ")", "^", "⌫")).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        Box(Modifier.weight(1f).padding(vertical = 4.dp).size(64.dp).clip(RoundedCornerShape(32.dp)).background(if (k in "/*-+^") Color(0xFFFF9F0A) else Color.Gray.copy(alpha = 0.25f)).clickable {
                            expr = when (k) { "C" -> ""; "⌫" -> expr.dropLast(1); else -> expr + k }
                        }, contentAlignment = Alignment.Center) { Text(k, fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface) }
                    }
                }
            }
        }
    }

    @Composable
    private fun Dashboard() {
        val b by rememberBattery()
        val (su, st) = remember { DeviceInfo.storage() }
        val (mu, mt) = remember { DeviceInfo.memory(this) }
        val notes by g.db.noteDao().observeAll().collectAsStateWithLifecycle(emptyList())
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("Personal dashboard", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
            item { Text("Battery: ${b.level}%${if (b.charging) " · charging" else ""} · ${b.temperature}°C · ${b.voltage} mV", color = MaterialTheme.colorScheme.onSurface) }
            item { Text("Storage: ${DeviceInfo.formatBytes(su)} / ${DeviceInfo.formatBytes(st)}", color = MaterialTheme.colorScheme.onSurface) }
            item { Text("Memory: ${DeviceInfo.formatBytes(mu)} / ${DeviceInfo.formatBytes(mt)}", color = MaterialTheme.colorScheme.onSurface) }
            item { Text("Open tasks: ${notes.count { it.kind == "TODO" && !it.done }} · reminders: ${notes.count { it.kind == "REMINDER" && !it.done }}", color = MaterialTheme.colorScheme.onSurface) }
            val (from, to) = DeviceInfo.todayRange()
            val events = DeviceInfo.events(this@ToolsActivity, from, to)
            item { Text("Today's events: ${events.size}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface) }
            items(events) { e -> Text("${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(e.begin))}  ${e.title}", color = MaterialTheme.colorScheme.onSurface) }
        }
    }

    companion object {
        val TABS = listOf("notes" to "Notes", "todo" to "To-Do", "reminders" to "Reminders", "habits" to "Habits", "countdown" to "Countdowns", "planner" to "Planner", "timer" to "Timer", "calculator" to "Calculator", "dashboard" to "Dashboard")
    }
}
