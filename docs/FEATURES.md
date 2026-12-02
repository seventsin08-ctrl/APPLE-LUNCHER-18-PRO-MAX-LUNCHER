# Feature tracker

Status key:
- **Tested** — implemented and covered by unit tests (`app/src/test`).
- **Untested** — implemented and compiles; not yet exercised on a device/emulator.
- **Device-dependent** / **Permission-dependent** — implemented; works only where noted.
- **Unsupported** — not possible with public Android APIs (see KNOWN_LIMITATIONS.md).
- **Not implemented** — out of scope for 1.0.

| Area | Feature | Status |
|---|---|---|
| Core | Default launcher registration (HOME), Home-button returns to default page | Untested |
| Core | App loading for all profiles, install/remove/update detection | Untested |
| Core | Room persistence of pages/items/dock/folders, DataStore settings | Untested |
| Grid | Placement, reflow (auto-align and free modes), overflow to next page, grid remap | **Tested** |
| Home | Multiple pages: add / remove / rename / reorder / hide / duplicate / default | Untested |
| Home | Horizontal, vertical and infinite paging; dots/line/number indicators; search pill | Untested |
| Home | Grid presets 3×4 … 7×8 and custom; landscape & tablet grids; margins; icon/label size | Untested |
| Home | Hide labels, custom names, custom icons (image or icon pack), layout lock, undo (15 steps) | Untested |
| Home | Automatic organisation by category, compaction | Untested |
| Editing | Jiggle mode, remove badges, widget gallery, pages, wallpaper, customize, grid, lock | Untested |
| Editing | **Long-press app menu on the app: lifted icon + quick actions (App info, Uninstall, Remove, Edit), shortcuts, rename, change icon, add to folder, pin to dock, hide, share** | Untested |
| Editing | Split screen action | Device-dependent |
| Editing | Floating window action (shown only when freeform is supported) | Device-dependent |
| Editing | Multi-select: folder, move to page, remove, hide, uninstall (Android confirmation), drag together | Untested |
| Drag | Live reflow preview, edge page flip + new page, dock drop, folder drop, cancel safety | Untested |
| Folders | Create by drop, auto/manual name, colour, glass/transparent/solid, large 2×2 folders | Untested |
| Folders | Dynamic preview sizing (1 / 2 / 2×2 / 3×3 / paged), pages, search, sort, badges | Partly tested (sizing logic) |
| Folders | App picker with search, multi-select, exclusive grouping; drag out; empty auto-removal | Untested |
| Folders | Protected (biometric/PIN) and hidden folders | Untested |
| Folders | Nested folders | Not implemented |
| Dock | 3–8 slots, folders in dock, suggestions, auto-hide, floating, glass/transparent/solid, colour/height/opacity/radius, badges, per-profile dock | Untested |
| Library | App Library groups (Suggestions, Recently Added, categories), expand category | Untested |
| Library | Grid / vertical / paged / A–Z list / minimal / categorized / compact drawers; sort by name/install/usage/category | Untested |
| Library | Hidden section (auth), work tab, drag to home, disable swipe-up | Untested |
| Search | Fuzzy/typo-tolerant matching, calculator, unit conversions | **Tested** |
| Search | Apps, shortcuts, contacts, calendar, media files, settings, notes, web, history, voice | Permission-dependent |
| Widgets | Android widgets (bind, configure, resize, size hints), long-press on widgets | Untested |
| Widgets | 40 launcher widgets incl. clocks, calendar, agenda, battery, storage, memory, device, CPU, network, music, photo, slideshow, notes, sticky, to-do, reminders, habits, countdown, timer, stopwatch, calculator, screen time, shortcuts, frequent, suggestions, contacts, quick settings, flashlight, quote, text, image, spacer | Untested |
| Widgets | Resize handle, move, stack by drop, Smart Stack rotation, duplicate, lock, edit appearance | Untested |
| Widgets | Widget designer (text, clock, date, battery, shapes, images) | Untested |
| Widgets | Weather (open-meteo, opt-in) | Untested |
| Widgets | Fitness data | Not implemented |
| Island | Overlay on cutout, media + waveform, charging/low battery, timers, progress/navigation/call notifications, alerts, multiple activities, tap/long-press/swipe, size/position/radius/glow | Permission-dependent (overlay + notification access) |
| Control Center | Flashlight, volume, media | Untested |
| Control Center | Brightness, rotation lock, DND | Permission-dependent |
| Control Center | Wi-Fi/BT/data/airplane/hotspot/NFC/location/VPN/cast/dark/night/battery saver (state + system panel) | Unsupported as toggles; opens panels |
| Control Center | Screen recording, screenshot, device controls | Unsupported |
| Control Center | Add/remove/reorder/resize tiles, pages, tile colour | Untested |
| Notifications | Grouping, sorting, expand, images, actions, inline reply, dismiss, clear, snooze, history + search, filters, mask, compact, summary, blacklist, per-profile muting | Permission-dependent |
| Lock / StandBy | StandBy clocks, calendar, photos, night mode, burn-in shift, AOD-style dim mode, depth-effect foreground, set lock wallpaper | Untested |
| Lock | Replacing the secure keyguard | Unsupported (by design) |
| Wallpaper | Gradients, animated gradient, photo, slideshow, time-based, system/live picker, blur/brightness/saturation/contrast/zoom, parallax, apply to system home/lock | Untested |
| Themes | 12 appearance modes, dark mode, accent/custom colours, export/import theme | Untested |
| Icons | Shapes (squircle, rounded, circle, square, teardrop, hexagon, system), icon packs, monochrome, size | Untested |
| Typography | Label size/visibility, fonts incl. custom font file | Untested |
| Motion | Springs, page transitions (spring, fade, slide, scale, cube, stack, depth, parallax, minimal), speed, reduce motion, haptics | Untested |
| Gestures | Swipes (region-aware), double/triple tap, two-finger swipes, pinch, dock swipe; assignable actions incl. open app and lock | Untested |
| Productivity | Notes, to-do, reminders (inexact alarms), habits + streaks, countdowns, planner, timer, stopwatch, calculator, dashboard | Untested |
| Sidebar | Edge handle, favourites, recent apps, tools | Untested |
| Profiles | 8 default profiles; pages, dock, appearance, wallpaper, DND, muted apps | Untested |
| Automation | Trigger → condition → action rule builder (time, charging, battery, Bluetooth name, manual) | **Tested** (rule evaluation) |
| Automation | Location triggers | Not implemented |
| Privacy | Biometric / device credential, launcher PIN (PBKDF2), protected folders, hidden apps, settings lock, masking, dashboards, clear data, export | Partly tested (PIN hashing) |
| Backup | Local + encrypted (AES-GCM) backups, export/import, selective restore, history, daily auto backup, factory reset | Partly tested (encryption) |
| Settings | 40 searchable categories; all values persist across restarts | Untested |
| Accessibility | Content descriptions, font scaling, high contrast, reduced transparency/motion, large targets, one-handed, left-handed, simplified, senior, colour-blind accent | Untested |
| Performance | Icon LRU cache, lazy lists, IO-thread loading, adaptive blur, profiles, low-memory cache drop, crash-loop safe mode | Untested |
| Performance | Measured frame pacing / battery numbers | Not yet measured (no device available) |
