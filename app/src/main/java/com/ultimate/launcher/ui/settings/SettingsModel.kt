package com.ultimate.launcher.ui.settings

import com.ultimate.launcher.data.settings.LauncherSettings

/** Declarative settings items; every one reads/writes [LauncherSettings] (persisted in DataStore). */
sealed interface SItem {
    val title: String
    val keywords: String
    data class Toggle(override val title: String, val get: (LauncherSettings) -> Boolean, val set: (LauncherSettings, Boolean) -> LauncherSettings, val subtitle: String = "", override val keywords: String = "") : SItem
    data class Slider(override val title: String, val range: ClosedFloatingPointRange<Float>, val get: (LauncherSettings) -> Float, val set: (LauncherSettings, Float) -> LauncherSettings, val steps: Int = 0, override val keywords: String = "") : SItem
    data class Choice(override val title: String, val options: List<String>, val get: (LauncherSettings) -> Int, val set: (LauncherSettings, Int) -> LauncherSettings, override val keywords: String = "") : SItem
    data class Action(override val title: String, val subtitle: String = "", val destructive: Boolean = false, override val keywords: String = "", val run: (SettingsActivity) -> Unit) : SItem
    data class Info(override val title: String, val text: (SettingsActivity) -> String, override val keywords: String = "") : SItem
    data class Screen(override val title: String, val route: String, override val keywords: String = "") : SItem
}

data class SCategory(val id: String, val title: String, val icon: String, val items: List<SItem>)

inline fun <reified E : Enum<E>> enumChoice(title: String, crossinline get: (LauncherSettings) -> E, crossinline set: (LauncherSettings, E) -> LauncherSettings, crossinline label: (E) -> String = { it.name.lowercase().replace('_', ' ').replaceFirstChar { c -> c.uppercase() } }): SItem.Choice {
    val values = enumValues<E>()
    return SItem.Choice(title, values.map { label(it) }, { s -> get(s).ordinal }, { s, i -> set(s, values[i]) })
}
