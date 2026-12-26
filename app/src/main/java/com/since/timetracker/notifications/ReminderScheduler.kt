package com.since.timetracker.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.since.timetracker.BuildConfig
import com.since.timetracker.MainActivity
import com.since.timetracker.R
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.DisplayConfig
import com.since.timetracker.data.Moment
import com.since.timetracker.data.MomentRepository
import com.since.timetracker.data.NotifFrequency
import com.since.timetracker.data.Ymd
import java.util.Calendar
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

data class ScheduledOccurrence(
    val atMillis: Long,
    val title: String,
    val body: String,
    val channelId: String = ReminderScheduler.CHANNEL_ID
)

object ReminderScheduler {
    const val CHANNEL_ID = "since_reminders"
    const val COUNTDOWN_CHANNEL_ID = "since_countdowns"
    const val EXTRA_CHANNEL = "channel"
    const val EXTRA_NOTIF_ID = "notif_id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"
    const val ACTION_REFILL = "com.since.timetracker.ACTION_REFILL_REMINDERS"

    private const val PREFS_ALARMS = "since_alarm_ids"
    private const val KEY_COUNT = "count"
    private const val MAX_ALARMS = 450
    private const val MAX_PER_ENTRY = 30
    private const val MAX_LOOKAHEAD_DAYS = 800

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Reminders & Milestones",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Scheduled reminders and milestone alerts for saved dates"
                }
                manager.createNotificationChannel(channel)
            }
            manager.createNotificationChannel(
                NotificationChannel(
                    COUNTDOWN_CHANNEL_ID,
                    "Countdown finished",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts you the moment a countdown reaches zero"
                }
            )
        }
    }

    /**
     * Immediately sends a test notification so the user can preview how alerts look on their phone.
     */
    fun sendTestNotification(
        context: Context,
        title: String,
        body: String,
        hideDetails: Boolean
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        ensureChannel(context)
        val displayTitle = if (hideDetails) "Since" else title
        val displayBody = if (hideDetails) "You have a reminder" else body

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_since)
            .setColor(Color.parseColor("#B9A7FF"))
            .setContentTitle(displayTitle)
            .setContentText(displayBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .setVisibility(
                if (hideDetails) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .build()

        NotificationManagerCompat.from(context).notify(99_999, notification)
        return true
    }

    fun scheduledCount(context: Context): Int =
        context.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE).getInt(KEY_COUNT, 0)

    private val executor = Executors.newSingleThreadExecutor()
    private val latestRequest = AtomicInteger()

    /** Reschedules off the main thread. If several requests queue up, only the newest runs. */
    fun rescheduleAsync(context: Context, moments: List<Moment>) {
        val appContext = context.applicationContext
        val request = latestRequest.incrementAndGet()
        executor.execute {
            if (request == latestRequest.get()) rescheduleAll(appContext, moments)
        }
    }

    @Synchronized
    fun rescheduleAll(context: Context, moments: List<Moment>) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = context.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE)
        val hidePrivate = MomentRepository(context).loadPrivacy().hideInNotifications
        val display = MomentRepository(context).loadDisplay()
        val hideAll = try {
            val lock = MomentRepository(context).loadAppLock()
            lock.enabled && lock.hideNotifDetails
        } catch (_: Exception) {
            false
        }

        // Cancel previously scheduled alarms
        val previousCount = prefs.getInt(KEY_COUNT, 0)
        for (id in 1..previousCount) {
            val cancelIntent = Intent(context, ReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                id,
                cancelIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }

        val nowMillis = System.currentTimeMillis()
        val candidates = mutableListOf<ScheduledOccurrence>()

        for (moment in moments) {
            val hideDetails = hideAll || (moment.isPrivate && hidePrivate)
            // 1. Recurring reminders
            if (moment.notif.frequency != NotifFrequency.OFF) {
                candidates.addAll(
                    computeRecurringOccurrences(moment, nowMillis, MAX_PER_ENTRY, hideDetails, display)
                )
            }
            // 2. Milestone alerts (100, 500, 1,000 + custom milestones)
            if (moment.notif.milestoneAlerts) {
                candidates.addAll(
                    computeMilestoneOccurrences(moment, nowMillis, hideDetails, display)
                )
            }
            // 3. Countdown reaching zero
            val zeroAt = DateMath.startOfDay(DateMath.parse(moment.date))
            if (moment.notif.countdownAlert && zeroAt > nowMillis) {
                val text = display.alertText(
                    moment,
                    message = "Countdown finished. The day is here!",
                    generic = "A countdown reached zero",
                    celebrate = true
                )
                candidates.add(
                    ScheduledOccurrence(
                        zeroAt,
                        if (hideDetails) "Since" else text.title,
                        if (hideDetails) "A countdown reached zero" else text.body,
                        COUNTDOWN_CHANNEL_ID
                    )
                )
            }
        }

        candidates.sortBy { it.atMillis }
        val toSchedule = candidates.take(MAX_ALARMS)

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        var scheduled = 0
        toSchedule.forEachIndexed { index, occ ->
            val requestCode = index + 1
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(EXTRA_NOTIF_ID, requestCode)
                putExtra(EXTRA_TITLE, occ.title)
                putExtra(EXTRA_BODY, occ.body)
                putExtra(EXTRA_CHANNEL, occ.channelId)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        occ.atMillis,
                        pi
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        occ.atMillis,
                        pi
                    )
                }
                scheduled++
            } catch (_: SecurityException) {
                try {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        occ.atMillis,
                        pi
                    )
                    scheduled++
                } catch (_: Exception) {
                    // Ignore if system refuses alarm
                }
            }
        }

        prefs.edit().putInt(KEY_COUNT, scheduled).apply()
        if (BuildConfig.DEBUG) {
            Log.d("SinceReminders", "Scheduled $scheduled of ${candidates.size}, exact=$canExact")
        }

        val needsRefill = candidates.size > MAX_ALARMS ||
            moments.any { it.notif.frequency != NotifFrequency.OFF }
        scheduleRefill(context, alarmManager, needsRefill)
    }

    /**
     * Only a limited number of upcoming reminders are queued at once, so top the queue up every
     * night. Without this, reminders stop once the queue runs out if the app isn't opened.
     * Runs at 03:30, when it is unlikely to collide with a reminder that is about to fire.
     */
    private fun scheduleRefill(context: Context, alarmManager: AlarmManager, needed: Boolean) {
        val pi = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_REFILL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!needed) {
            alarmManager.cancel(pi)
            return
        }
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 3)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pi)
    }

    private fun computeRecurringOccurrences(
        moment: Moment,
        nowMillis: Long,
        maxCount: Int,
        hideDetails: Boolean,
        display: DisplayConfig
    ): List<ScheduledOccurrence> {
        val out = mutableListOf<ScheduledOccurrence>()
        val (hour, minute) = DateMath.parseTime(moment.notif.time)
        val origin = DateMath.parse(moment.date)
        val originUtc = DateMath.utcMillis(origin)
        val originWeekday = DateMath.dayOfWeek(origin)

        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        for (i in 0 until MAX_LOOKAHEAD_DAYS) {
            if (out.size >= maxCount) break
            val check = cal.clone() as Calendar
            check.add(Calendar.DAY_OF_YEAR, i)
            val atMillis = check.timeInMillis
            if (atMillis <= nowMillis) continue

            val ymd = Ymd(
                check.get(Calendar.YEAR),
                check.get(Calendar.MONTH) + 1,
                check.get(Calendar.DAY_OF_MONTH)
            )
            val days = ((DateMath.utcMillis(ymd) - originUtc) / 86_400_000.0).toInt()
            if (days <= 0) continue

            val matches = when (moment.notif.frequency) {
                NotifFrequency.DAILY -> true
                NotifFrequency.WEEKLY -> check.get(Calendar.DAY_OF_WEEK) == originWeekday
                NotifFrequency.MONTHLY -> ymd.d == minOf(origin.d, DateMath.daysInMonth(ymd.y, ymd.m))
                NotifFrequency.CUSTOM -> days % moment.notif.everyDays == 0
                NotifFrequency.OFF -> false
            }

            if (matches) {
                val generic = "You have a reminder"
                val text = display.alertText(
                    moment,
                    message = moment.notif.resolvedMessage(display.subject(moment), days),
                    generic = generic
                )
                val title = if (hideDetails) "Since" else text.title
                val body = if (hideDetails) generic else text.body
                out.add(ScheduledOccurrence(atMillis, title, body))
            }
        }
        return out
    }

    private fun computeMilestoneOccurrences(
        moment: Moment,
        nowMillis: Long,
        hideDetails: Boolean,
        display: DisplayConfig
    ): List<ScheduledOccurrence> {
        val out = mutableListOf<ScheduledOccurrence>()
        val (hour, minute) = DateMath.parseTime(moment.notif.time)
        val targets = moment.notif.allMilestoneTargets()

        for (days in targets) {
            val targetDate = DateMath.dateAfterDays(moment.date, days)
            val cal = Calendar.getInstance()
            cal.set(targetDate.y, targetDate.m - 1, targetDate.d, hour, minute, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val atMillis = cal.timeInMillis
            if (atMillis <= nowMillis) continue

            val formattedDays = DateMath.formatNumber(days)
            val generic = "You reached a milestone!"
            val text = display.alertText(
                moment,
                message = "Milestone reached: $formattedDays days since ${display.subject(moment)}!",
                generic = generic,
                celebrate = true
            )
            val title = if (hideDetails) "Since" else text.title
            val body = if (hideDetails) generic else text.body
            out.add(ScheduledOccurrence(atMillis, title, body))
        }
        return out
    }
}
