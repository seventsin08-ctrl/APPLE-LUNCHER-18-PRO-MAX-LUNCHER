# Permissions and privacy

## Current build

- **Default Home role:** Android shows its system confirmation when the user chooses **Set up**. The user can switch launchers later in Android's default-app settings.
- **Installed applications:** the manifest declares a launcher-intent package visibility query, which lets Android return launchable activities without requesting broad package access.
- **Storage, contacts, calendar, notification access, overlays, accessibility, and location:** not requested by this build.

Home and dock positions are stored in the app's private Room database. Grid and label settings use private Preferences DataStore. The launcher does not send launcher data to a network service.

## Planned integrations

Native widgets require user-approved widget binding. A notification dashboard requires Android notification-listener access. A Dynamic Island-style surface would require user-approved overlay access and must remain optional. Contacts, calendar, location, and usage-based features need their corresponding permissions and are not part of the current APK.

Hiding an app from a launcher would not prevent it from being opened from Android Settings or another launcher. This build does not claim otherwise.
