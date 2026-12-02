package com.ultimate.launcher.ui.theme

import android.graphics.Typeface
import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ultimate.launcher.data.settings.Appearance
import com.ultimate.launcher.data.settings.DarkMode
import com.ultimate.launcher.data.settings.LabelFont
import com.ultimate.launcher.data.settings.LauncherSettings
import com.ultimate.launcher.data.settings.PerformanceProfile
import java.io.File

/** Resolved visual parameters for the active appearance mode. */
@Immutable
data class LauncherTheme(
    val appearance: Appearance,
    val isDark: Boolean,
    val accent: Color,
    val text: Color,
    val secondaryText: Color,
    val glassTint: Color,
    val glassBorder: Color,
    val glassHighlight: Float,
    val solidSurface: Color,
    val panelBackdrop: Color,
    val corner: Dp,
    val blurRadius: Dp,
    val useBlur: Boolean,
    val refraction: Boolean,
    val forceMonochromeIcons: Boolean,
    val labelFont: FontFamily,
    val labelWeight: FontWeight,
    val labelShadow: Boolean,
    val shadowAlpha: Float,
    val dotMatrix: Boolean,
    val highContrast: Boolean,
    val reduceTransparency: Boolean,
)

@Immutable
data class Motion(val speed: Float, val reduce: Boolean) {
    fun <T> spring(stiffness: Float = Spring.StiffnessMediumLow, damping: Float = 0.82f): FiniteAnimationSpec<T> =
        if (reduce) snap() else spring(dampingRatio = damping, stiffness = stiffness * speed * speed)
    fun <T> bouncy(): FiniteAnimationSpec<T> = if (reduce) snap() else spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow * speed * speed)
    fun <T> fade(ms: Int = 220): FiniteAnimationSpec<T> = if (reduce) tween(80) else tween((ms / speed).toInt())
}

val LocalLauncherTheme = staticCompositionLocalOf<LauncherTheme> { error("no theme") }
val LocalMotion = staticCompositionLocalOf { Motion(1f, false) }
val LocalSettings = staticCompositionLocalOf { LauncherSettings() }

/** Wallpaper the launcher renders itself; enables real frosted glass on every API level. */
@Immutable
data class WallpaperImages(val full: ImageBitmap?, val blurred: ImageBitmap?, val screenW: Float, val screenH: Float)
val LocalWallpaper = staticCompositionLocalOf { WallpaperImages(null, null, 1f, 1f) }

fun fontFamily(font: LabelFont, customPath: String): FontFamily = when (font) {
    LabelFont.DEFAULT -> FontFamily.Default
    LabelFont.ROUNDED -> FontFamily.SansSerif
    LabelFont.SERIF -> FontFamily.Serif
    LabelFont.MONO -> FontFamily.Monospace
    LabelFont.CONDENSED -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
    LabelFont.CUSTOM -> runCatching { File(customPath).takeIf { it.exists() }?.let { FontFamily(Font(it)) } }.getOrNull() ?: FontFamily.Default
}

fun resolveTheme(s: LauncherSettings, systemDark: Boolean, wallpaperDark: Boolean?, wallpaperAccent: Color?, safeMode: Boolean): LauncherTheme {
    val dark = when (s.darkMode) { DarkMode.DARK -> true; DarkMode.LIGHT -> false; DarkMode.SYSTEM -> systemDark }
    val a = s.appearance
    val accent = when (a) {
        Appearance.NOTHING -> Color(0xFFD71921)
        Appearance.SAMSUNG -> Color(0xFF3E91FF)
        Appearance.PIXEL -> wallpaperAccent ?: Color(0xFF8AB4F8)
        Appearance.HYPEROS -> Color(0xFF3482FF)
        Appearance.MONOCHROME, Appearance.MATTE_BLACK -> if (dark) Color.White else Color.Black
        Appearance.CUSTOM -> Color(s.accentColor)
        else -> Color(s.accentColor)
    }
    val perfBlur = when (s.performance) {
        PerformanceProfile.MAXIMUM, PerformanceProfile.BALANCED, PerformanceProfile.CUSTOM -> true
        PerformanceProfile.BATTERY, PerformanceProfile.ULTRA_LIGHT -> false
    }
    val glassAlpha = s.glassTransparency.coerceIn(0.02f, 0.95f)
    val (tint, border, highlight, corner) = when (a) {
        Appearance.LIQUID_GLASS -> Quad(if (dark) Color.Black.copy(alpha = glassAlpha * 0.7f) else Color.White.copy(alpha = glassAlpha * 0.6f), Color.White.copy(alpha = 0.45f), 1f, 30.dp)
        Appearance.CLASSIC_IOS -> Quad(if (dark) Color(0xCC1C1C1E) else Color(0xCCF2F2F7), Color.White.copy(alpha = 0.12f), 0.2f, 16.dp)
        Appearance.MODERN_IOS -> Quad(if (dark) Color.Black.copy(alpha = glassAlpha) else Color.White.copy(alpha = glassAlpha * 0.8f), Color.White.copy(alpha = 0.25f), 0.6f, 26.dp)
        Appearance.MONOCHROME -> Quad(if (dark) Color(0x99202020) else Color(0x99E8E8E8), Color.White.copy(alpha = 0.18f), 0.3f, 22.dp)
        Appearance.NOTHING -> Quad(if (dark) Color(0xE6000000) else Color(0xE6F5F5F5), (if (dark) Color.White else Color.Black).copy(alpha = 0.25f), 0f, 18.dp)
        Appearance.SAMSUNG -> Quad(if (dark) Color(0xD9171717) else Color(0xD9FCFCFC), Color.Transparent, 0f, 26.dp)
        Appearance.PIXEL -> Quad(if (dark) Color(0xE61F1F23) else Color(0xE6F3F1F8), Color.Transparent, 0f, 28.dp)
        Appearance.HYPEROS -> Quad(if (dark) Color.Black.copy(alpha = glassAlpha) else Color.White.copy(alpha = glassAlpha), Color.White.copy(alpha = 0.3f), 0.5f, 28.dp)
        Appearance.TRANSPARENT_GLASS -> Quad(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.35f), 0.9f, 30.dp)
        Appearance.DARK_GLASS -> Quad(Color.Black.copy(alpha = 0.42f), Color.White.copy(alpha = 0.18f), 0.6f, 30.dp)
        Appearance.MATTE_BLACK -> Quad(Color(0xF20E0E0E), Color.White.copy(alpha = 0.06f), 0f, 22.dp)
        Appearance.CUSTOM -> Quad(Color(s.customSurface), Color.White.copy(alpha = 0.3f), 0.6f, 28.dp)
    }
    val forceDarkText = a == Appearance.MATTE_BLACK || a == Appearance.DARK_GLASS
    val onWallpaperDark = wallpaperDark ?: true
    val textDark = when {
        a == Appearance.CUSTOM -> Color(s.customText).luminanceApprox() < 0.5f
        forceDarkText -> false
        else -> !dark && !onWallpaperDark && a != Appearance.LIQUID_GLASS
    }
    val text = if (s.highContrast) (if (textDark) Color.Black else Color.White) else if (a == Appearance.CUSTOM) Color(s.customText) else if (textDark) Color(0xFF111111) else Color.White
    val reduceT = s.reduceTransparency || safeMode
    val solid = if (dark || forceDarkText) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    return LauncherTheme(
        appearance = a,
        isDark = dark || forceDarkText,
        accent = if (s.colorblindFriendly) Color(0xFF0072B2) else accent,
        text = text,
        secondaryText = text.copy(alpha = 0.7f),
        glassTint = if (reduceT) solid else if (s.highContrast) tint.copy(alpha = (tint.alpha + 0.3f).coerceAtMost(1f)) else tint,
        glassBorder = if (s.highContrast) text.copy(alpha = 0.6f) else border,
        glassHighlight = if (s.glassRefraction) highlight else 0f,
        solidSurface = solid,
        panelBackdrop = if (a == Appearance.MATTE_BLACK) Color(0xF2000000) else Color.Black.copy(alpha = if (dark) 0.35f else 0.18f),
        corner = corner,
        blurRadius = s.glassBlur.dp,
        useBlur = perfBlur && !reduceT && Build.VERSION.SDK_INT >= 31,
        refraction = s.glassRefraction && !reduceT,
        forceMonochromeIcons = a == Appearance.MONOCHROME || a == Appearance.NOTHING,
        labelFont = if (a == Appearance.NOTHING && s.labelFont == LabelFont.DEFAULT) FontFamily.Monospace else fontFamily(s.labelFont, s.customFontPath),
        labelWeight = if (a == Appearance.SAMSUNG || a == Appearance.PIXEL) FontWeight.Medium else FontWeight.Normal,
        labelShadow = !textDark,
        shadowAlpha = s.shadowIntensity,
        dotMatrix = a == Appearance.NOTHING,
        highContrast = s.highContrast,
        reduceTransparency = reduceT,
    )
}

private data class Quad(val a: Color, val b: Color, val c: Float, val d: Dp)

fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

@Composable
fun LauncherThemeProvider(
    settings: LauncherSettings,
    wallpaperDark: Boolean?,
    wallpaperAccent: Color?,
    wallpaper: WallpaperImages,
    safeMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val sysDark = isSystemInDarkTheme()
    val theme = remember(settings, sysDark, wallpaperDark, wallpaperAccent, safeMode) { resolveTheme(settings, sysDark, wallpaperDark, wallpaperAccent, safeMode) }
    val motion = remember(settings.animationSpeed, settings.reduceMotion, settings.performance) {
        Motion(settings.animationSpeed.coerceIn(0.3f, 3f), settings.reduceMotion || settings.performance == PerformanceProfile.ULTRA_LIGHT)
    }
    val scheme = if (theme.isDark) darkColorScheme(primary = theme.accent, surface = Color(0xFF1C1C1E), background = Color.Black)
    else lightColorScheme(primary = theme.accent, surface = Color(0xFFF2F2F7), background = Color.White)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalLauncherTheme provides theme,
            LocalMotion provides motion,
            LocalSettings provides settings,
            LocalWallpaper provides wallpaper,
            content = content,
        )
    }
}
