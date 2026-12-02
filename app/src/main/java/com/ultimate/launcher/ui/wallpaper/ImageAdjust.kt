package com.ultimate.launcher.ui.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint

/** CPU image helpers: colour adjustments, fast box blur on a down-sampled copy, metrics. */
object ImageAdjust {
    fun adjust(src: Bitmap, brightness: Float, saturation: Float, contrast: Float): Bitmap {
        if (brightness == 1f && saturation == 1f && contrast == 1f) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val cm = ColorMatrix().apply { setSaturation(saturation) }
        val t = (1f - contrast) * 128f
        cm.postConcat(ColorMatrix(floatArrayOf(contrast, 0f, 0f, 0f, t, 0f, contrast, 0f, 0f, t, 0f, 0f, contrast, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        cm.postConcat(ColorMatrix().apply { setScale(brightness, brightness, brightness, 1f) })
        Canvas(out).drawBitmap(src, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
        return out
    }

    fun centerCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val m = Matrix().apply { setScale(scale, scale); postTranslate((w - src.width * scale) / 2f, (h - src.height * scale) / 2f) }
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Blur by down-sampling then running a 3-pass box blur (≈ gaussian), scaled back up. */
    fun blur(src: Bitmap, radius: Float, outW: Int, outH: Int): Bitmap {
        val factor = 8
        val sw = (src.width / factor).coerceAtLeast(1)
        val sh = (src.height / factor).coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        val r = (radius / factor).toInt().coerceIn(1, 25)
        val px = IntArray(sw * sh)
        small.getPixels(px, 0, sw, 0, 0, sw, sh)
        repeat(3) { boxBlur(px, sw, sh, r) }
        val blurred = Bitmap.createBitmap(px, sw, sh, Bitmap.Config.ARGB_8888)
        return Bitmap.createScaledBitmap(blurred, outW.coerceAtLeast(1), outH.coerceAtLeast(1), true)
    }

    private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(px.size)
        pass(px, tmp, w, h, r, true)
        pass(tmp, px, w, h, r, false)
    }

    private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val len = if (horizontal) w else h
        val lines = if (horizontal) h else w
        for (line in 0 until lines) {
            var a = 0; var rr = 0; var g = 0; var b = 0
            fun idx(i: Int): Int { val c = i.coerceIn(0, len - 1); return if (horizontal) line * w + c else c * w + line }
            for (i in -r..r) { val p = src[idx(i)]; a += p ushr 24; rr += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF }
            val div = 2 * r + 1
            for (i in 0 until len) {
                dst[idx(i)] = ((a / div) shl 24) or ((rr / div) shl 16) or ((g / div) shl 8) or (b / div)
                val pOut = src[idx(i - r)]; val pIn = src[idx(i + r + 1)]
                a += (pIn ushr 24) - (pOut ushr 24)
                rr += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                g += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                b += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }

    fun luminance(bmp: Bitmap): Float {
        val s = Bitmap.createScaledBitmap(bmp, 16, 16, true)
        var sum = 0.0
        for (x in 0 until 16) for (y in 0 until 16) {
            val p = s.getPixel(x, y)
            sum += (0.2126 * Color.red(p) + 0.7152 * Color.green(p) + 0.0722 * Color.blue(p)) / 255.0
        }
        return (sum / 256).toFloat()
    }

    /** Most saturated average colour, used as the wallpaper-aware accent. */
    fun accent(bmp: Bitmap): Int {
        val s = Bitmap.createScaledBitmap(bmp, 12, 12, true)
        var best = Color.rgb(10, 132, 255); var bestSat = 0f
        val hsv = FloatArray(3)
        for (x in 0 until 12) for (y in 0 until 12) {
            Color.colorToHSV(s.getPixel(x, y), hsv)
            val score = hsv[1] * (0.4f + hsv[2])
            if (score > bestSat && hsv[2] > 0.25f) { bestSat = score; best = s.getPixel(x, y) }
        }
        Color.colorToHSV(best, hsv); hsv[1] = hsv[1].coerceAtLeast(0.45f); hsv[2] = hsv[2].coerceIn(0.6f, 0.95f)
        return Color.HSVToColor(hsv)
    }
}
