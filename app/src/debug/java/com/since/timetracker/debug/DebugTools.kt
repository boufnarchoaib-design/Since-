package com.since.timetracker.debug

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.StrictMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.JournalNote
import com.since.timetracker.data.Moment
import com.since.timetracker.data.NotifConfig
import com.since.timetracker.data.NotifFrequency
import com.since.timetracker.notifications.ReminderReceiver
import com.since.timetracker.notifications.ReminderScheduler
import com.since.timetracker.ui.SinceButton
import com.since.timetracker.ui.SincePane
import com.since.timetracker.ui.theme.SinceTheme

/** Debug builds only. The release source set has an empty version of this file. */
object DebugTools {
    private const val SAMPLE_PREFIX = "debug-"
    private const val TEST_ALARM_ID = 99_998

    /** Logs slow disk/network work on the main thread and leaked resources to Logcat (tag StrictMode). */
    fun init() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build()
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectActivityLeaks()
                .detectLeakedClosableObjects()
                .penaltyLog()
                .build()
        )
    }

    /** Dates chosen to hit the awkward cases: today, future, month ends, leap day, long titles. */
    private fun samples(): List<Moment> {
        val today = DateMath.today().toIso()
        fun daysFromNow(days: Int) = DateMath.dateAfterDays(today, days).toIso()
        fun sample(id: String, title: String, date: String, icon: String, category: String) =
            Moment(id = SAMPLE_PREFIX + id, title = title, date = date, icon = icon, category = category)
        return listOf(
            sample("today", "Started today", today, "🌱", "Personal"),
            sample("tomorrow", "Trip to Rome", daysFromNow(1), "✈️", "Travel"),
            sample("future", "Graduation", daysFromNow(120), "🎓", "Education"),
            sample("milestone", "100 days tomorrow", daysFromNow(-99), "🏆", "Memories"),
            sample("monthend", "Month end", "2024-01-31", "🏠", "Personal").copy(
                pinned = true,
                notif = NotifConfig(frequency = NotifFrequency.MONTHLY)
            ),
            sample("leap", "Leap day", "2020-02-29", "💍", "Relationships").copy(
                pinned = true,
                description = "A sample story long enough to wrap onto a second line of the pane.",
                notif = NotifConfig(frequency = NotifFrequency.DAILY, customMilestones = listOf(777, 5000)),
                journal = listOf(JournalNote(text = "A sample journal note."))
            ),
            sample("long", "A very long title that uses all sixty characters available!!", "1985-07-04", "⭐", "Other")
        )
    }

    private fun fireTestAlarm(context: Context) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(ReminderScheduler.EXTRA_NOTIF_ID, TEST_ALARM_ID)
            .putExtra(ReminderScheduler.EXTRA_TITLE, "Debug reminder")
            .putExtra(ReminderScheduler.EXTRA_BODY, "Sent through the real alarm path")
        val pending = PendingIntent.getBroadcast(
            context,
            TEST_ALARM_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val at = System.currentTimeMillis() + 10_000L
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    @Composable
    fun Pane(
        moments: List<Moment>,
        onMomentsChange: (List<Moment>) -> Unit,
        onToast: (String) -> Unit
    ) {
        val context = LocalContext.current
        val withoutSamples = moments.filterNot { it.id.startsWith(SAMPLE_PREFIX) }
        SincePane(title = "Debug") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Only in debug builds. Logcat tags: SinceReminders, StrictMode.",
                    color = SinceTheme.colors.muted,
                    fontSize = 13.sp
                )
                SinceButton(text = "Add sample dates", compact = true, onClick = {
                    onMomentsChange(withoutSamples + samples())
                    onToast("Samples added")
                })
                SinceButton(text = "Remove sample dates", compact = true, onClick = {
                    onMomentsChange(withoutSamples)
                    onToast("Samples removed")
                })
                SinceButton(text = "Send reminder in 10 seconds", compact = true, onClick = {
                    fireTestAlarm(context)
                    onToast("Reminder due in 10 seconds")
                })
                SinceButton(text = "Run nightly refill now", compact = true, onClick = {
                    context.sendBroadcast(
                        Intent(context, ReminderReceiver::class.java)
                            .setAction(ReminderScheduler.ACTION_REFILL)
                    )
                    onToast("Refill started")
                })
                SinceButton(text = "Count scheduled reminders", compact = true, onClick = {
                    onToast("${ReminderScheduler.scheduledCount(context)} reminders scheduled")
                })
            }
        }
    }
}
