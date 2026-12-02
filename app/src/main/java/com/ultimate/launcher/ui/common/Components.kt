package com.ultimate.launcher.ui.common

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultimate.launcher.core.AppGraph
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.icons.IconProvider
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalMotion
import com.ultimate.launcher.ui.theme.LocalSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Current icon render style derived from settings + theme. */
@Composable
fun iconStyle(): IconProvider.Style {
    val s = LocalSettings.current
    val t = LocalLauncherTheme.current
    return IconProvider.Style(s.iconShape, s.iconPack, s.monochromeIcons || t.forceMonochromeIcons)
}

/** Loads an app icon asynchronously (cached), drawing nothing until it is ready. */
@Composable
fun AppIconImage(app: AppInfo, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }.coerceAtLeast(8)
    val style = iconStyle()
    val icons = remember { AppGraph.get(ctx).icons }
    var bmp by remember(app.key, app.customIcon, px, style) { mutableStateOf<ImageBitmap?>(icons.cached(app, px, style)?.asImageBitmap()) }
    LaunchedEffect(app.key, app.customIcon, px, style) {
        if (bmp == null) bmp = withContext(Dispatchers.IO) { icons.icon(app, px, style) }.asImageBitmap()
    }
    Box(modifier.size(size)) {
        bmp?.let { Image(it, contentDescription = null, modifier = Modifier.size(size)) }
    }
}

@Composable
fun BitmapImage(bitmap: Bitmap, size: Dp, modifier: Modifier = Modifier) {
    val img = remember(bitmap) { bitmap.asImageBitmap() }
    Image(img, null, modifier.size(size))
}

/** Pressable modifier with a spring scale-down (button press animation) and haptics. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, role: Role = Role.Button, label: String? = null, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val motion = LocalMotion.current
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, motion.spring(), label = "press")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(src, indication = null, enabled = enabled, role = role, onClickLabel = label, onClick = onClick)
}

@Composable
fun GlassButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val t = LocalLauncherTheme.current
    GlassSurface(modifier.pressable(label = text, onClick = onClick), shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, null, tint = t.text, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
            Text(text, color = t.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
fun GlassIconButton(icon: ImageVector, description: String, modifier: Modifier = Modifier, size: Dp = 44.dp, tint: Color? = null, onClick: () -> Unit) {
    val t = LocalLauncherTheme.current
    GlassSurface(modifier.size(size).pressable(label = description, onClick = onClick), shape = CircleShape) {
        Icon(icon, description, tint = tint ?: t.text, modifier = Modifier.align(Alignment.Center).size(size * 0.45f))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val t = LocalLauncherTheme.current
    Text(text, color = t.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp))
}

@Composable
fun MenuRow(text: String, icon: ImageVector?, modifier: Modifier = Modifier, destructive: Boolean = false, trailing: (@Composable RowScope.() -> Unit)? = null, onClick: () -> Unit) {
    val t = LocalLauncherTheme.current
    val c = if (destructive) Color(0xFFFF453A) else t.text
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, color = c, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        trailing?.invoke(this)
        if (icon != null) Icon(icon, null, tint = c, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun Badge(count: Int, modifier: Modifier = Modifier, dot: Boolean = false) {
    if (count <= 0) return
    Box(
        modifier.size(if (dot) 10.dp else 20.dp).background(Color(0xFFFF3B30), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!dot) Text(if (count > 99) "99+" else count.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun Pill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t = LocalLauncherTheme.current
    Box(
        modifier
            .background(if (selected) t.accent else t.text.copy(alpha = 0.12f), RoundedCornerShape(50))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = if (selected) Color.White else t.text, fontSize = 14.sp, maxLines = 1) }
}

@Composable
fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val t = LocalLauncherTheme.current
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = t.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Text(subtitle, color = t.secondaryText, fontSize = 14.sp)
        action?.invoke()
    }
}
