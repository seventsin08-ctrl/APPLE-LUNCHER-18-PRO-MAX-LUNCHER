# Compatibility

| Area | Support |
|---|---|
| Android version | 10 (API 29) – 15 (API 35); targetSdk 35 |
| Real-time Compose blur behind panels | Android 12+ (`RenderEffect`); older versions use the frosted launcher wallpaper + tint |
| Cross-window blur of the *system* wallpaper | Android 12+ on devices with cross-window blur enabled |
| Glass on launcher-owned wallpaper | All versions (pre-blurred, down-sampled copy) |
| Themed/monochrome icons | Android 13+ native; grayscale fallback before |
| Work profile | Yes (Personal/Work tabs, badged icons) |
| Private Space (Android 15) | Shown if Android exposes the profile to launchers; not specially handled |
| Tablets | Separate tablet grid (both orientations) |
| Phone landscape | Read-only remapped view of the portrait layout |
| Foldables | Follows window size: tablet grid when the smallest width ≥ 600 dp |
| Refresh rate | Compose follows the display rate (60–144 Hz); no frame cap |
| Cutouts / insets | Content respects safe-drawing insets; island centres on the top cutout |
| Floating windows | Only where freeform windowing is enabled |
| Split screen | Uses `FLAG_ACTIVITY_LAUNCH_ADJACENT`; behaviour is device-dependent |
