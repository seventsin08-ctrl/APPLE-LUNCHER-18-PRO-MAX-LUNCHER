# Ultimate Apple Launcher

An Android-native launcher foundation inspired by the supplied Apple Liquid Glass brief. The current build focuses on the first usable slice: HOME role registration, installed application discovery and launching, pageable home placement, a persistent dock, app drawer search, and local placement/preferences storage.

## Build

Requirements: Android SDK Platform 35, Build Tools 35.0.0, JDK 17 or newer, and Gradle 8.11.1 (or use the included Gradle wrapper).

```sh
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Install with `adb install -r app/build/outputs/apk/debug/app-debug.apk`, then choose **Ultimate Launcher** as the system Home app. The app can also open Android's default-app settings from its welcome prompt.

## Current implementation

- Android 10+ HOME activity with system default-launcher request.
- Installed launcher activity discovery through `LauncherApps`; app launches go through the system API.
- Horizontally paged home grid with long-press drag reordering.
- Four-slot floating dock; edit mode toggles an app between dock and home.
- Searchable app drawer.
- Room-backed home and dock positions; DataStore-backed grid and label preferences.
- Adaptive 4–6 column grid based on available width; system insets and dark glass styling.

## Feature tracking

| Status | Scope |
|---|---|
| Implemented and build-verified | HOME registration, installed-app list, app launch, paging, drag reorder, dock assignment, app search, Room/DataStore persistence wiring |
| Implemented but untested on device | Default-launcher chooser, package-change refresh, small/large screen behavior, orientation changes |
| In development | Folder engine, multi-select editing, app categories, theme customization, backups, responsive tablet/foldable tuning |
| Permission-dependent | Native widgets, notification dashboard/listener, overlay activities, usage-based suggestions, contacts/calendar search |
| Device-dependent | Split-screen shortcuts, lock-screen companion behavior, system settings controls, manufacturer features |
| Unsupported by public Android APIs | Replacing secure keyguard, privileged system toggles, silent uninstall, fake Recents, privileged battery/CPU boosting |

## Architecture

Native Kotlin + Jetpack Compose. LauncherApps is used for app discovery and launch. Room stores app placement; Preferences DataStore stores launcher preferences. No Node.js service or network backend is used at runtime.

## Limitations

This is the foundation of a larger launcher, not the entire feature list in the project brief. Widget hosting, folders, notifications, Dynamic Island-style overlay, Control Center, backup encryption, and focus automation are not claimed as implemented. Android permission, role, and manufacturer restrictions will be surfaced as these phases are built.
