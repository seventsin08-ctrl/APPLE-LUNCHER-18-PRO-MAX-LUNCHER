package com.ultimate.launcher.core

import android.content.Context
import java.io.File

/**
 * Crash recovery: records the last uncaught exception (locally only) and counts crash loops.
 * If the launcher crashes repeatedly during startup, the next start enters safe mode
 * (no live wallpaper effects / blur) so the user is never left without a home screen.
 */
object CrashGuard {
    private const val FILE = "last_crash.txt"
    private const val COUNT = "crash_count"

    fun install(context: Context) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                File(context.filesDir, FILE).writeText("${System.currentTimeMillis()}\n${e.stackTraceToString().take(8000)}")
                val prefs = context.getSharedPreferences("crash", Context.MODE_PRIVATE)
                prefs.edit().putInt(COUNT, prefs.getInt(COUNT, 0) + 1).commit()
            }
            prev?.uncaughtException(t, e)
        }
    }

    fun lastCrash(context: Context): String? = runCatching { File(context.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(context: Context) {
        File(context.filesDir, FILE).delete()
        context.getSharedPreferences("crash", Context.MODE_PRIVATE).edit().putInt(COUNT, 0).apply()
    }

    fun inSafeMode(context: Context) = context.getSharedPreferences("crash", Context.MODE_PRIVATE).getInt(COUNT, 0) >= 3

    /** Call once the home screen has rendered successfully. */
    fun markHealthy(context: Context) = context.getSharedPreferences("crash", Context.MODE_PRIVATE).edit().putInt(COUNT, 0).apply()
}
