package com.ultimate.launcher.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ultimate.launcher.core.AppGraph
import com.ultimate.launcher.data.backup.BackupParts
import com.ultimate.launcher.data.backup.Crypto
import com.ultimate.launcher.data.search.FuzzyMatcher
import com.ultimate.launcher.data.settings.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Apple-style grouped, searchable settings for all 40 categories. */
class SettingsActivity : FragmentActivity() {
    val g by lazy { AppGraph.get(this) }
    var dialog by mutableStateOf<(@Composable () -> Unit)?>(null)
    private var pendingExport: String? = null
    private var imageCb: ((Uri) -> Unit)? = null

    private val createDoc = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val data = pendingExport ?: return@registerForActivityResult
        if (uri != null) lifecycleScope.launch { runCatching { g.backup.writeTo(uri, data) }.onSuccess { toast("Exported") }.onFailure { toast("Export failed: ${it.message}") } }
        pendingExport = null
    }
    private val openDoc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) restoreFrom(uri) }
    private val openFont = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch {
            val f = File(filesDir, "font-custom.ttf")
            withContext(Dispatchers.IO) { contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } } }
            update { it.copy(customFontPath = f.absolutePath, labelFont = com.ultimate.launcher.data.settings.LabelFont.CUSTOM) }
        }
    }
    private val pickImg = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) imageCb?.invoke(uri); imageCb = null }
    private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> toast(if (r.values.all { it }) "Allowed" else "Not allowed") }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val start = intent.getStringExtra("section")
        val locked = g.settings.settings.value.settingsLocked
        var unlocked by mutableStateOf(!locked)
        if (locked) authThen { unlocked = true }
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFF0A84FF)) else lightColorScheme(primary = Color(0xFF007AFF))) {
                Box(Modifier.fillMaxSize().background(if (dark) Color.Black else Color(0xFFF2F2F7)).windowInsetsPadding(WindowInsets.safeDrawing)) {
                    if (unlocked) SettingsNav(this@SettingsActivity, start) else Text("Locked", Modifier.align(Alignment.Center))
                }
                dialog?.invoke()
            }
        }
    }

    // ------------------------------------------------------------------ helpers used by the catalog

    fun update(t: (LauncherSettings) -> LauncherSettings) { lifecycleScope.launch { g.settings.update(t) } }
    fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
    fun startIntent(i: Intent) { runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { toast("Not available on this device") } }
    fun requestPerms(p: Array<String>) = perms.launch(p)
    fun pickImage(cb: (Uri) -> Unit) { imageCb = cb; pickImg.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    fun pickFont() = openFont.launch(arrayOf("font/*", "application/x-font-ttf", "application/octet-stream"))

    fun vmAction(a: String) = lifecycleScope.launch {
        when (a) {
            "organize" -> { val apps = g.apps.apps.value.associateBy { it.key }; g.layout.organize({ apps[it.appKey]?.label ?: it.title ?: "" }, { apps[it.appKey]?.category?.ordinal?.toString()?.padStart(2, '0') ?: "99" }) }
            "compact" -> g.layout.compactAll()
        }
        toast("Done")
    }

    fun clear(kind: String) = lifecycleScope.launch(Dispatchers.IO) {
        when (kind) { "search" -> g.db.searchHistoryDao().clear(); "notifications" -> g.db.notificationLogDao().clear() }
        withContext(Dispatchers.Main) { toast("Cleared") }
    }

    fun authThen(onOk: () -> Unit) {
        val s = g.settings.settings.value
        val a = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (s.biometricEnabled && BiometricManager.from(this).canAuthenticate(a) == BiometricManager.BIOMETRIC_SUCCESS) {
            BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
            }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Confirm it's you").setAllowedAuthenticators(a).build())
        } else if (s.hasPin) {
            dialog = { PinPrompt("Enter launcher PIN", onDone = { pin -> dialog = null; if (Crypto.verifyPin(pin, s.pinHash, s.pinSalt)) onOk() else toast("Wrong PIN") }, onCancel = { dialog = null }) }
        } else onOk()
    }

    fun setPin() = authThen {
        dialog = { PinPrompt("New PIN (4–8 digits)", onDone = { pin ->
            dialog = null
            if (pin.length !in 4..8) { toast("PIN must be 4–8 digits"); return@PinPrompt }
            val (h, salt) = Crypto.hashPin(pin)
            update { it.copy(pinHash = h, pinSalt = salt) }; toast("PIN set")
        }, onCancel = { dialog = null }) }
    }

    fun exportBackup(encrypted: Boolean) {
        val go = { pw: String? ->
            lifecycleScope.launch {
                pendingExport = g.backup.encode(g.backup.createBundle(), pw)
                createDoc.launch("launcher-backup" + if (pw != null) ".ulb" else ".json")
            }
        }
        if (!encrypted) go(null) else dialog = { PasswordPrompt("Backup password", { dialog = null; if (it.length >= 6) go(it) else toast("Use at least 6 characters") }, { dialog = null }) }
    }

    fun exportTheme() = lifecycleScope.launch {
        pendingExport = g.backup.encode(g.backup.createBundle(BackupParts(settings = true, layout = false, appMeta = false, notes = false, profiles = false)), null)
        createDoc.launch("launcher-theme.json")
    }

    fun importBackup() = openDoc.launch(arrayOf("*/*"))

    private fun restoreFrom(uri: Uri) = lifecycleScope.launch {
        val data = runCatching { g.backup.readFrom(uri) }.getOrElse { toast("Cannot read file"); return@launch }
        restoreData(data)
    }

    fun restoreData(data: String) {
        val proceed = { pw: String? ->
            lifecycleScope.launch {
                val bundle = runCatching { g.backup.decode(data, pw) }.getOrElse { toast(it.message ?: "Invalid backup"); return@launch }
                dialog = { RestoreChooser(bundle, onRestore = { parts -> dialog = null; lifecycleScope.launch { g.backup.restore(bundle, parts); g.apps.load(); toast("Restored") } }, onCancel = { dialog = null }) }
            }
        }
        if (Crypto.isEncrypted(data)) dialog = { PasswordPrompt("Backup password", { dialog = null; proceed(it) }, { dialog = null }) } else proceed(null)
    }

    fun applyWallpaper(home: Boolean, lock: Boolean) = lifecycleScope.launch {
        val s = g.settings.current()
        val dm = resources.displayMetrics
        g.wallpaper.ensure(s, dm.widthPixels, dm.heightPixels)
        toast(if (g.wallpaper.applyToSystem(home, lock)) "Wallpaper applied" else "Choose a launcher wallpaper first (not 'System')")
    }

    fun pickCompanion(foreground: Boolean) = pickImage { uri ->
        lifecycleScope.launch {
            val p = g.wallpaper.importImage(uri, if (foreground) "companion-fg.png" else "companion-bg.jpg") ?: return@launch
            update { if (foreground) it.copy(companionDepthForeground = p) else it.copy(companionBackground = p) }
        }
    }

    fun pickStandbyPhoto() = pickImage { uri -> lifecycleScope.launch { g.wallpaper.importImage(uri, "standby-${System.currentTimeMillis()}.jpg")?.let { p -> update { it.copy(standbyPhotos = it.standbyPhotos + p) } } } }

    fun perfReport(): String {
        val rt = Runtime.getRuntime()
        val used = (rt.totalMemory() - rt.freeMemory()) / 1_048_576
        val rate = runCatching { display?.refreshRate ?: 60f }.getOrDefault(60f)
        return "Heap in use: $used MB of ${rt.maxMemory() / 1_048_576} MB · display ${rate.toInt()} Hz · ${g.apps.apps.value.size} apps indexed"
    }

    fun launcherDataSize(): String {
        fun size(f: File): Long = if (f.isDirectory) f.listFiles()?.sumOf { size(it) } ?: 0 else f.length()
        val total = size(filesDir) + size(getDatabasePath("launcher.db").parentFile ?: filesDir)
        return com.ultimate.launcher.ui.common.DeviceInfo.formatBytes(total)
    }

    fun resetLayout() = authThen {
        lifecycleScope.launch { g.db.layoutDao().replaceAll(emptyList(), emptyList()); g.layout.ensureDefaultLayout(g.apps.apps.value); toast("Layout reset") }
    }

    fun factoryReset() = authThen {
        dialog = { AlertDialog({ dialog = null }, confirmButton = { TextButton({ dialog = null; lifecycleScope.launch { g.backup.wipeAll(); toast("Launcher data deleted"); finishAffinity() } }) { Text("Delete everything", color = Color.Red) } },
            dismissButton = { TextButton({ dialog = null }) { Text("Cancel") } }, title = { Text("Factory reset launcher?") }, text = { Text("Deletes layouts, settings, notes, profiles and backups stored by this launcher. Apps are not affected.") }) }
    }
}

@Composable
fun PinPrompt(title: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(onCancel, confirmButton = { TextButton({ onDone(pin) }) { Text("OK") } }, dismissButton = { TextButton(onCancel) { Text("Cancel") } }, title = { Text(title) },
        text = { OutlinedTextField(pin, { pin = it.filter { c -> c.isDigit() }.take(8) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)) })
}

@Composable
fun PasswordPrompt(title: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var pw by remember { mutableStateOf("") }
    AlertDialog(onCancel, confirmButton = { TextButton({ onDone(pw) }) { Text("OK") } }, dismissButton = { TextButton(onCancel) { Text("Cancel") } }, title = { Text(title) },
        text = { OutlinedTextField(pw, { pw = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)) })
}

@Composable
fun RestoreChooser(bundle: com.ultimate.launcher.data.backup.BackupBundle, onRestore: (BackupParts) -> Unit, onCancel: () -> Unit) {
    var p by remember { mutableStateOf(BackupParts(bundle.settings != null, bundle.pages != null, bundle.appMeta != null, bundle.notes != null, bundle.profiles != null)) }
    AlertDialog(onCancel, confirmButton = { TextButton({ onRestore(p) }) { Text("Restore") } }, dismissButton = { TextButton(onCancel) { Text("Cancel") } }, title = { Text("Restore what?") }, text = {
        Column {
            if (bundle.settings != null) CheckRow("Settings & theme", p.settings) { p = p.copy(settings = it) }
            if (bundle.pages != null) CheckRow("Home layout, folders, widgets", p.layout) { p = p.copy(layout = it) }
            if (bundle.appMeta != null) CheckRow("App names, icons, hidden apps", p.appMeta) { p = p.copy(appMeta = it) }
            if (bundle.notes != null) CheckRow("Notes & tasks", p.notes) { p = p.copy(notes = it) }
            if (bundle.profiles != null) CheckRow("Focus profiles & automation", p.profiles) { p = p.copy(profiles = it) }
            Text("Android widgets must be added again (Android does not allow restoring them).", fontSize = 12.sp)
        }
    })
}

@Composable
fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f)); Switch(checked, onChange)
    }
}

// ---------------------------------------------------------------------------------- navigation UI

@Composable
fun SettingsNav(act: SettingsActivity, start: String?) {
    val s by act.g.settings.settings.collectAsStateWithLifecycle()
    var stack by remember { mutableStateOf(listOfNotNull(start?.let { st -> SettingsCatalog.categories.firstOrNull { it.id == st }?.id ?: st })) }
    val current = stack.lastOrNull()
    BackHandler(stack.isNotEmpty()) { stack = stack.dropLast(1) }
    val go: (String) -> Unit = { stack = stack + it }
    val back: () -> Unit = { if (stack.isEmpty()) act.finish() else stack = stack.dropLast(1) }
    when {
        current == null -> SettingsHome(act, s, go)
        SettingsCatalog.categories.any { it.id == current } -> CategoryScreen(act, s, SettingsCatalog.categories.first { it.id == current }, back, go)
        else -> CustomScreen(act, s, current, back)
    }
}

@Composable
fun TitleBar(title: String, onBack: (() -> Unit)?) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (onBack != null) Text("‹ Back", color = MaterialTheme.colorScheme.primary, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 6.dp))
        Text(title, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun Group(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(if (dark) Color(0xFF1C1C1E) else Color.White)) { content() }
}

@Composable
fun SettingsHome(act: SettingsActivity, s: LauncherSettings, go: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize()) {
        item { TitleBar("Settings", null) }
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), placeholder = { Text("Search settings") }, singleLine = true, shape = RoundedCornerShape(12.dp))
        }
        if (q.isNotBlank()) {
            val hits = SettingsCatalog.categories.flatMap { c -> c.items.map { c to it } }
                .filter { (c, i) -> FuzzyMatcher.score(q, i.title) > 0 || FuzzyMatcher.score(q, c.title) >= 600 || i.keywords.contains(q, true) }
            item { Group { hits.take(40).forEach { (c, i) -> NavRow(i.title, c.title) { go(c.id) } } } }
        } else {
            SettingsCatalog.categories.chunked(6).forEach { chunk ->
                item { Group { chunk.forEach { c -> NavRow(c.title, null) { go(c.id) } } } }
            }
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
    @Suppress("UNUSED_EXPRESSION") s
}

@Composable
fun NavRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = Color.Gray)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.Gray)
    }
}

@Composable
fun CategoryScreen(act: SettingsActivity, s: LauncherSettings, cat: SCategory, back: () -> Unit, go: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { TitleBar(cat.title, back) }
        item { Group { cat.items.forEach { ItemRow(act, s, it, go) } } }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
fun ItemRow(act: SettingsActivity, s: LauncherSettings, item: SItem, go: (String) -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    when (item) {
        is SItem.Toggle -> Row(Modifier.fillMaxWidth().clickable { act.update { item.set(it, !item.get(it)) } }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.title, fontSize = 16.sp, color = onSurface)
                if (item.subtitle.isNotEmpty()) Text(item.subtitle, fontSize = 12.sp, color = Color.Gray)
            }
            Switch(item.get(s), { v -> act.update { item.set(it, v) } })
        }
        is SItem.Slider -> Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            var v by remember(item.title) { mutableStateOf(item.get(s)) }
            Text("${item.title}: ${if (item.range.endInclusive <= 2f) String.format("%.2f", v) else v.toInt().toString()}", fontSize = 15.sp, color = onSurface)
            Slider(v, { v = it }, valueRange = item.range, onValueChangeFinished = { act.update { st -> item.set(st, v) } })
        }
        is SItem.Choice -> {
            var open by remember { mutableStateOf(false) }
            Box {
                Row(Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 16.dp, vertical = 13.dp)) {
                    Text(item.title, fontSize = 16.sp, color = onSurface, modifier = Modifier.weight(1f))
                    Text(item.options.getOrElse(item.get(s)) { "" }, fontSize = 16.sp, color = Color.Gray)
                }
                DropdownMenu(open, { open = false }) {
                    item.options.forEachIndexed { i, o -> DropdownMenuItem({ Text(o) }, { open = false; act.update { st -> item.set(st, i) } }) }
                }
            }
        }
        is SItem.Action -> Column(Modifier.fillMaxWidth().clickable { item.run(act) }.padding(horizontal = 16.dp, vertical = 13.dp)) {
            Text(item.title, fontSize = 16.sp, color = if (item.destructive) Color(0xFFFF3B30) else MaterialTheme.colorScheme.primary)
            if (item.subtitle.isNotEmpty()) Text(item.subtitle, fontSize = 12.sp, color = Color.Gray)
        }
        is SItem.Info -> Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp)) {
            Text(item.title, fontSize = 13.sp, color = Color.Gray)
            Text(item.text(act), fontSize = 15.sp, color = onSurface)
        }
        is SItem.Screen -> NavRow(item.title, null) { go(item.route) }
    }
    @Suppress("UNUSED_EXPRESSION") Arrangement.Center
    @Suppress("UNUSED_EXPRESSION") Modifier.size(0.dp).width(0.dp)
}
