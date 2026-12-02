package com.ultimate.launcher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.ultimate.launcher.data.db.Containers
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.ui.common.MenuRow
import com.ultimate.launcher.ui.theme.GlassSurface
import com.ultimate.launcher.ui.theme.LocalLauncherTheme
import com.ultimate.launcher.ui.theme.LocalMotion
import com.ultimate.launcher.ui.theme.LocalSettings

/** Glass long-press menu with app shortcuts and item actions, positioned near the pressed item. */
@Composable
fun ContextMenuLayer(vm: LauncherViewModel) {
    val target = vm.menu ?: return
    val t = LocalLauncherTheme.current
    val s = LocalSettings.current
    val density = LocalDensity.current
    val conf = LocalConfiguration.current
    val appear by animateFloatAsState(1f, LocalMotion.current.bouncy(), label = "menu")
    val item = target.item
    val app = target.app ?: item?.let { vm.appFor(it) }
    val screenH = with(density) { conf.screenHeightDp.dp.toPx() }
    val screenW = with(density) { conf.screenWidthDp.dp.toPx() }
    val menuW = with(density) { 260.dp.toPx() }
    val below = target.anchor.bottom < screenH * 0.55f
    val x = (target.anchor.center.x - menuW / 2).coerceIn(with(density) { 12.dp.toPx() }, screenW - menuW - with(density) { 12.dp.toPx() })
    val close = { vm.dismissMenu() }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { vm.dismissMenu() } }) {
        // iOS-style: the held app is lifted out of the blurred Home Screen, in place.
        if (app != null && (item == null || item.type == ItemType.APP || item.type == ItemType.SHORTCUT)) {
            val iconPx = minOf(target.anchor.width, target.anchor.height * 0.8f).coerceAtLeast(1f)
            val iconDp = with(density) { iconPx.toDp() }
            com.ultimate.launcher.ui.common.AppIconImage(
                app, iconDp,
                Modifier.offset { IntOffset((target.anchor.center.x - iconPx / 2).toInt(), target.anchor.top.toInt()) }
                    .graphicsLayer { val sc = 1f + 0.1f * appear; scaleX = sc; scaleY = sc; shadowElevation = 30f * appear },
            )
        }
        GlassSurface(
            Modifier
                .offset { IntOffset(x.toInt(), if (below) (target.anchor.bottom + 12.dp.toPx()).toInt() else 0) }
                .then(if (!below) Modifier.offset { IntOffset(0, (target.anchor.top - 12.dp.toPx()).toInt()) }.graphicsLayer { translationY = -size.height } else Modifier)
                .width(260.dp)
                .graphicsLayer { scaleX = 0.85f + 0.15f * appear; scaleY = 0.85f + 0.15f * appear; alpha = appear; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, if (below) 0f else 1f) },
            elevation = 18.dp,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (app != null && (item == null || item.type == ItemType.APP || item.type == ItemType.SHORTCUT)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly) {
                        QuickAction(Icons.Rounded.Info, "App info") { vm.g.apps.openAppInfo(app); close() }
                        if (!app.isSystemApp) QuickAction(Icons.Rounded.Delete, "Uninstall", destructive = true) { vm.uninstall(app); close() }
                        if (item != null) QuickAction(Icons.Rounded.RemoveCircleOutline, "Remove") { if (item.container > 0) vm.removeFromFolder(item) else vm.removeItems(listOf(item.id)); close() }
                        else QuickAction(Icons.Rounded.AddToHomeScreen, "Add") { vm.addToHome(app); close() }
                        QuickAction(Icons.Rounded.Edit, "Edit") { vm.overlay = Overlay.Rename(null, app.key); close() }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = t.text.copy(alpha = 0.15f))
                }
                // App shortcuts (requires being the default launcher)
                vm.menuShortcuts.forEach { sc ->
                    val icon = remember(sc.id) { vm.g.apps.shortcutIcon(sc, density.density.toInt() * 160)?.let { d -> runCatching { d.toBitmap(64, 64).asImageBitmap() }.getOrNull() } }
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.g.apps.startShortcut(sc); close() }.padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text(sc.shortLabel?.toString() ?: "", color = t.text, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        icon?.let { Image(it, null, Modifier.size(22.dp)) }
                    }
                }
                if (vm.menuShortcuts.isNotEmpty()) HorizontalDivider(thickness = 6.dp, color = t.text.copy(alpha = 0.08f))

                if (item != null && (item.type == ItemType.CUSTOM_WIDGET || item.type == ItemType.APP_WIDGET || item.type == ItemType.STACK)) {
                    Text(vm.labelFor(item).ifBlank { "Widget" }, color = t.secondaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(16.dp, 10.dp))
                    if (item.type == ItemType.CUSTOM_WIDGET) MenuRow("Edit widget", Icons.Rounded.Tune) { vm.overlay = Overlay.WidgetEditor(item.id); close() }
                    if (item.type == ItemType.APP_WIDGET && vm.g.widgets.info(item.appWidgetId)?.configure != null) MenuRow("Configure", Icons.Rounded.Tune) { vm.host?.requestWidgetConfigure(item.appWidgetId); close() }
                    MenuRow("Resize", Icons.Rounded.AspectRatio) { vm.enterEditMode(); vm.resizeTarget = item.id; close() }
                    if (item.type == ItemType.STACK) MenuRow(if (item.widgetKind == "SMART") "Smart rotation: on" else "Smart rotation: off", Icons.Rounded.GridView) {
                        vm.updateItem(item.copy(widgetKind = if (item.widgetKind == "SMART") "MANUAL" else "SMART")); close()
                    }
                    if (item.type == ItemType.CUSTOM_WIDGET) MenuRow("Duplicate", Icons.Rounded.ContentCopy) { vm.duplicateWidget(item); close() }
                    MenuRow(if (item.locked) "Unlock position" else "Lock position", if (item.locked) Icons.Rounded.LockOpen else Icons.Rounded.Lock) { vm.updateItem(item.copy(locked = !item.locked)); close() }
                    MenuRow("Edit Home Screen", Icons.Rounded.GridView) { vm.enterEditMode(); close() }
                    MenuRow("Remove widget", Icons.Rounded.Delete, destructive = true) { vm.removeItems(listOf(item.id)); close() }
                } else if (item != null && item.type == ItemType.FOLDER) {
                    MenuRow("Rename folder", Icons.Rounded.Edit) { vm.overlay = Overlay.Rename(item.id, null); close() }
                    MenuRow(if (item.spanX >= 2) "Small folder" else "Large folder", Icons.Rounded.AspectRatio) { vm.resizeItem(item.id, if (item.spanX >= 2) 1 else 2, if (item.spanX >= 2) 1 else 2); close() }
                    val protected = item.id in s.protectedFolders
                    MenuRow(if (protected) "Remove protection" else "Protect folder", if (protected) Icons.Rounded.LockOpen else Icons.Rounded.Lock) {
                        close()
                        vm.host?.authenticate(if (protected) "Remove folder protection" else "Protect folder") {
                            vm.updateSettings { it.copy(protectedFolders = if (protected) it.protectedFolders - item.id else it.protectedFolders + item.id) }
                        }
                    }
                    MenuRow("Hide folder", Icons.Rounded.VisibilityOff) { vm.updateSettings { it.copy(hiddenFolders = it.hiddenFolders + item.id) }; vm.host?.toast("Folder hidden. Restore it from Settings › Hidden Applications"); close() }
                    if (item.container != Containers.DOCK) MenuRow("Move to dock", Icons.Rounded.PushPin) { vm.moveItemToDock(item); close() }
                    MenuRow("Edit Home Screen", Icons.Rounded.GridView) { vm.enterEditMode(); close() }
                    MenuRow("Remove folder", Icons.Rounded.Delete, destructive = true) { vm.removeItems(listOf(item.id)); close() }
                } else if (app != null) {
                    Text(app.label + if (app.isWorkProfile) " (Work)" else "", color = t.secondaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(16.dp, 10.dp))
                    if (target.fromLibrary) MenuRow("Add to Home Screen", Icons.Rounded.AddToHomeScreen) { vm.addToHome(app); close() }
                    MenuRow("Rename", Icons.Rounded.Edit) { vm.overlay = Overlay.Rename(null, app.key); close() }
                    MenuRow("Change icon", Icons.Rounded.Image) { vm.overlay = Overlay.IconPicker(app.key); close() }
                    if (item != null && item.container != Containers.DOCK && item.container <= 0) MenuRow("Add to folder", Icons.Rounded.CreateNewFolder) { vm.overlay = Overlay.FolderChooser(listOf(item.id)); close() }
                    if (item?.container != Containers.DOCK) MenuRow("Pin to dock", Icons.Rounded.PushPin) { if (item != null) vm.moveItemToDock(item) else vm.pinToDock(app); close() }
                    MenuRow("Split screen", Icons.Rounded.VerticalSplit) { vm.openSplit(app); close() }
                    if (vm.g.controls.supportsFreeform()) MenuRow("Floating window", Icons.Rounded.PictureInPicture) { vm.openFloating(app); close() }
                    MenuRow("Share", Icons.Rounded.Share) { vm.shareApp(app); close() }
                    MenuRow("Hide app", Icons.Rounded.VisibilityOff) { vm.hideApps(listOf(app.key)); close() }
                    if (item != null) MenuRow(if (item.container > 0) "Remove from folder" else "Remove from Home Screen", Icons.Rounded.RemoveCircleOutline) {
                        if (item.container > 0) vm.removeFromFolder(item) else vm.removeItems(listOf(item.id)); close()
                    }
                    if (!target.fromLibrary) MenuRow("Edit Home Screen", Icons.Rounded.GridView) { vm.enterEditMode(); close() }
                    if (!app.isSystemApp) MenuRow("Uninstall", Icons.Rounded.Delete, destructive = true) { vm.uninstall(app); close() }
                    else MenuRow("Open in system settings", Icons.AutoMirrored.Rounded.OpenInNew) { vm.g.apps.openAppInfo(app); close() }
                }
            }
        }
    }
}


/** Circular quick action shown at the top of an app's long-press menu. */
@Composable
private fun QuickAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, destructive: Boolean = false, onClick: () -> Unit) {
    val t = LocalLauncherTheme.current
    val c = if (destructive) androidx.compose.ui.graphics.Color(0xFFFF453A) else t.text
    Column(
        Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).clickable(onClickLabel = label, onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.copy(alpha = 0.14f)), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.Icon(icon, label, tint = c, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = c, fontSize = 11.sp, maxLines = 1)
    }
}
