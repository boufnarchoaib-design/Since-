# Development

## Build

You need Java 17 and Android SDK 35. The easiest way is Android Studio: open the folder, let Gradle sync, then run the app.

From the command line:

```
gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. GitHub Actions runs the same steps on every push to `main` and keeps the debug APK as an artifact.

## Debug tools

Debug builds install next to the release app and keep separate data. **Settings > Debug** can add sample dates, send a test reminder, and refill or count the scheduled reminders. Logcat tags: `SinceReminders`, `StrictMode`.

## Release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run `gradlew assembleRelease`.
3. Create a GitHub release tagged `v<versionName>` and attach the APK. Installed apps find it within about a day.

The signing key is read from `AndroidKeys/since/` in your home folder, never from this repository. Without it the APK is unsigned. Every update must be signed with the same key: if it is lost, installed apps can no longer be updated.

## Google Play

Google Play does not allow apps to update themselves. Before publishing there, remove the `update` package and its permissions from the manifest.

## Icon

The launcher icon is drawn in `app/src/main/res/drawable/ic_launcher_*.xml`. The PNGs in the `mipmap` folders are for Android 7 only, and `docs/icon.png` is the same artwork.
