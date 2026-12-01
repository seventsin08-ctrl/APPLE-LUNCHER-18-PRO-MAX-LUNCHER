# Feature implementation checklist

The supplied brief describes a multi-phase product. Status is kept explicit so unfinished work is not represented as functional.

## Phase 1 — Core Launcher

- [x] Native Kotlin/Compose project and HOME intent registration
- [x] Installed application discovery and direct launching
- [x] Pageable home grid with adaptive 4–6 columns
- [x] Long-press drag to reorder home items
- [x] Four-slot dock with edit-mode assignment
- [x] Room/DataStore persistence wiring (build-verified; runtime persistence not yet exercised)
- [ ] Automated install/upgrade, package add/remove, device restart, and real-device interaction tests

## Phase 2 — Organization

- [ ] Folders, app categories, context menus, multi-selection, and page manager
- [x] Searchable application drawer (basic)

## Phase 3 — Visual Engine

- [x] Initial dark glass design direction and adaptive layout
- [ ] Wallpaper-aware palettes, icon customization, motion preferences, broader theme set

## Later phases

- [ ] Native AppWidgetHost and widget editing
- [ ] Permission-gated notification and overlay features
- [ ] Control Center shortcuts using documented Android APIs
- [ ] Profiles, automation, accessibility refinements, and backup/restore
- [ ] Device matrix and performance profiling

**Android constraints:** Security-sensitive keyguard replacement, silent uninstall, privileged settings toggles, and fake Recents are unsupported by public APIs. System settings panels and explicit user-approved roles/permissions are used where appropriate.
