# Design decisions

- **Name**: "Ultimate Launcher" (package `com.ultimate.launcher`) — no Apple trademarks in the app name or assets.
- **Single Gradle module with layered packages** (core / data / system / ui) to keep build times short; the
  `data` layer has no Compose dependency and the grid engine is pure Kotlin (unit tested).
- **Manual DI** (`AppGraph`) instead of Hilt: faster startup, fewer generated classes.
- **Settings as one JSON document in DataStore**: atomic updates, trivial export/import, tolerant of
  unknown/missing keys for old backups.
- **Launcher-owned wallpaper by default**: rendering the wallpaper ourselves lets every glass surface show
  a genuinely frosted slice of it on all Android versions, using a small pre-blurred bitmap instead of
  per-frame blur. "System wallpaper" mode remains available.
- **Root-level drag tracking**: drags are tracked at the window root so they survive page changes and
  overlays closing; cancel/back always restores state (no floating or duplicated icons).
- **Undo**: every layout mutation snapshots pages/items first (last 15 steps).
- **Phone landscape is read-only** to avoid two diverging layouts silently overwriting each other.
- **No nested folders**: keeps drag targets unambiguous.
