package com.ultimate.launcher.data.icons

import android.graphics.Path
import android.graphics.RectF
import com.ultimate.launcher.data.settings.IconShape
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Builds icon mask paths. Squircle uses a superellipse (n = 5) for continuous corner curvature. */
object IconShapes {
    fun path(shape: IconShape, size: Float): Path {
        val p = Path()
        when (shape) {
            IconShape.CIRCLE -> p.addCircle(size / 2, size / 2, size / 2, Path.Direction.CW)
            IconShape.SQUARE -> p.addRect(0f, 0f, size, size, Path.Direction.CW)
            IconShape.ROUNDED_SQUARE -> p.addRoundRect(RectF(0f, 0f, size, size), size * 0.18f, size * 0.18f, Path.Direction.CW)
            IconShape.SQUIRCLE, IconShape.SYSTEM -> superellipse(p, size, 5.0)
            IconShape.TEARDROP -> {
                val r = size / 2
                p.moveTo(size, r)
                p.lineTo(size, size * 0.85f)
                p.quadTo(size, size, size * 0.85f, size)
                p.lineTo(r, size)
                p.arcTo(RectF(0f, 0f, size, size), 90f, 270f, false)
                p.close()
            }
            IconShape.HEXAGON -> {
                val c = size / 2
                for (i in 0 until 6) {
                    val a = Math.toRadians((60.0 * i) - 30.0)
                    val x = (c + c * cos(a)).toFloat()
                    val y = (c + c * sin(a)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
            }
        }
        return p
    }

    private fun superellipse(p: Path, size: Float, n: Double) {
        val r = size / 2.0
        val steps = 96
        for (i in 0..steps) {
            val t = 2 * Math.PI * i / steps
            val ct = cos(t); val st = sin(t)
            val x = r + r * sign(ct) * abs(ct).pow(2.0 / n)
            val y = r + r * sign(st) * abs(st).pow(2.0 / n)
            if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat())
        }
        p.close()
    }
}
