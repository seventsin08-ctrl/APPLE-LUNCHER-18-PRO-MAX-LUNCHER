package com.ultimate.launcher.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.home.Overlay
import com.ultimate.launcher.ui.theme.LocalMotion
import com.ultimate.launcher.ui.theme.LocalSettings

/** Hosts every full-screen launcher surface above the home screen with matching transitions. */
@Composable
fun Overlays(vm: LauncherViewModel) {
    val s = LocalSettings.current
    val motion = LocalMotion.current
    BackHandler(enabled = vm.overlay != Overlay.None || vm.editMode || vm.menu != null || vm.drag.isDragging) {
        when {
            vm.drag.isDragging -> vm.cancelDrag()
            vm.menu != null -> vm.dismissMenu()
            vm.overlay != Overlay.None -> vm.closeOverlay()
            vm.editMode -> vm.exitEditMode()
        }
    }
    AnimatedContent(
        targetState = vm.overlay,
        transitionSpec = {
            val spec = motion.spring<androidx.compose.ui.unit.IntOffset>()
            val fspec = motion.spring<Float>()
            fun enterFor(o: Overlay) = when (o) {
                Overlay.Spotlight, Overlay.ControlCenter, Overlay.Notifications -> slideInVertically(spec) { -it / 3 } + fadeIn(fspec)
                Overlay.Library -> slideInVertically(spec) { it / 2 } + fadeIn(fspec)
                Overlay.Sidebar -> slideInHorizontally(spec) { if (s.sidebarLeft) -it else it } + fadeIn(fspec)
                is Overlay.Folder -> scaleIn(fspec, initialScale = 0.6f) + fadeIn(fspec)
                else -> scaleIn(fspec, initialScale = 0.92f) + fadeIn(fspec)
            }
            fun exitFor(o: Overlay) = when (o) {
                Overlay.Spotlight, Overlay.ControlCenter, Overlay.Notifications -> slideOutVertically(spec) { -it / 3 } + fadeOut(fspec)
                Overlay.Library -> slideOutVertically(spec) { it / 2 } + fadeOut(fspec)
                Overlay.Sidebar -> slideOutHorizontally(spec) { if (s.sidebarLeft) -it else it } + fadeOut(fspec)
                is Overlay.Folder -> scaleOut(fspec, targetScale = 0.6f) + fadeOut(fspec)
                else -> scaleOut(fspec, targetScale = 0.92f) + fadeOut(fspec)
            }
            ContentTransform(enterFor(targetState), exitFor(initialState))
        },
        label = "overlay",
    ) { ov ->
        Box(Modifier.fillMaxSize()) {
            when (ov) {
                Overlay.None -> SidebarHandle(vm)
                Overlay.Spotlight -> SpotlightOverlay(vm)
                Overlay.Library -> LibraryOverlay(vm)
                is Overlay.Folder -> FolderOverlay(vm, ov.id)
                Overlay.ControlCenter -> ControlCenterOverlay(vm)
                Overlay.Notifications -> NotificationCenterOverlay(vm)
                Overlay.WidgetGallery -> WidgetGalleryOverlay(vm)
                Overlay.PageManager -> PageManagerOverlay(vm)
                Overlay.Sidebar -> SidebarOverlay(vm)
                is Overlay.AppPicker -> AppPickerOverlay(vm, ov)
                is Overlay.Rename -> RenameDialog(vm, ov)
                is Overlay.IconPicker -> IconPickerOverlay(vm, ov.appKey)
                is Overlay.WidgetEditor -> WidgetEditorOverlay(vm, ov.itemId)
                Overlay.Profiles -> ProfilesOverlay(vm)
                Overlay.QuickCustomize -> QuickCustomizeOverlay(vm)
                is Overlay.MoveToPage -> MoveToPageOverlay(vm, ov.ids)
                is Overlay.FolderChooser -> FolderChooserOverlay(vm, ov.ids)
            }
        }
    }
}
