package com.ultimate.launcher.data.backup

import android.content.Context
import android.net.Uri
import com.ultimate.launcher.data.db.AppMetaEntity
import com.ultimate.launcher.data.db.AutomationRuleEntity
import com.ultimate.launcher.data.db.ItemEntity
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.data.db.LauncherDatabase
import com.ultimate.launcher.data.db.NoteEntity
import com.ultimate.launcher.data.db.PageEntity
import com.ultimate.launcher.data.db.ProfileEntity
import com.ultimate.launcher.data.settings.LauncherJson
import com.ultimate.launcher.data.settings.LauncherSettings
import com.ultimate.launcher.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class BackupBundle(
    val format: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val appVersion: String = "",
    val settings: LauncherSettings? = null,
    val pages: List<PageEntity>? = null,
    val items: List<ItemEntity>? = null,
    val appMeta: List<AppMetaEntity>? = null,
    val notes: List<NoteEntity>? = null,
    val profiles: List<ProfileEntity>? = null,
    val rules: List<AutomationRuleEntity>? = null,
)

/** Which parts of a backup to write or restore (selective restoration). */
data class BackupParts(
    val settings: Boolean = true,
    val layout: Boolean = true,
    val appMeta: Boolean = true,
    val notes: Boolean = true,
    val profiles: Boolean = true,
) {
    companion object { val ALL = BackupParts() }
}

/**
 * Local backup / restore. Backups never include the launcher PIN hash, notification history,
 * search history or native widget bindings (widget ids are host-specific and cannot be restored;
 * those widgets are dropped and custom launcher widgets are restored fully).
 */
class BackupManager(
    private val context: Context,
    private val db: LauncherDatabase,
    private val settings: SettingsRepository,
    private val appVersion: String,
) {
    val dir: File get() = File(context.filesDir, "backups").apply { mkdirs() }

    suspend fun createBundle(parts: BackupParts = BackupParts.ALL): BackupBundle = withContext(Dispatchers.IO) {
        val s = settings.current().copy(pinHash = "", pinSalt = "")
        BackupBundle(
            appVersion = appVersion,
            settings = s.takeIf { parts.settings },
            pages = db.layoutDao().pages().takeIf { parts.layout },
            items = db.layoutDao().items().takeIf { parts.layout },
            appMeta = db.appMetaDao().all().takeIf { parts.appMeta },
            notes = db.noteDao().all().takeIf { parts.notes && s.backupIncludeNotes },
            profiles = db.profileDao().all().takeIf { parts.profiles },
            rules = db.automationDao().all().takeIf { parts.profiles },
        )
    }

    fun encode(bundle: BackupBundle, password: String?): String {
        val json = LauncherJson.encodeToString(BackupBundle.serializer(), bundle)
        return if (password.isNullOrEmpty()) json else Crypto.encrypt(json.toByteArray(), password)
    }

    fun decode(data: String, password: String?): BackupBundle {
        val json = if (Crypto.isEncrypted(data)) {
            require(!password.isNullOrEmpty()) { "This backup is encrypted. Enter its password." }
            String(Crypto.decrypt(data, password))
        } else data
        return LauncherJson.decodeFromString(BackupBundle.serializer(), json)
    }

    suspend fun restore(bundle: BackupBundle, parts: BackupParts = BackupParts.ALL) = withContext(Dispatchers.IO) {
        if (parts.settings && bundle.settings != null) {
            val cur = settings.current()
            settings.replace(bundle.settings.copy(pinHash = cur.pinHash, pinSalt = cur.pinSalt, onboardingDone = true))
        }
        if (parts.layout && bundle.pages != null && bundle.items != null) {
            val items = bundle.items.filter { it.type != ItemType.APP_WIDGET }.map { it }
            db.layoutDao().replaceAll(bundle.pages, items)
        }
        if (parts.appMeta && bundle.appMeta != null) { db.appMetaDao().clear(); db.appMetaDao().upsertAll(bundle.appMeta) }
        if (parts.notes && bundle.notes != null) { db.noteDao().clear(); db.noteDao().upsertAll(bundle.notes) }
        if (parts.profiles) {
            bundle.profiles?.let { db.profileDao().clear(); db.profileDao().upsertAll(it) }
            bundle.rules?.let { db.automationDao().clear(); db.automationDao().upsertAll(it) }
        }
    }

    suspend fun writeTo(uri: Uri, content: String) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(content.toByteArray()) } ?: error("Cannot open destination")
    }

    suspend fun readFrom(uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: error("Cannot open file")
    }

    /** Internal local backup (also used by the automatic daily backup). Keeps the 10 newest. */
    suspend fun saveLocal(label: String = "manual", password: String? = null): File = withContext(Dispatchers.IO) {
        val name = "backup-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + "-" + label + if (password.isNullOrEmpty()) ".json" else ".ulb"
        val f = File(dir, name)
        f.writeText(encode(createBundle(), password))
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(10)?.forEach { it.delete() }
        f
    }

    fun history(): List<File> = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

    /** Deletes every piece of launcher data (factory reset of the launcher only). */
    suspend fun wipeAll() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        settings.replace(LauncherSettings())
        dir.listFiles()?.forEach { it.delete() }
        File(context.filesDir, "wallpapers").deleteRecursively()
        File(context.filesDir, "icons").deleteRecursively()
    }
}
