package com.ultimate.launcher.ui.common

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/** Current time that ticks only while the UI is visible (no background wakeups). */
@Composable
fun rememberNow(periodMs: Long = 1000L): State<Long> {
    val state = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(periodMs, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                state.longValue = now
                delay(periodMs - now % periodMs + 5)
            }
        }
    }
    return state
}

data class BatteryState(val level: Int, val charging: Boolean, val plugged: Int, val temperature: Float, val voltage: Int, val health: Int)

/** Sticky battery broadcast observed while composed. */
@Composable
fun rememberBattery(): State<BatteryState> {
    val ctx = LocalContext.current
    val state = remember { mutableStateOf(readBattery(ctx, ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { state.value = readBattery(c, i) } }
        ContextCompat.registerReceiver(ctx, r, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { ctx.unregisterReceiver(r) } }
    }
    return state
}

fun readBattery(ctx: Context, i: Intent?): BatteryState {
    if (i == null) return BatteryState(ctx.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), false, 0, 0f, 0, 0)
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    return BatteryState(
        level = if (level >= 0 && scale > 0) level * 100 / scale else 0,
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
        plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
        temperature = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
        voltage = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0),
        health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0),
    )
}
