package com.since.timetracker.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.since.timetracker.MainActivity
import com.since.timetracker.R
import com.since.timetracker.data.MomentRepository

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ReminderScheduler.ACTION_REFILL) {
            val appCtx = context.applicationContext
            ReminderScheduler.rescheduleAll(appCtx, MomentRepository(appCtx).loadMoments())
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ReminderScheduler.ensureChannel(context)

        val hideDetails = try {
            val lock = MomentRepository(context).loadAppLock()
            lock.enabled && lock.hideNotifDetails
        } catch (_: Exception) {
            false
        }

        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIF_ID, 1)
        val rawTitle = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "Since"
        val rawBody = intent.getStringExtra(ReminderScheduler.EXTRA_BODY) ?: return

        val channelId = intent.getStringExtra(ReminderScheduler.EXTRA_CHANNEL) ?: ReminderScheduler.CHANNEL_ID
        val isCountdown = channelId == ReminderScheduler.COUNTDOWN_CHANNEL_ID

        val title = if (hideDetails) "Since" else rawTitle
        val body = when {
            !hideDetails -> rawBody
            isCountdown -> "A countdown reached zero"
            else -> "You have a reminder"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setPriority(
                if (isCountdown) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .setDefaults(if (isCountdown) NotificationCompat.DEFAULT_ALL else 0)
            .setSmallIcon(R.drawable.ic_stat_since)
            .setColor(Color.parseColor("#B9A7FF"))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .setVisibility(
                if (hideDetails) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }
}
