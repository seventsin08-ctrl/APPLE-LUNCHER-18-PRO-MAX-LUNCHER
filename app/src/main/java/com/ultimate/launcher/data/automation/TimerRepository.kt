package com.ultimate.launcher.data.automation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Launcher timers and stopwatch (shared by the tools screen, widgets and Dynamic Island).
 * Time is derived from timestamps, so nothing ticks in the background.
 */
class TimerRepository {
    data class TimerState(val endAt: Long = 0, val pausedRemaining: Long = 0, val total: Long = 0) {
        val running get() = endAt > 0
        val active get() = running || pausedRemaining > 0
        fun remaining(now: Long = System.currentTimeMillis()) = if (running) (endAt - now).coerceAtLeast(0) else pausedRemaining
    }
    data class StopwatchState(val startedAt: Long = 0, val accumulated: Long = 0, val laps: List<Long> = emptyList()) {
        val running get() = startedAt > 0
        val active get() = running || accumulated > 0
        fun elapsed(now: Long = System.currentTimeMillis()) = accumulated + if (running) now - startedAt else 0
    }

    private val _timer = MutableStateFlow(TimerState())
    val timer: StateFlow<TimerState> = _timer.asStateFlow()
    private val _stopwatch = MutableStateFlow(StopwatchState())
    val stopwatch: StateFlow<StopwatchState> = _stopwatch.asStateFlow()

    fun startTimer(ms: Long) { _timer.value = TimerState(System.currentTimeMillis() + ms, 0, ms) }
    fun pauseTimer() { val t = _timer.value; if (t.running) _timer.value = t.copy(endAt = 0, pausedRemaining = t.remaining()) }
    fun resumeTimer() { val t = _timer.value; if (!t.running && t.pausedRemaining > 0) _timer.value = t.copy(endAt = System.currentTimeMillis() + t.pausedRemaining, pausedRemaining = 0) }
    fun cancelTimer() { _timer.value = TimerState() }

    fun startStopwatch() { val s = _stopwatch.value; if (!s.running) _stopwatch.value = s.copy(startedAt = System.currentTimeMillis()) }
    fun pauseStopwatch() { val s = _stopwatch.value; if (s.running) _stopwatch.value = s.copy(startedAt = 0, accumulated = s.elapsed()) }
    fun lap() { val s = _stopwatch.value; if (s.running) _stopwatch.value = s.copy(laps = listOf(s.elapsed()) + s.laps) }
    fun resetStopwatch() { _stopwatch.value = StopwatchState() }
}
