# Known limitations

These are Android platform limits, not missing work:

- **Wi-Fi, Bluetooth, mobile data, airplane, hotspot, NFC, location, dark mode toggles**: third-party
  apps cannot switch these on Android 10+. The tiles show the real state where readable and open the
  Android panel/settings. Flashlight, volume, media, and (with permission) brightness, rotation lock
  and Do Not Disturb are controlled directly.
- **Screen recording and screenshot tiles** are not included: there is no public API to trigger
  them without an accessibility service or a MediaProjection recorder of our own.
- **Recents** belong to Android and are not replaced. System edge gestures always win.
- **Lock screen**: the real keyguard is never replaced. The "lock-screen companion" (StandBy) can be
  shown above it while you open it; lock wallpaper can be set through the system API.
- **Hidden apps** are hidden in this launcher only; they remain in Android Settings and other launchers.
- **Android widgets cannot be backed up/restored** (widget ids are host-specific); launcher widgets are.
- **Automation** runs while the launcher process is alive (on open and every minute while visible);
  it does not wake the device in the background. Location triggers are not implemented.
- **Fitness data, smart-home/device controls, depth effect via segmentation, video wallpapers drawn by
  the launcher** are not implemented. Video/live wallpapers are available through the system picker.
- **Nested folders** are intentionally not supported.
- **Phone landscape** shows the portrait layout remapped and cannot be edited there.
- **Weather** needs network and is off by default.
- **Device testing**: this build compiles and its core logic is unit-tested, but it has not yet been
  run on a physical device or emulator in this environment (no emulator available). Expect UI bugs.
