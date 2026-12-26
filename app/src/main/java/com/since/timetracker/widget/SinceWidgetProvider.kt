package com.since.timetracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.since.timetracker.MainActivity
import com.since.timetracker.R
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.MomentRepository

class SinceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.since.timetracker.ACTION_WIDGET_REFRESH"

        private val ROW_IDS = intArrayOf(
            R.id.widget_row_0,
            R.id.widget_row_1,
            R.id.widget_row_2,
            R.id.widget_row_3
        )
        private val ICON_IDS = intArrayOf(
            R.id.widget_icon_0,
            R.id.widget_icon_1,
            R.id.widget_icon_2,
            R.id.widget_icon_3
        )
        private val TITLE_IDS = intArrayOf(
            R.id.widget_title_0,
            R.id.widget_title_1,
            R.id.widget_title_2,
            R.id.widget_title_3
        )
        private val SUB_IDS = intArrayOf(
            R.id.widget_sub_0,
            R.id.widget_sub_1,
            R.id.widget_sub_2,
            R.id.widget_sub_3
        )
        private val DAYS_IDS = intArrayOf(
            R.id.widget_days_0,
            R.id.widget_days_1,
            R.id.widget_days_2,
            R.id.widget_days_3
        )

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, SinceWidgetProvider::class.java)
            )
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val repo = MomentRepository(context)
            val lock = repo.loadAppLock()
            val moments = repo.loadMoments()
            val hidePrivate = repo.loadPrivacy().hideInWidget
            val allPinned = moments.filter { it.pinned }
            val pinned = allPinned.filterNot { it.isPrivate && hidePrivate }.sortedByDescending { it.date }.take(4)

            val views = RemoteViews(context.packageName, R.layout.widget_since)

            // Tap widget to open Since
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            // Tap refresh icon to update elapsed values
            val refreshIntent = Intent(context, SinceWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                1,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshPending)

            // Hide private pinned titles if app lock + hide details is enabled
            if (lock.enabled && lock.hideNotifDetails) {
                views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                views.setTextViewText(R.id.widget_empty, "🔒 Locked — tap to open Since")
                for (rowId in ROW_IDS) views.setViewVisibility(rowId, View.GONE)
            } else if (pinned.isEmpty()) {
                views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                views.setTextViewText(
                    R.id.widget_empty,
                    if (allPinned.isEmpty()) "Pin a date in Since to show it here"
                    else "Your pinned dates are private"
                )
                for (rowId in ROW_IDS) views.setViewVisibility(rowId, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_empty, View.GONE)
                for (i in ROW_IDS.indices) {
                    if (i < pinned.size) {
                        val m = pinned[i]
                        val diff = DateMath.calc(m.date)
                        val daysLabel = if (diff.future) {
                            "${DateMath.formatNumber(diff.totalDays)}d left"
                        } else {
                            "${DateMath.formatNumber(diff.totalDays)}d"
                        }
                        views.setViewVisibility(ROW_IDS[i], View.VISIBLE)
                        views.setTextViewText(ICON_IDS[i], m.icon)
                        views.setTextViewText(TITLE_IDS[i], m.title)
                        views.setTextViewText(SUB_IDS[i], DateMath.compactBreakdown(diff))
                        views.setTextViewText(DAYS_IDS[i], daysLabel)
                    } else {
                        views.setViewVisibility(ROW_IDS[i], View.GONE)
                    }
                }
            }

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
