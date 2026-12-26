# Keep receivers and app entry points intact if minification is enabled later.
-keep class com.since.timetracker.notifications.ReminderReceiver { *; }
-keep class com.since.timetracker.notifications.BootReceiver { *; }
-keep class com.since.timetracker.widget.SinceWidgetProvider { *; }
