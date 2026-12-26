# Since – Time Tracker (Android, Kotlin + Jetpack Compose)

A native Android time tracker built with **Kotlin** and **Jetpack Compose** (Material 3). Save dates that matter, see live counters, next anniversaries, milestones, and schedule local reminders—with no web wrapper or external runtime dependencies.

## Features
- Dark / Light / Auto themes with Since's minimalist design and serif display headers
- Live counter (`HH:MM:SS · DAYS SINCE / UNTIL`) with DST-safe local clock and future-date countdown support
- Years / Months / Weeks / Days breakdown, leap-year-aware next anniversary, and upcoming milestones (100, 365, 500, 1,000+ days)
- Search, category filter chips, pin-to-top, and sorting (Newest, Oldest, Recently added, Next anniversary, Title A–Z)
- Native Android DatePicker & TimePicker dialogs
- Local reminders via `AlarmManager` (daily, weekly, monthly, custom every N days), chronologically prioritizing the soonest 450 alarms across all entries, plus automatic rescheduling after device reboot
- Native Share sheet (`Intent.ACTION_SEND`)
- Backup & restore compatible with the original JSON format (copy/paste text or save/import `.json` files via Android Storage Access Framework)
- Hardware Back button navigation handled cleanly via Jetpack Compose `BackHandler`

- App lock with PIN or biometrics; a forgotten PIN can be reset with the phone's own screen lock
- Updates itself from this repository's GitHub releases (see below)

## Install and update
Download the APK from the [latest release](https://github.com/boufnarchoaib-design/Since-/releases/latest).

From version 1.2.0 the app checks for a new release once a day. Android asks for permission the first time; after that, Android 12 and newer can install updates in the background, and older versions show a notification to tap. Turn this off in **Settings > Updates**.

Versions before 1.2.0 can't update themselves and were signed with a different key. Export a backup with **Download .json**, uninstall the old app, install the new one, then import the backup.

## Release a new version
1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run `gradlew assembleRelease`. The signing key is read from `AndroidKeys/since/` in your home folder, never from this repository. Without it the APK is unsigned.
3. Create a GitHub release tagged `v<versionName>` and attach the APK.

Every update must be signed with the same key. If the key is lost, installed apps can no longer be updated.

## Debug mode
Debug builds install next to the release app with separate data. **Settings > Debug** can add sample dates, send a test reminder and refill or count the scheduled reminders. Logcat tags: `SinceReminders`, `StrictMode`.

## Build
### Option 1: GitHub Actions (no local setup needed)
Push this repository to GitHub. `.github/workflows/android-apk.yml` builds the debug APK using Gradle 8.9 and Java 17 and uploads it as the `Since-debug-apk` artifact.

### Option 2: Android Studio
Requirements: Android Studio (with Android SDK 35), Java 17.
1. Open this folder in Android Studio.
2. Let Gradle sync.
3. Run **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
   The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
4. For the Play Store, use **Build > Generate Signed Bundle (AAB)**. First remove the `update` package and its permissions: Google Play does not allow apps to update themselves.

## Notes
- On first run, open any date > **Notification settings** > **Allow notifications**, and allow exact alarms when Android asks (falls back to inexact alarms gracefully if denied).
- Existing backup JSON exports from the previous HTML/Capacitor version of Since import directly into this Kotlin app.
