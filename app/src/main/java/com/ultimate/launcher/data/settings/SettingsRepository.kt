package com.ultimate.launcher.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "launcher_settings")

val LauncherJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
    allowSpecialFloatingPointValues = true
}

/** DataStore backed settings. Survives process death and reboots. */
class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private val key = stringPreferencesKey("settings_json")

    private val flow = context.dataStore.data.map { prefs ->
        prefs[key]?.let { decode(it) } ?: LauncherSettings()
    }

    val settings: StateFlow<LauncherSettings> = flow.stateIn(scope, SharingStarted.Eagerly, LauncherSettings())

    suspend fun current(): LauncherSettings = flow.first()

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.dataStore.edit { prefs ->
            val cur = prefs[key]?.let { decode(it) } ?: LauncherSettings()
            prefs[key] = LauncherJson.encodeToString(LauncherSettings.serializer(), transform(cur))
        }
    }

    suspend fun replace(settings: LauncherSettings) = update { settings }

    fun export(settings: LauncherSettings): String = LauncherJson.encodeToString(LauncherSettings.serializer(), settings)

    companion object {
        fun decode(json: String): LauncherSettings =
            runCatching { LauncherJson.decodeFromString(LauncherSettings.serializer(), json) }.getOrElse { LauncherSettings() }
    }
}
