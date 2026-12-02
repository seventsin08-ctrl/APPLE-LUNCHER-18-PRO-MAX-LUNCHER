package com.ultimate.launcher.data.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.apps.AppRepository
import com.ultimate.launcher.data.settings.IconShape
import java.io.File

/**
 * Renders app icons into shaped bitmaps and caches them. Supports adaptive icons, legacy icons,
 * monochrome themed icons (API 33) with a grayscale fallback, third-party icon packs and
 * per-app custom icons (from a pack or an image file).
 */
class IconProvider(
    private val context: Context,
    private val apps: AppRepository,
    val packs: IconPackManager,
) {
    private val cache = object : LruCache<String, Bitmap>(((Runtime.getRuntime().maxMemory() / 1024) / 10).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    private val density = context.resources.displayMetrics.densityDpi

    data class Style(val shape: IconShape, val pack: String, val monochrome: Boolean, val tint: Int = Color.WHITE)

    fun clear() = cache.evictAll()

    fun cached(app: AppInfo, sizePx: Int, style: Style): Bitmap? = cache.get(cacheKey(app.key, app.customIcon, sizePx, style))

    private fun cacheKey(key: String, custom: String?, size: Int, s: Style) = "$key|$custom|$size|${s.shape}|${s.pack}|${s.monochrome}|${s.tint}"

    /** Must be called off the main thread. */
    fun icon(app: AppInfo, sizePx: Int, style: Style): Bitmap {
        val k = cacheKey(app.key, app.customIcon, sizePx, style)
        cache.get(k)?.let { return it }
        val drawable = customDrawable(app.customIcon)
            ?: style.pack.takeIf { it.isNotEmpty() }?.let { packs.iconFor(it, app.packageName, app.className) }
        val bmp = if (drawable != null && drawable !is AdaptiveIconDrawable) {
            // Icon pack icons are pre-shaped artwork: draw as-is.
            renderPlain(drawable, sizePx, style.monochrome)
        } else {
            val d = drawable ?: apps.activityInfo(app)?.getBadgedIcon(density) ?: context.packageManager.defaultActivityIcon
            render(d, sizePx, style)
        }
        cache.put(k, bmp)
        return bmp
    }

    fun drawableIcon(d: Drawable, sizePx: Int, style: Style): Bitmap = render(d, sizePx, style)

    private fun customDrawable(spec: String?): Drawable? {
        if (spec.isNullOrEmpty()) return null
        return when {
            spec.startsWith("file:") -> runCatching {
                val f = File(spec.removePrefix("file:"))
                BitmapFactory.decodeFile(f.absolutePath)?.let { android.graphics.drawable.BitmapDrawable(context.resources, it) }
            }.getOrNull()
            spec.startsWith("pack:") -> {
                val parts = spec.removePrefix("pack:").split('|')
                if (parts.size == 2) packs.drawable(parts[0], parts[1]) else null
            }
            else -> null
        }
    }

    private fun renderPlain(d: Drawable, size: Int, mono: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, size, size)
        if (mono) d.colorFilter = grayscale()
        d.draw(c)
        d.colorFilter = null
        return bmp
    }

    private fun grayscale() = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })

    private fun render(d: Drawable, size: Int, style: Style): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val path = IconShapes.path(style.shape, size.toFloat())
        val save = c.save()
        if (d is AdaptiveIconDrawable && style.shape != IconShape.SYSTEM) {
            c.clipPath(path)
            // Adaptive layers are 108dp with a 72dp safe zone: draw at 150% centred.
            val inset = (size * 0.25f).toInt()
            val mono = if (style.monochrome && Build.VERSION.SDK_INT >= 33) d.monochrome else null
            if (style.monochrome && mono != null) {
                c.drawColor(Color.argb(255, 28, 28, 30))
                mono.setBounds(-inset, -inset, size + inset, size + inset)
                mono.setTint(style.tint)
                mono.draw(c)
            } else {
                d.background?.let { it.setBounds(-inset, -inset, size + inset, size + inset); if (style.monochrome) it.colorFilter = grayscale(); it.draw(c); it.colorFilter = null }
                d.foreground?.let { it.setBounds(-inset, -inset, size + inset, size + inset); if (style.monochrome) it.colorFilter = grayscale(); it.draw(c); it.colorFilter = null }
            }
        } else if (style.shape == IconShape.SYSTEM) {
            d.setBounds(0, 0, size, size)
            if (style.monochrome) d.colorFilter = grayscale()
            d.draw(c); d.colorFilter = null
        } else {
            // Legacy icon: place it on a light shaped plate, like a modern home screen.
            c.clipPath(path)
            c.drawColor(if (style.monochrome) Color.argb(255, 28, 28, 30) else Color.WHITE)
            val pad = (size * 0.16f).toInt()
            d.setBounds(pad, pad, size - pad, size - pad)
            if (style.monochrome) d.colorFilter = grayscale()
            d.draw(c); d.colorFilter = null
        }
        c.restoreToCount(save)
        // Subtle inner highlight for a glassy edge.
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; strokeWidth = size * 0.012f; color = Color.argb(40, 255, 255, 255) }
        c.drawPath(path, p)
        return bmp
    }

    /** Average colour of an icon, used for wallpaper-aware / adaptive tints. */
    fun dominantColor(bmp: Bitmap): Int {
        val s = Bitmap.createScaledBitmap(bmp, 8, 8, true)
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        for (x in 0 until 8) for (y in 0 until 8) {
            val px = s.getPixel(x, y)
            if (Color.alpha(px) < 128) continue
            r += Color.red(px); g += Color.green(px); b += Color.blue(px); n++
        }
        if (n == 0) return Color.GRAY
        return Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }
}
