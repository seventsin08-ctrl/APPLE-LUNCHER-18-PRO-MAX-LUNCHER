# Ultimate Launcher

A native Android home-screen launcher (Kotlin + Jetpack Compose) with an Apple-inspired Liquid Glass
look and Android-style flexibility: home pages with drag & drop, dynamic folders, a floating dock,
App Library and seven drawer styles, Spotlight search, ~40 launcher widgets plus Android widgets,
Control Center, Notification Center, an optional Dynamic Island, StandBy, 12 appearance modes,
gestures, focus profiles, automation, PIN/biometric protection and encrypted backups.

It is a real launcher (registers for `HOME`), works offline, and never needs root, an accessibility
service or a server.

## Install

1. Copy `dist/UltimateLauncher-1.0.0.apk` to the phone and open it (allow "install unknown apps").
2. Press Home and choose **Ultimate Launcher**, or Settings › Apps › Default apps › Home app.
3. Follow the short onboarding. Every extra permission is optional.

`dist/UltimateLauncher-1.0.0.apk` is the minified release build signed with a local *debug* key, so it
can be installed for testing but is not a store release. Requires Android 10 (API 29) or newer.

## Build

Requirements: JDK 17+, Android SDK 35 (platform + build-tools 35.0.0).

```bash
./gradlew :app:testDebugUnitTest      # unit tests
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease        # minified release (unsigned unless keystore.properties exists)
```

Release signing: create an untracked `keystore.properties` in the project root:

```
storeFile=/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

`keystore.properties`, `*.jks` and `*.keystore` are git-ignored. No keys are in this repository.

## Using it

| Action | How |
|---|---|
| App menu (shortcuts, App info, **Uninstall**, Remove, Edit…) | Long-press an app — the icon lifts out of the blurred home screen with its menu attached |
| Move an app | Long-press, then move your finger (or hold briefly in edit mode) |
| Make a folder | Drop an app on the centre of another app |
| Edit mode (jiggle) | Long-press empty space, or pinch in |
| Spotlight | Swipe down in the middle, or tap **Search** |
| Notification Center / Control Center | Swipe down from the top-left / top-right area |
| App Library | Swipe up |
| Smart Sidebar | Tap or swipe the small handle on the screen edge |
| Widgets | Edit mode › **+**, or pinch out |

## Project layout

```
app/src/main/java/com/ultimate/launcher/
  core/          AppGraph (DI), Application, crash recovery
  data/          Room DB, DataStore settings, apps (LauncherApps), layout + GridEngine,
                 icons & icon packs, notifications & media, search, backup/crypto, automation
  system/        System controls, Dynamic Island service, device admin, receivers
  ui/home/       Home screen, drag & drop, context menu, view model
  ui/overlays/   Spotlight, App Library, folders, Control Center, Notification Center, gallery…
  ui/widgets/    Android widget host + launcher widgets
  ui/settings/   Searchable settings (40 categories) and sub-screens
  ui/tools/      Notes, to-do, reminders, habits, timer, calculator, dashboard
  ui/standby/    StandBy / lock-screen companion
```

More: [Features & status](docs/FEATURES.md) · [Permissions](docs/PERMISSIONS.md) ·
[Compatibility](docs/COMPATIBILITY.md) · [Known limitations](docs/KNOWN_LIMITATIONS.md) ·
[Design decisions](docs/DECISIONS.md) · [Changelog](CHANGELOG.md)
