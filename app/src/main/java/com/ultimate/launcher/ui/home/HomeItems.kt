package com.ultimate.launcher.ui.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.data.db.ItemEntity
import com.ultimate.launcher.data.layout.GridEngine
import com.ultimate.launcher.data.settings.BadgeStyle
import com.ultimate.launcher.ui.common.AppIconImage
import com.ultimate.launcher.ui.common.Badge
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalMotion
import com.ultimate.launcher.ui.theme.LocalSettings
import kotlin.math.abs

/** Small, per-item phase-shifted wobble used in edit (jiggle) mode. */
@Composable
fun Modifier.jiggle(enabled: Boolean, seed: Long): Modifier {
    val s = LocalSettings.current
    val m = LocalMotion.current
    if (!enabled || !s.jiggle || m.reduce) return this
    val t = rememberInfiniteTransition(label = "jiggle")
    val dur = 120 + (abs(seed) % 4).toInt() * 12
    val r by t.animateFloat(-1.6f, 1.6f, infiniteRepeatable(tween(dur), RepeatMode.Reverse), label = "rot")
    return this.graphicsLayer { rotationZ = if (seed % 2 == 0L) r else -r }
}

@Composable
fun IconLabel(text: String, modifier: Modifier = Modifier, size: Float? = null) {
    val s = LocalSettings.current
    val t = LocalLauncherTheme.current
    if (!s.showLabels) return
    val fs = (size ?: s.labelSize) * if (s.seniorMode) 1.25f else 1f
    Text(
        text,
        modifier = modifier,
        color = t.text,
        style = TextStyle(
            fontSize = fs.sp, fontFamily = t.labelFont, fontWeight = t.labelWeight, textAlign = TextAlign.Center,
            shadow = if (t.labelShadow) Shadow(Color.Black.copy(alpha = 0.45f), blurRadius = 6f) else null,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** An app or shortcut icon with label, badge, jiggle, delete and selection affordances. */
@Composable
fun AppIconCell(
    app: AppInfo?,
    label: String,
    iconSize: Dp,
    badge: Int,
    editMode: Boolean,
    selected: Boolean?,
    seed: Long,
    showLabel: Boolean = true,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val s = LocalSettings.current
    Column(
        modifier.semantics { contentDescription = label + if (badge > 0) ", $badge notifications" else "" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.jiggle(editMode, seed)) {
            if (app != null) AppIconImage(app, iconSize)
            else Box(Modifier.size(iconSize).background(Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(iconSize * 0.22f)))
            if (!editMode && s.badgeStyle != BadgeStyle.NONE && badge > 0) Badge(badge, Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp), dot = s.badgeStyle == BadgeStyle.DOT)
            if (editMode && onRemove != null && selected == null) {
                Box(
                    Modifier.align(Alignment.TopStart).offset((-6).dp, (-6).dp).size(22.dp).clip(CircleShape)
                        .background(Color(0xE6555555)).clickable(onClickLabel = "Remove $label", onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Remove, "Remove", tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
            if (selected != null) {
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(22.dp).clip(CircleShape)
                        .background(if (selected) Color(0xFF0A84FF) else Color.Black.copy(alpha = 0.35f))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
        if (showLabel && s.showLabels) {
            Spacer(Modifier.height(5.dp))
            IconLabel(label, Modifier.fillMaxWidth().padding(horizontal = 2.dp))
        }
    }
}

/**
 * Folder icon with dynamic sizing: 1 app → single large mini icon, 2 → side by side,
 * 3–4 → 2×2, 5–9 → 3×3, more → 3×3 plus a page hint.
 */
@Composable
fun FolderIcon(
    children: List<Pair<ItemEntity, AppInfo?>>,
    title: String,
    iconSize: Dp,
    badge: Int,
    editMode: Boolean,
    seed: Long,
    highlighted: Boolean,
    locked: Boolean,
    selected: Boolean?,
    showLabel: Boolean = true,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val s = LocalSettings.current
    val scale by animateFloatAsState(if (highlighted) 1.18f else 1f, LocalMotion.current.spring(), label = "folderHover")
    val count = children.size
    val n = GridEngine.folderPreviewGrid(count)
    Column(modifier.semantics { contentDescription = "Folder $title, $count apps" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.jiggle(editMode, seed).graphicsLayer { scaleX = scale; scaleY = scale }) {
            GlassSurface(Modifier.size(iconSize), shape = RoundedCornerShape(iconSize * 0.24f), tint = if (s.folderStyle == com.ultimate.launcher.data.settings.SurfaceStyle.SOLID) Color(s.folderColor).copy(alpha = 1f) else if (s.folderStyle == com.ultimate.launcher.data.settings.SurfaceStyle.TRANSPARENT) Color.White.copy(alpha = 0.05f) else Color(s.folderColor)) {
                if (locked) Icon(Icons.Rounded.Lock, "Protected", tint = Color.White, modifier = Modifier.align(Alignment.Center).size(iconSize * 0.4f))
                else {
                    val pad = iconSize * 0.12f
                    val gap = iconSize * 0.05f
                    val cell = when (count) {
                        1 -> iconSize * 0.62f
                        2 -> (iconSize - pad * 2 - gap) / 2
                        else -> (iconSize - pad * 2 - gap * (n - 1)) / n
                    }
                    val shown = children.take(if (count <= 1) 1 else n * n)
                    Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(gap)) {
                        shown.chunked(if (count == 2) 2 else n).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { (_, app) ->
                                    if (app != null) AppIconImage(app, cell) else Box(Modifier.size(cell).background(Color.Gray, RoundedCornerShape(cell * 0.22f)))
                                }
                            }
                        }
                    }
                    if (count > 9) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp).size(4.dp).background(Color.White.copy(alpha = 0.8f), CircleShape))
                }
            }
            if (!editMode && badge > 0 && s.badgeStyle != BadgeStyle.NONE) Badge(badge, Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp), dot = s.badgeStyle == BadgeStyle.DOT)
            if (editMode && onRemove != null && selected == null) {
                Box(
                    Modifier.align(Alignment.TopStart).offset((-6).dp, (-6).dp).size(22.dp).clip(CircleShape).background(Color(0xE6555555)).clickable(onClickLabel = "Remove folder", onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Remove, "Remove", tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
            if (selected != null) {
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(22.dp).clip(CircleShape)
                        .background(if (selected) Color(0xFF0A84FF) else Color.Black.copy(alpha = 0.35f)).border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
        if (showLabel && s.showLabels) {
            Spacer(Modifier.height(5.dp))
            IconLabel(title, Modifier.fillMaxWidth().padding(horizontal = 2.dp))
        }
    }
}

/** Large ("super") folder occupying 2×2 cells: apps launch directly, tap the corner to open. */
@Composable
fun LargeFolder(
    children: List<Pair<ItemEntity, AppInfo?>>,
    title: String,
    editMode: Boolean,
    seed: Long,
    onLaunch: (ItemEntity) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalLauncherTheme.current
    Column(modifier.jiggle(editMode, seed), horizontalAlignment = Alignment.CenterHorizontally) {
        GlassSurface(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp)) {
            val visible = children.take(if (children.size > 4) 3 else 4)
            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                visible.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { (item, app) ->
                            Box(Modifier.clickable(enabled = !editMode, onClickLabel = app?.label) { onLaunch(item) }) {
                                if (app != null) AppIconImage(app, 46.dp)
                            }
                        }
                        if (row.size == 1 && children.size > 4) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(t.text.copy(alpha = 0.12f)).clickable(onClickLabel = "Open folder", onClick = onOpen), contentAlignment = Alignment.Center) {
                                Text("+${children.size - 3}", color = t.text, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        IconLabel(title)
    }
}

@Composable
fun rememberSeed(id: Long) = remember(id) { id * 7919 }
