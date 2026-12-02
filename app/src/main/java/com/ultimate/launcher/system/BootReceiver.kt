package com.ultimate.launcher.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ultimate.launcher.core.AppGraph
import kotlinx.coroutines.launch

/** Restarts the optional Dynamic Island after reboot / update, only if the user enabled it. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val g = AppGraph.get(context)
        val pending = goAsync()
        g.scope.launch {
            try { if (g.settings.current().islandEnabled) runCatching { DynamicIslandService.start(context) } } finally { pending.finish() }
        }
    }
}
