# Permissions

Nothing is sent off the device except the optional weather request (off by default).

| Permission | Type | Used for | Without it |
|---|---|---|---|
| QUERY_ALL_PACKAGES | install-time | Listing apps (required for any launcher) | — |
| Default Home app role | user choice | Launcher shortcuts in long-press menus (`LauncherApps.getShortcuts`) | Menus show actions only |
| REQUEST_DELETE_PACKAGES | install-time | "Uninstall" opens Android's own confirmation | — |
| SET_WALLPAPER(_HINTS) | install-time | Apply launcher wallpaper to system home/lock screen | — |
| VIBRATE, USE_BIOMETRIC | install-time | Haptics, biometric prompt | — |
| Notification access | special, user-enabled | Badges, Notification Center, media controls, Dynamic Island | Those features show a prompt |
| SYSTEM_ALERT_WINDOW | special | Dynamic Island overlay | Island stays off |
| FOREGROUND_SERVICE(_SPECIAL_USE) | install-time | Keeps the island overlay alive while enabled | — |
| WRITE_SETTINGS | special | Brightness slider and rotation lock in Control Center | Tiles open Android settings |
| ACCESS_NOTIFICATION_POLICY | special | Do Not Disturb tile, Focus profiles | Tile opens settings |
| PACKAGE_USAGE_STATS | special | Screen Time widget, usage sorting | Launcher's own counters |
| READ_CONTACTS / READ_CALENDAR | runtime | Spotlight results, Contacts/Calendar widgets | Hidden / prompt |
| READ_MEDIA_IMAGES (≤32: READ_EXTERNAL_STORAGE) | runtime | Spotlight file results | Hidden |
| ACCESS_COARSE_LOCATION, INTERNET | runtime / install | Optional weather (open-meteo.com) | Weather off |
| POST_NOTIFICATIONS | runtime | Reminders, island service notice | Silent |
| BLUETOOTH_CONNECT | runtime | Reading Bluetooth on/off state | Shows off |
| Device admin (force-lock only) | user-enabled | Optional "lock screen" gesture/tile | Gesture opens the enable screen |
| RECEIVE_BOOT_COMPLETED | install-time | Restart the island after reboot if enabled | — |

Never used: root, accessibility services, any privileged/system permission.
