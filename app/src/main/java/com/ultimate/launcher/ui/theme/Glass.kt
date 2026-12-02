package com.ultimate.launcher.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Mutable holder read only during drawing, so position changes trigger redraws, not recompositions. */
class PositionRef { var x = 0f; var y = 0f }

/**
 * Liquid Glass material: a frosted slice of the (launcher-rendered) wallpaper, a tint, a specular
 * top highlight simulating refraction at the rim, and a hairline border. Falls back to a tint when
 * the system wallpaper is used or Reduce Transparency is on.
 */
fun Modifier.glass(
    theme: LauncherTheme,
    wallpaper: WallpaperImages,
    shape: Shape,
    tint: Color = theme.glassTint,
    elevation: Dp = 0.dp,
    parallaxX: () -> Float = { 0f },
): Modifier {
    val pos = PositionRef()
    var m = this
    if (elevation > 0.dp && theme.shadowAlpha > 0f) m = m.shadow(elevation * theme.shadowAlpha, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.35f))
    m = m
        .onGloballyPositioned { val p = it.positionInRoot(); pos.x = p.x; pos.y = p.y }
        .clip(shape)
        .drawBehind {
            val blurred = wallpaper.blurred
            if (blurred != null && !theme.reduceTransparency && tint.alpha < 0.98f) {
                translate(-pos.x - parallaxX(), -pos.y) {
                    drawImage(
                        blurred,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(blurred.width, blurred.height),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(wallpaper.screenW.toInt(), wallpaper.screenH.toInt()),
                    )
                }
            }
            drawRect(tint)
        }
        .drawWithContent {
            drawContent()
            if (theme.refraction && theme.glassHighlight > 0f) {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.22f * theme.glassHighlight),
                        0.18f to Color.White.copy(alpha = 0.04f * theme.glassHighlight),
                        1f to Color.Transparent,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.10f * theme.glassHighlight), Color.Transparent),
                        center = Offset(size.width * 0.15f, 0f), radius = size.maxDimension * 0.6f,
                    ),
                )
            }
        }
    if (theme.glassBorder.alpha > 0f) {
        m = m.border(
            0.8.dp,
            Brush.verticalGradient(listOf(theme.glassBorder, theme.glassBorder.copy(alpha = theme.glassBorder.alpha * 0.25f))),
            shape,
        )
    }
    return m
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    tint: Color? = null,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val theme = LocalLauncherTheme.current
    val wp = LocalWallpaper.current
    val s = shape ?: remember(theme.corner) { RoundedCornerShape(theme.corner) }
    Box(modifier.glass(theme, wp, s, tint ?: theme.glassTint, elevation), content = content)
}
