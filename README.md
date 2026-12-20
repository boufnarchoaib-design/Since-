# Since – Time Tracker (Android)

Needs: Node 18+, Android Studio (with SDK), Java 17.

1. npm install
2. npx cap add android
3. Open android/app/src/main/AndroidManifest.xml and paste the lines from AndroidManifest.permissions.xml inside <manifest>.
4. npm run icons   (uses assets/icon.png)
5. npx cap sync android
6. npx cap open android
7. In Android Studio: Build > Build Bundle(s) / APK(s) > Build APK(s).
   The file is at android/app/build/outputs/apk/debug/app-debug.apk. Copy it to your phone and install.

On first run, open any date > Notification settings > Allow notifications, and allow exact alarms when Android asks.
Reminders are rescheduled (next 30 per date) every time the app opens or an entry changes, so open the app now and then.
For the Play Store use Build > Generate Signed Bundle (AAB) instead.
