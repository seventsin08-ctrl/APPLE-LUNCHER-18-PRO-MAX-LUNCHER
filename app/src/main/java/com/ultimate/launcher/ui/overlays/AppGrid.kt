package com.ultimate.launcher.ui.overlays

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultimate.launcher.data.apps.AppInfo
import com.ultimate.launcher.ui.common.AppIconImage
import com.ultimate.launcher.ui.home.CoordsRef
import com.ultimate.launcher.ui.home.DragSource
import com.ultimate.launcher.ui.home.IconLabel
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.home.iconGestures
import com.ultimate.launcher.ui.theme.LocalLauncherTheme

/**
 * An app tile used in the App Library, drawers, Spotlight and sidebar. Tap launches; long press
 * opens the app's context menu right on the icon (shortcuts, App info, Uninstall, …) and moving
 * the finger afterwards drags the app onto the home screen.
 */
@Composable
fun AppTile(vm: LauncherViewModel, app: AppInfo, size: Dp, showLabel: Boolean = true, modifier: Modifier = Modifier, onLaunched: () -> Unit = {}) {
    val ref = remember { CoordsRef() }
    Column(
        modifier.onGloballyPositioned { ref.coords = it }.iconGestures(app.key, false, ref,
            onTap = { vm.launch(app); onLaunched() },
            onLongPress = { p, tl ->
                val bounds = ref.coords?.boundsInRoot() ?: androidx.compose.ui.geometry.Rect(tl, tl)
                vm.arm(DragSource.NewApp(app), p, tl, bounds.width)
                vm.showMenu(null, app, bounds, fromLibrary = true)
            }),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIconImage(app, size)
        if (showLabel) { Spacer(Modifier.height(4.dp)); IconLabel(app.label, Modifier.fillMaxWidth()) }
    }
}

/** A list row variant (alphabetical / minimal / compact drawers). */
@Composable
fun AppRow(vm: LauncherViewModel, app: AppInfo, iconSize: Dp, minimal: Boolean = false, onLaunched: () -> Unit = {}) {
    val t = LocalLauncherTheme.current
    val ref = remember { CoordsRef() }
    Row(
        Modifier.fillMaxWidth().onGloballyPositioned { ref.coords = it }.iconGestures(app.key, false, ref,
            onTap = { vm.launch(app); onLaunched() },
            onLongPress = { p, tl ->
                val bounds = ref.coords?.boundsInRoot() ?: androidx.compose.ui.geometry.Rect(tl, tl)
                vm.arm(DragSource.NewApp(app), p, tl, bounds.height)
                vm.showMenu(null, app, bounds, fromLibrary = true)
            }).padding(vertical = if (minimal) 10.dp else 6.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!minimal) { AppIconImage(app, iconSize); Spacer(Modifier.width(12.dp)) }
        Text(app.label + if (app.isWorkProfile) "  · Work" else "", color = t.text, fontSize = if (minimal) 22.sp else 16.sp)
        Box(Modifier.weight(1f))
    }
}
