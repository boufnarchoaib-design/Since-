package com.since.timetracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.since.timetracker.data.MomentRepository
import com.since.timetracker.lockscreen.LockScreenUpdater
import com.since.timetracker.update.AppUpdater
import com.since.timetracker.widget.SinceWidgetProvider

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action in RESCHEDULE_ACTIONS) {
            val appCtx = context.applicationContext
            val repo = MomentRepository(appCtx)
            ReminderScheduler.rescheduleAll(appCtx, repo.loadMoments())
            SinceWidgetProvider.updateAll(appCtx)
            LockScreenUpdater.refresh(appCtx)
            if (action == Intent.ACTION_MY_PACKAGE_REPLACED) AppUpdater.onAppReplaced(appCtx)
        }
    }

    private companion object {
        val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        )
    }
}
