# Since – Time Tracker (Android)

A dark, minimalist time tracker for saving dates that matter, seeing live counters, next anniversaries, milestones, and scheduling local reminders.

Needs: Node 18+, Android Studio (with SDK), Java 17.

1. Arrange the web and icon files (matches the GitHub Actions workflow):
   - Move `index.html` into `www/index.html`
   - Move `icon.png` into `assets/icon.png`
2. `npm install`
3. `npx cap add android`
4. Open `android/app/src/main/AndroidManifest.xml` and paste the lines from `AndroidManifest.permissions.xml` inside `<manifest>` (above `<application>`).
5. `npm run icons` (uses `assets/icon.png`)
6. `npx cap sync android`
7. `npx cap open android`
8. In Android Studio: **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
   The file is at `android/app/build/outputs/apk/debug/app-debug.apk`. Copy it to your phone and install.

## Notes
- On first run, open any date > **Notification settings** > **Allow notifications**, and allow exact alarms when Android asks.
- Reminders are rescheduled automatically (soonest 450 alarms chronologically across all entries) every time the app opens or an entry changes.
- Optional: to customize the Android status-bar notification icon, add a monochrome drawable at `android/app/src/main/res/drawable/ic_stat_since.xml` and set `"smallIcon": "ic_stat_since"` under `plugins.LocalNotifications` in `capacitor.config.json`.
- For the Play Store, use **Build > Generate Signed Bundle (AAB)** instead.
