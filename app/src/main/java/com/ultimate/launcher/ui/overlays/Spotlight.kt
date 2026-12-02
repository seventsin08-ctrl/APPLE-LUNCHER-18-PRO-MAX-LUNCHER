package com.ultimate.launcher.ui.overlays

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.data.db.SearchHistoryEntity
import com.ultimate.launcher.data.search.SearchResult
import com.ultimate.launcher.data.search.SearchResults
import com.ultimate.launcher.ui.common.SectionTitle
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Spotlight universal search: apps, shortcuts, contacts, events, files, settings, notes, maths, web. */
@Composable
fun SpotlightOverlay(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val t = LocalLauncherTheme.current
    val s = LocalSettings.current
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val apps by vm.apps.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val history by vm.g.db.searchHistoryDao().observeRecent().collectAsStateWithLifecycle(emptyList())
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { query = it }
    }
    val results by produceState(SearchResults(""), query, apps, notes) {
        delay(60)
        value = vm.g.search.search(query, s, apps, { vm.g.apps.allShortcuts() }, notes, { pkg -> apps.firstOrNull { it.packageName == pkg }?.label ?: pkg }, includeHidden = vm.unlockedHidden)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun remember(q: String) { if (s.searchHistory && q.isNotBlank()) vm.viewModelScopeLaunch { withContext(Dispatchers.IO) { vm.g.db.searchHistoryDao().deleteQuery(q); vm.g.db.searchHistoryDao().insert(SearchHistoryEntity(query = q)) } } }
    fun done() { remember(query); vm.closeOverlay() }
    fun open(i: Intent) { vm.host?.startIntent(i); done() }

    Scrim({ vm.closeOverlay() }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassSurface(Modifier.weight(1f)) { SearchField(query, { query = it }, "Search", focus = focus, onSubmit = {
                    when (val top = results.top ?: results.web) {
                        is SearchResult.App -> { vm.launch(top.app); done() }
                        is SearchResult.Web -> open(vm.g.search.webIntent(top.query, s.searchEngineUrl))
                        is SearchResult.Contact -> open(Intent(Intent.ACTION_VIEW, top.uri))
                        else -> {}
                    }
                }) }
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.Mic, "Voice search", tint = t.text, modifier = Modifier.size(28.dp).clickable {
                    runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)) }
                        .onFailure { vm.host?.toast("No speech recognition service installed") }
                })
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (query.isBlank()) {
                    item {
                        GlassSurface(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                SectionTitle("Siri-style Suggestions")
                                val sugg = apps.filter { !it.hidden }.sortedByDescending { it.launchCount * 2 + if (System.currentTimeMillis() - it.lastLaunched < 3_600_000) 20 else 0 }.take(8)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(sugg, key = { it.key }) { AppTile(vm, it, 54.dp, modifier = Modifier.width(64.dp), onLaunched = { vm.closeOverlay() }) } }
                            }
                        }
                    }
                    if (s.searchHistory && history.isNotEmpty()) item {
                        GlassSurface(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Row { SectionTitle("Recent Searches"); Spacer(Modifier.weight(1f)); Text("Clear", color = t.accent, modifier = Modifier.padding(6.dp).clickable { vm.viewModelScopeLaunch { withContext(Dispatchers.IO) { vm.g.db.searchHistoryDao().clear() } } }) }
                                history.take(6).forEach { h -> ResultRow(Icons.Rounded.History, h.query, null) { query = h.query } }
                            }
                        }
                    }
                } else {
                    results.calculation?.let { c -> item { Card { ResultRow(Icons.Rounded.Calculate, "= ${c.result}", c.expression, big = true) { vm.host?.toast(c.result) } } } }
                    results.conversion?.let { c -> item { Card { ResultRow(Icons.Rounded.Calculate, c.text, "Unit conversion", big = true) {} } } }
                    if (results.apps.isNotEmpty()) item {
                        Card {
                            SectionTitle("Applications")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(results.apps, key = { it.id }) { AppTile(vm, it.app, 54.dp, modifier = Modifier.width(64.dp), onLaunched = { remember(query); vm.closeOverlay() }) } }
                        }
                    }
                    if (results.shortcuts.isNotEmpty()) item { Card { SectionTitle("Shortcuts"); results.shortcuts.forEach { r -> ResultRow(Icons.Rounded.Shortcut, r.info.shortLabel?.toString() ?: "", r.appLabel) { vm.g.apps.startShortcut(r.info); done() } } } }
                    if (results.contacts.isNotEmpty()) item { Card { SectionTitle("Contacts"); results.contacts.forEach { r -> ResultRow(Icons.Rounded.Person, r.name, null) { open(Intent(Intent.ACTION_VIEW, r.uri)) } } } }
                    if (results.events.isNotEmpty()) item { Card { SectionTitle("Calendar"); results.events.forEach { r -> ResultRow(Icons.Rounded.Event, r.title, SimpleDateFormat("EEE d MMM HH:mm", Locale.getDefault()).format(Date(r.begin))) {
                        open(Intent(Intent.ACTION_VIEW, android.content.ContentUris.withAppendedId(android.provider.CalendarContract.Events.CONTENT_URI, r.eventId)))
                    } } } }
                    if (results.notes.isNotEmpty()) item { Card { SectionTitle("Notes & Tasks"); results.notes.forEach { r -> ResultRow(Icons.Rounded.StickyNote2, r.note.title.ifBlank { r.note.body.take(40) }, r.note.kind.lowercase()) { vm.host?.openTools("notes"); done() } } } }
                    if (results.files.isNotEmpty()) item { Card { SectionTitle("Files"); results.files.forEach { r -> ResultRow(Icons.Rounded.Description, r.name, r.mime) {
                        open(Intent(Intent.ACTION_VIEW).setDataAndType(r.uri, r.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                    } } } }
                    if (results.settings.isNotEmpty()) item { Card { SectionTitle("Settings"); results.settings.forEach { r -> ResultRow(Icons.Rounded.Settings, r.title, null) { open(Intent(r.action)) } } } }
                    results.web?.let { w -> item { Card { ResultRow(Icons.Rounded.Language, "Search the web for “${w.query}”", null) { open(vm.g.search.webIntent(w.query, s.searchEngineUrl)) } } } }
                }
                item { Spacer(Modifier.height(300.dp)) }
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") ctx
}

@Composable
private fun Card(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    GlassSurface(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), content = content) }
}

@Composable
fun ResultRow(icon: ImageVector, title: String, subtitle: String?, big: Boolean = false, onClick: () -> Unit) {
    val t = LocalLauncherTheme.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = t.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = t.text, fontSize = if (big) 22.sp else 15.sp, fontWeight = if (big) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = t.secondaryText, fontSize = 12.sp, maxLines = 1)
        }
    }
}
