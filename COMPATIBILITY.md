# Compatibility

| Area | Current target | Validation |
|---|---|---|
| Android | API 29+ (Android 10 and newer) | Compiled against API 35; no device runtime available in this environment |
| Phone portrait | Adaptive 4–6 columns; compact-height two-row mode | Build and lint only; device layout not exercised |
| Phone landscape | Uses available width and compact-height layout | Not exercised on a device |
| Tablets and foldables | Uses Compose constraints and the same grid engine | Not exercised; dedicated posture/layout tuning remains in development |
| Refresh rates | Uses Compose/Android frame scheduling | No frame pacing measurements collected |
| Runtime services | None required | Offline-first; no Node.js or remote service |

The launcher uses public `LauncherApps` and `RoleManager` APIs. Manufacturer-specific and privileged system features remain device-dependent or unsupported as described in [FEATURES.md](FEATURES.md).
