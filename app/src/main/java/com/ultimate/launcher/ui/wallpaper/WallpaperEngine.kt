package com.ultimate.launcher.ui.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import com.ultimate.launcher.data.settings.LauncherSettings
import com.ultimate.launcher.data.settings.WallpaperMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

/** An original abstract gradient preset (no third-party artwork). */
data class GradientPreset(val name: String, val colors: List<Int>, val blobs: List<Int>, val dark: Boolean)

/**
 * Launcher-managed wallpaper. When the launcher owns the wallpaper it renders it itself and keeps
 * a heavily down-sampled blurred copy, which lets every glass surface show a real frosted view of
 * the wallpaper on every Android version without expensive per-frame blur.
 */
class WallpaperEngine(private val context: Context) {
    companion object {
        val PRESETS = listOf(
            GradientPreset("Aurora", listOf(0xFF0B1E4F.toInt(), 0xFF3A1C71.toInt(), 0xFFD76D77.toInt()), listOf(0xFF5B8CFF.toInt(), 0xFFFF7EB3.toInt(), 0xFF7A5CFF.toInt()), true),
            GradientPreset("Sunrise", listOf(0xFFFFB88C.toInt(), 0xFFDE6262.toInt(), 0xFF7B4397.toInt()), listOf(0xFFFFE29F.toInt(), 0xFFFF7A7A.toInt(), 0xFFB06AB3.toInt()), false),
            GradientPreset("Lagoon", listOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF2C5364.toInt()), listOf(0xFF00C9FF.toInt(), 0xFF92FE9D.toInt(), 0xFF2A82FF.toInt()), true),
            GradientPreset("Blossom", listOf(0xFFFFDDE1.toInt(), 0xFFEE9CA7.toInt(), 0xFFC5A3FF.toInt()), listOf(0xFFFFFFFF.toInt(), 0xFFFFA8C5.toInt(), 0xFFA18CD1.toInt()), false),
            GradientPreset("Graphite", listOf(0xFF0F0F10.toInt(), 0xFF1C1C1E.toInt(), 0xFF2C2C2E.toInt()), listOf(0xFF3A3A3C.toInt(), 0xFF48484A.toInt(), 0xFF2C2C2E.toInt()), true),
            GradientPreset("Mint", listOf(0xFFD4FC79.toInt(), 0xFF96E6A1.toInt(), 0xFF43C6AC.toInt()), listOf(0xFFFFFFFF.toInt(), 0xFF84FAB0.toInt(), 0xFF8FD3F4.toInt()), false),
            GradientPreset("Ember", listOf(0xFF1A0A05.toInt(), 0xFF5C1A0B.toInt(), 0xFFB3341A.toInt()), listOf(0xFFFF6A00.toInt(), 0xFFEE0979.toInt(), 0xFFFFB347.toInt()), true),
            GradientPreset("Ocean Glass", listOf(0xFF001F3F.toInt(), 0xFF0074D9.toInt(), 0xFF39CCCC.toInt()), listOf(0xFF7FDBFF.toInt(), 0xFF3D9970.toInt(), 0xFF01FF70.toInt()), true),
            GradientPreset("Lavender", listOf(0xFFE0C3FC.toInt(), 0xFF8EC5FC.toInt(), 0xFFF5F7FA.toInt()), listOf(0xFFFFFFFF.toInt(), 0xFFB8A9FF.toInt(), 0xFF9AD0FF.toInt()), false),
            GradientPreset("Midnight", listOf(0xFF000000.toInt(), 0xFF0A0F2C.toInt(), 0xFF1B1B3A.toInt()), listOf(0xFF2E3192.toInt(), 0xFF1BFFFF.toInt(), 0xFF6A0DAD.toInt()), true),
        )
    }

    data class Rendered(val key: String, val full: Bitmap, val blurred: Bitmap, val isDark: Boolean, val accent: Int)

    private val _current = MutableStateFlow<Rendered?>(null)
    val current: StateFlow<Rendered?> = _current.asStateFlow()

    val dir: File get() = File(context.filesDir, "wallpapers").apply { mkdirs() }

    fun ownsWallpaper(s: LauncherSettings) = s.wallpaperMode != WallpaperMode.SYSTEM

    fun activeSource(s: LauncherSettings, now: Long = System.currentTimeMillis()): String = when (s.wallpaperMode) {
        WallpaperMode.GRADIENT, WallpaperMode.ANIMATED -> "preset:${s.gradientPreset}"
        WallpaperMode.IMAGE -> s.wallpaperImage.ifEmpty { "preset:${s.gradientPreset}" }
        WallpaperMode.SLIDESHOW -> if (s.slideshowImages.isEmpty()) "preset:${s.gradientPreset}" else {
            val idx = ((now / 60000L) / s.slideshowMinutes.coerceAtLeast(1)) % s.slideshowImages.size
            s.slideshowImages[idx.toInt()]
        }
        WallpaperMode.TIME_BASED -> {
            val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val day = h in 7..18
            (if (day) s.dayImage else s.nightImage).ifEmpty { if (day) "preset:1" else "preset:9" }
        }
        WallpaperMode.SYSTEM -> ""
    }

    suspend fun ensure(s: LauncherSettings, width: Int, height: Int) {
        if (!ownsWallpaper(s) || width <= 0 || height <= 0) { _current.value = null; return }
        val src = activeSource(s)
        val key = "$src|$width|$height|${s.wpBlur}|${s.wpBrightness}|${s.wpSaturation}|${s.wpContrast}"
        if (_current.value?.key == key) return
        val r = withContext(Dispatchers.Default) { render(src, width, height, s, key) }
        _current.value = r
    }

    private fun render(src: String, w: Int, h: Int, s: LauncherSettings, key: String): Rendered {
        val base = if (src.startsWith("preset:")) renderGradient(PRESETS[(src.removePrefix("preset:").toIntOrNull() ?: 0).coerceIn(0, PRESETS.lastIndex)], w, h)
        else loadImage(src, w, h) ?: renderGradient(PRESETS[0], w, h)
        val adjusted = ImageAdjust.adjust(base, s.wpBrightness, s.wpSaturation, s.wpContrast)
        val full = if (s.wpBlur > 0.5f) ImageAdjust.blur(adjusted, s.wpBlur, w, h) else adjusted
        val blurred = ImageAdjust.blur(full, 40f, (w / 6).coerceAtLeast(1), (h / 6).coerceAtLeast(1))
        val lum = ImageAdjust.luminance(blurred)
        val accent = ImageAdjust.accent(blurred)
        return Rendered(key, full, blurred, lum < 0.5f, accent)
    }

    fun renderGradient(p: GradientPreset, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w * 0.3f, h.toFloat(), p.colors.toIntArray(), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        val spots = listOf(Triple(0.2f, 0.25f, 0.7f), Triple(0.85f, 0.5f, 0.6f), Triple(0.35f, 0.85f, 0.75f))
        spots.forEachIndexed { i, (fx, fy, fr) ->
            val col = p.blobs[i % p.blobs.size]
            paint.shader = RadialGradient(w * fx, h * fy, w * fr, intArrayOf(col and 0x00FFFFFF or (0xAA shl 24), col and 0x00FFFFFF), null, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        }
        return bmp
    }

    private fun loadImage(src: String, w: Int, h: Int): Bitmap? = runCatching {
        val path = src.removePrefix("file:")
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var sample = 1
        while (opts.outWidth / (sample * 2) >= w && opts.outHeight / (sample * 2) >= h) sample *= 2
        val raw = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        ImageAdjust.centerCrop(raw, w, h)
    }.getOrNull()

    /** Copies a picked image into private storage so it survives the source being deleted. */
    suspend fun importImage(uri: Uri, name: String = "wp-${System.currentTimeMillis()}.jpg"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(dir, name)
            context.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } } ?: return@runCatching null
            "file:" + f.absolutePath
        }.getOrNull()
    }

    /** Applies the current launcher wallpaper to the Android home and/or lock screen (SET_WALLPAPER). */
    suspend fun applyToSystem(home: Boolean, lock: Boolean): Boolean = withContext(Dispatchers.IO) {
        val r = _current.value ?: return@withContext false
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            var flags = 0
            if (home) flags = flags or WallpaperManager.FLAG_SYSTEM
            if (lock) flags = flags or WallpaperManager.FLAG_LOCK
            wm.setBitmap(r.full, null, true, flags)
            true
        }.getOrDefault(false)
    }

    suspend fun applyImageToLock(src: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = BitmapFactory.decodeFile(src.removePrefix("file:")) ?: return@runCatching false
            WallpaperManager.getInstance(context).setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK); true
        }.getOrDefault(false)
    }
}
