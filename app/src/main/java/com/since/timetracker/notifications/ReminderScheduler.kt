package com.since.timetracker.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.Moment
import com.since.timetracker.data.NotifFrequency
import com.since.timetracker.data.Ymd
import java.util.Calendar

data class ScheduledOccurrence(
    val atMillis: Long,
    val daysSince: Int,
    val moment: Moment
)

object ReminderScheduler {
    const val CHANNEL_ID = "since_reminders"
    const val EXTRA_NOTIF_ID = "notif_id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"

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
                    "Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Scheduled reminders for saved dates"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    @Synchronized
    fun rescheduleAll(context: Context, moments: List<Moment>) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = context.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE)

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

        // Gather candidates across all enabled entries and pick the soonest 450 chronologically
        val nowMillis = System.currentTimeMillis()
        val candidates = mutableListOf<ScheduledOccurrence>()
        for (moment in moments) {
            if (moment.notif.frequency == NotifFrequency.OFF) continue
            candidates.addAll(computeOccurrences(moment, nowMillis, MAX_PER_ENTRY))
        }
        candidates.sortBy { it.atMillis }
        val toSchedule = candidates.take(MAX_ALARMS)

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        var scheduled = 0
        toSchedule.forEachIndexed { index, occ ->
            val requestCode = index + 1
            val dayLabel = if (occ.daysSince == 1) "day" else "days"
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(EXTRA_NOTIF_ID, requestCode)
                putExtra(EXTRA_TITLE, "${occ.moment.icon} ${occ.moment.title}")
                putExtra(
                    EXTRA_BODY,
                    "It\u2019s been ${DateMath.formatNumber(occ.daysSince)} $dayLabel since ${occ.moment.title}!"
                )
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
    }

    private fun computeOccurrences(
        moment: Moment,
        nowMillis: Long,
        maxCount: Int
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
                out.add(ScheduledOccurrence(atMillis, days, moment))
            }
        }
        return out
    }
}
