package com.since.timetracker.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Daily background check: installs silently where Android allows it, otherwise notifies. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        if (!AppUpdater.supported || !AppUpdater.isEnabled(context)) return@withContext Result.success()
        try {
            val release = AppUpdater.findUpdate(context) ?: return@withContext Result.success()
            // Installing closes the app, so never do it while the user is looking at it
            if (AppUpdater.canInstallSilently(context) && !AppUpdater.isAppVisible()) {
                AppUpdater.install(context, AppUpdater.download(context, release))
            } else {
                AppUpdater.notifyAvailable(context, release.version)
            }
            Result.success()
        } catch (e: IOException) {
            Log.w("SinceUpdate", "Update check failed", e)
            if (runAttemptCount < 3) Result.retry() else Result.success()
        }
    }
}

/** Receives the outcome of an install started by [AppUpdater.install]. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm != null && AppUpdater.isAppVisible()) {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else {
                    AppUpdater.knownUpdate(context)?.let { AppUpdater.notifyAvailable(context, it) }
                }
            }
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w("SinceUpdate", "Install failed: $status $message")
                AppUpdater.knownUpdate(context)?.let { AppUpdater.notifyAvailable(context, it) }
            }
        }
    }
}
