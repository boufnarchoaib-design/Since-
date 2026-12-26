package com.since.timetracker.lockscreen

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.since.timetracker.MainActivity
import com.since.timetracker.R
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.LockRow
import com.since.timetracker.data.MomentRepository
import com.since.timetracker.widget.SinceWidgetProvider

/** Lock screen widget. It can also be placed on the home screen. */
class LockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        LockScreenUpdater.refresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LockScreenUpdater.ACTION_NEW_DAY) {
            LockScreenUpdater.refresh(context)
            SinceWidgetProvider.updateAll(context)
        }
    }
}

/** Keeps the lock screen widget and the ongoing lock screen notifications up to date. */
object LockScreenUpdater {
    const val MAX_DATES = 3
    const val ACTION_NEW_DAY = "com.since.timetracker.ACTION_LOCK_SCREEN_NEW_DAY"

    private const val CHANNEL_ID = "since_lock_screen"
    private const val FIRST_NOTIFICATION_ID = 99_900

    /**
     * Android has no way to ask whether the lock screen takes widgets, so this is a best guess:
     * tablets got them in Android 15, and phones can have them from Android 16.
     */
    fun widgetsLikelySupported(context: Context): Boolean {
        val tablet = context.resources.configuration.smallestScreenWidthDp >= 600
        return Build.VERSION.SDK_INT >= 36 || (Build.VERSION.SDK_INT == 35 && tablet)
    }

    fun refresh(context: Context) {
        val repo = MomentRepository(context)
        val lock = repo.loadAppLock()
        val hideDetails = lock.enabled && lock.hideNotifDetails
        val display = repo.loadDisplay()
        val hidePrivate = repo.loadPrivacy().hideOnLockScreen
        val chosen = repo.loadMoments()
            .filter { it.lockScreen && !(it.isPrivate && hidePrivate) }
            .take(MAX_DATES)
            .map { display.lockRow(it, hideDetails) }
        val notified = if (repo.loadLockNotification()) chosen else emptyList()

        val manager = AppWidgetManager.getInstance(context)
        val widgetIds = manager.getAppWidgetIds(ComponentName(context, LockWidgetProvider::class.java))
        if (widgetIds.isNotEmpty()) {
            manager.updateAppWidget(widgetIds, widgetViews(context, chosen))
        }
        updateNotifications(context, notified)
        scheduleNewDay(context, needed = notified.isNotEmpty() || (widgetIds.isNotEmpty() && chosen.isNotEmpty()))
    }

    private fun widgetViews(context: Context, chosen: List<LockRow>): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_lock)
        views.setOnClickPendingIntent(R.id.lock_root, openApp(context))
        views.setViewVisibility(R.id.lock_empty, if (chosen.isEmpty()) View.VISIBLE else View.GONE)
        views.removeAllViews(R.id.lock_rows)
        for (content in chosen) {
            views.addView(R.id.lock_rows, rowViews(context, R.layout.widget_lock_row, content))
        }
        return views
    }

    /** The clock ticks by itself, so a row only has to be rebuilt when the day changes. */
    private fun rowViews(context: Context, layout: Int, content: LockRow): RemoteViews {
        val row = RemoteViews(context.packageName, layout)
        setTextOrHide(row, R.id.lock_title, content.title)
        setTextOrHide(row, R.id.lock_date, content.date)
        setTextOrHide(row, R.id.lock_days, content.count)
        setTextOrHide(row, R.id.lock_label, content.label)
        val clock = content.clock
        row.setViewVisibility(R.id.lock_clock, if (clock == null) View.GONE else View.VISIBLE)
        if (clock != null) {
            val now = SystemClock.elapsedRealtime()
            row.setChronometerCountDown(R.id.lock_clock, clock.future)
            row.setChronometer(
                R.id.lock_clock,
                if (clock.future) now + clock.clockMillis else now - clock.clockMillis,
                null,
                true
            )
        }
        return row
    }

    private fun setTextOrHide(row: RemoteViews, id: Int, text: String) {
        row.setTextViewText(id, text)
        row.setViewVisibility(id, if (text.isEmpty()) View.GONE else View.VISIBLE)
    }

    private fun updateNotifications(context: Context, rows: List<LockRow>) {
        val manager = NotificationManagerCompat.from(context)
        for (slot in rows.size until MAX_DATES) manager.cancel(FIRST_NOTIFICATION_ID + slot)
        if (rows.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        ensureChannel(context)
        rows.forEachIndexed { slot, content ->
            val row = rowViews(context, R.layout.notification_lock_row, content)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_since)
                .setColor(Color.parseColor("#B9A7FF"))
                .setContentTitle(content.title)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(row)
                .setContentIntent(openApp(context))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setSortKey(slot.toString())
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
            manager.notify(FIRST_NOTIFICATION_ID + slot, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        // Many phones keep low-importance notifications off the lock screen, so this uses the
        // default importance and removes the sound instead
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Lock screen counters",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Silent, ongoing counters for the dates you chose"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun scheduleNewDay(context: Context, needed: Boolean) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, LockWidgetProvider::class.java).setAction(ACTION_NEW_DAY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!needed) {
            alarms.cancel(pending)
            return
        }
        val at = DateMath.nextMidnight()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        if (canExact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }
}
