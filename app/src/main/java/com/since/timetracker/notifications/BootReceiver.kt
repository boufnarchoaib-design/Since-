package com.since.timetracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.since.timetracker.data.MomentRepository
import com.since.timetracker.widget.SinceWidgetProvider

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val appCtx = context.applicationContext
            val repo = MomentRepository(appCtx)
            ReminderScheduler.rescheduleAll(appCtx, repo.loadMoments())
            SinceWidgetProvider.updateAll(appCtx)
        }
    }
}
