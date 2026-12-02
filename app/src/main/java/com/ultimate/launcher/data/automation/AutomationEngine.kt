package com.ultimate.launcher.data.automation

import android.content.Context
import com.ultimate.launcher.data.db.AutomationDao
import com.ultimate.launcher.data.db.AutomationRuleEntity
import com.ultimate.launcher.data.db.ProfileDao
import com.ultimate.launcher.data.db.ProfileEntity
import com.ultimate.launcher.data.settings.Appearance
import com.ultimate.launcher.data.settings.SettingsRepository
import com.ultimate.launcher.system.SystemControls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Snapshot of device state used to evaluate rules. */
data class DeviceState(
    val minuteOfDay: Int,
    val dayOfWeek: Int, // Calendar.SUNDAY..SATURDAY
    val charging: Boolean,
    val battery: Int,
    val connectedBluetooth: Set<String>,
)

object Triggers {
    const val TIME = "TIME"            // params "HH:MM-HH:MM"
    const val CHARGING = "CHARGING"    // params "true"/"false"
    const val BATTERY_BELOW = "BATTERY_BELOW" // params "20"
    const val BLUETOOTH = "BLUETOOTH"  // params device name substring
    const val MANUAL = "MANUAL"
    val ALL = listOf(TIME, CHARGING, BATTERY_BELOW, BLUETOOTH, MANUAL)
}

object RuleActions {
    const val ACTIVATE_PROFILE = "ACTIVATE_PROFILE" // params profile id
    const val SET_APPEARANCE = "SET_APPEARANCE"     // params Appearance name
    const val SET_DND = "SET_DND"                   // params "true"/"false"
    const val OPEN_STANDBY = "OPEN_STANDBY"
    val ALL = listOf(ACTIVATE_PROFILE, SET_APPEARANCE, SET_DND, OPEN_STANDBY)
}

/**
 * Local trigger → condition → action engine. Rules are evaluated when the launcher is visible,
 * every minute while the launcher process is alive, and on power / battery broadcasts. It runs
 * entirely on-device (no server). Rules fire on the rising edge of their trigger only.
 */
class AutomationEngine(
    private val context: Context,
    private val dao: AutomationDao,
    private val profiles: ProfileDao,
    private val settings: SettingsRepository,
    private val controls: SystemControls,
) {
    private val lastMatch = HashMap<Long, Boolean>()
    var onOpenStandby: (() -> Unit)? = null

    companion object {
        fun parseRange(p: String): Pair<Int, Int>? {
            val parts = p.split('-')
            if (parts.size != 2) return null
            fun m(s: String): Int? { val hm = s.trim().split(':'); return if (hm.size == 2) (hm[0].toIntOrNull() ?: return null) * 60 + (hm[1].toIntOrNull() ?: return null) else null }
            return (m(parts[0]) ?: return null) to (m(parts[1]) ?: return null)
        }

        fun inRange(minute: Int, range: Pair<Int, Int>): Boolean =
            if (range.first <= range.second) minute in range.first until range.second else minute >= range.first || minute < range.second

        /** Pure evaluation used by the engine and by unit tests. */
        fun matches(rule: AutomationRuleEntity, s: DeviceState): Boolean {
            val trig = when (rule.triggerType) {
                Triggers.TIME -> parseRange(rule.triggerParams)?.let { inRange(s.minuteOfDay, it) } ?: false
                Triggers.CHARGING -> s.charging == (rule.triggerParams.ifEmpty { "true" } == "true")
                Triggers.BATTERY_BELOW -> s.battery < (rule.triggerParams.toIntOrNull() ?: 20)
                Triggers.BLUETOOTH -> rule.triggerParams.isNotBlank() && s.connectedBluetooth.any { it.contains(rule.triggerParams, ignoreCase = true) }
                else -> false
            }
            if (!trig) return false
            return when (rule.conditionType) {
                "DAYS" -> rule.conditionParams.split(',').mapNotNull { it.trim().toIntOrNull() }.let { it.isEmpty() || s.dayOfWeek in it }
                "CHARGING" -> s.charging
                "NOT_CHARGING" -> !s.charging
                else -> true
            }
        }
    }

    fun currentState(bluetooth: Set<String> = emptySet()): DeviceState {
        val c = Calendar.getInstance()
        return DeviceState(
            minuteOfDay = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE),
            dayOfWeek = c.get(Calendar.DAY_OF_WEEK),
            charging = controls.isCharging(),
            battery = controls.batteryLevel(),
            connectedBluetooth = bluetooth,
        )
    }

    suspend fun evaluate(state: DeviceState = currentState()) = withContext(Dispatchers.IO) {
        for (rule in dao.all()) {
            if (!rule.enabled || rule.triggerType == Triggers.MANUAL) continue
            val now = matches(rule, state)
            val before = lastMatch[rule.id] ?: false
            lastMatch[rule.id] = now
            if (now && !before) run(rule)
        }
    }

    suspend fun run(rule: AutomationRuleEntity) {
        perform(rule.actionType, rule.actionParams)
        dao.upsert(rule.copy(lastFired = System.currentTimeMillis()))
    }

    suspend fun perform(action: String, params: String) {
        when (action) {
            RuleActions.ACTIVATE_PROFILE -> params.toLongOrNull()?.let { activateProfile(it) }
            RuleActions.SET_APPEARANCE -> runCatching { Appearance.valueOf(params) }.getOrNull()?.let { a -> settings.update { it.copy(appearance = a) } }
            RuleActions.SET_DND -> controls.setDnd(params == "true")
            RuleActions.OPEN_STANDBY -> withContext(Dispatchers.Main) { onOpenStandby?.invoke() }
        }
    }

    suspend fun activateProfile(id: Long) {
        val p: ProfileEntity? = if (id == 0L) null else profiles.get(id)
        settings.update { s ->
            var n = s.copy(activeProfileId = p?.id ?: 0)
            if (p != null) {
                if (p.appearance.isNotEmpty()) runCatching { Appearance.valueOf(p.appearance) }.getOrNull()?.let { n = n.copy(appearance = it) }
                if (p.wallpaperPreset >= 0) n = n.copy(gradientPreset = p.wallpaperPreset)
            }
            n
        }
        if (p != null && p.enableDnd) controls.setDnd(true)
        if (p == null || !p.enableDnd) { if (controls.hasDndAccess() && controls.isDnd() && p != null) controls.setDnd(false) }
    }

    suspend fun ensureDefaultProfiles() = withContext(Dispatchers.IO) {
        if (profiles.all().isNotEmpty()) return@withContext
        val defaults = listOf(
            ProfileEntity(name = "Personal", icon = "person", builtIn = true),
            ProfileEntity(name = "Work", icon = "work", appearance = Appearance.MODERN_IOS.name, builtIn = true),
            ProfileEntity(name = "School", icon = "school", builtIn = true),
            ProfileEntity(name = "Study", icon = "book", appearance = Appearance.MONOCHROME.name, enableDnd = true, builtIn = true),
            ProfileEntity(name = "Gaming", icon = "game", appearance = Appearance.DARK_GLASS.name, enableDnd = true, builtIn = true),
            ProfileEntity(name = "Sleep", icon = "sleep", appearance = Appearance.MATTE_BLACK.name, enableDnd = true, builtIn = true),
            ProfileEntity(name = "Minimalist", icon = "minimal", appearance = Appearance.NOTHING.name, builtIn = true),
            ProfileEntity(name = "Driving", icon = "car", appearance = Appearance.DARK_GLASS.name, enableDnd = true, builtIn = true),
        )
        profiles.upsertAll(defaults)
    }
}
