package com.ultimate.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlin.math.abs

/** Host view that reports long presses even when the widget's children consume touches. */
class LongPressWidgetHostView(context: Context) : AppWidgetHostView(context) {
    var onLongPress: (() -> Unit)? = null
    var interceptAll: Boolean = false
    private val handlerMain = Handler(Looper.getMainLooper())
    private var downX = 0f
    private var downY = 0f
    private var fired = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val trigger = Runnable { fired = true; onLongPress?.invoke() }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (interceptAll) return true
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fired = false; downX = ev.x; downY = ev.y
                handlerMain.postDelayed(trigger, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> if (abs(ev.x - downX) > slop || abs(ev.y - downY) > slop) handlerMain.removeCallbacks(trigger)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handlerMain.removeCallbacks(trigger)
        }
        return fired
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (interceptAll) return false
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) handlerMain.removeCallbacks(trigger)
        return fired || super.onTouchEvent(event)
    }
}

class LauncherAppWidgetHost(context: Context) : AppWidgetHost(context, HOST_ID) {
    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        LongPressWidgetHostView(context)

    companion object { const val HOST_ID = 0x4C41 }
}

data class WidgetProviderEntry(
    val info: AppWidgetProviderInfo,
    val label: String,
    val appLabel: String,
    val packageName: String,
    val user: UserHandle,
)

/** Thin facade over [AppWidgetManager] / [LauncherAppWidgetHost] for the home screen. */
class WidgetManagerFacade(private val context: Context) {
    val manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val host = LauncherAppWidgetHost(context.applicationContext)
    private var listening = false

    fun startListening() { if (!listening) runCatching { host.startListening(); listening = true } }
    fun stopListening() { if (listening) runCatching { host.stopListening(); listening = false } }

    fun providers(profiles: List<UserHandle>): List<WidgetProviderEntry> {
        val pm = context.packageManager
        return profiles.flatMap { u -> runCatching { manager.getInstalledProvidersForProfile(u) }.getOrDefault(emptyList()).map { it to u } }
            .map { (info, u) ->
                val appLabel = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString() }.getOrDefault(info.provider.packageName)
                WidgetProviderEntry(info, info.loadLabel(pm) ?: appLabel, appLabel, info.provider.packageName, u)
            }
            .sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
    }

    fun allocateId(): Int = host.allocateAppWidgetId()
    fun deleteId(id: Int) = runCatching { host.deleteAppWidgetId(id) }

    /** Tries to bind silently. Returns false if the user must confirm via ACTION_APPWIDGET_BIND. */
    fun bind(id: Int, entry: WidgetProviderEntry, options: Bundle? = null): Boolean =
        runCatching { manager.bindAppWidgetIdIfAllowed(id, entry.user, entry.info.provider, options) }.getOrDefault(false)

    fun info(id: Int): AppWidgetProviderInfo? = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()

    fun provider(id: Int): ComponentName? = info(id)?.provider

    fun needsConfigure(info: AppWidgetProviderInfo) = info.configure != null

    /** Default cell spans for a provider on a grid with given cell size in dp. */
    fun defaultSpans(info: AppWidgetProviderInfo, cellWdp: Float, cellHdp: Float, density: Float, cols: Int, rows: Int): Pair<Int, Int> {
        if (android.os.Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
            return info.targetCellWidth.coerceIn(1, cols) to info.targetCellHeight.coerceIn(1, rows)
        }
        val wdp = info.minWidth / density
        val hdp = info.minHeight / density
        val sx = kotlin.math.ceil(wdp / cellWdp).toInt().coerceIn(1, cols)
        val sy = kotlin.math.ceil(hdp / cellHdp).toInt().coerceIn(1, rows)
        return sx to sy
    }

    fun updateSize(id: Int, view: AppWidgetHostView, wDp: Int, hDp: Int) {
        runCatching {
            val opts = manager.getAppWidgetOptions(id)
            opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
            opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
            opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp)
            opts.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
            manager.updateAppWidgetOptions(id, opts)
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(null, wDp, hDp, wDp, hDp)
        }
    }
}
