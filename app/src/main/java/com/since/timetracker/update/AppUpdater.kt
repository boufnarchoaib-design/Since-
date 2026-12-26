package com.since.timetracker.update

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.since.timetracker.BuildConfig
import com.since.timetracker.MainActivity
import com.since.timetracker.R
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class AppRelease(val version: String, val apkUrl: String, val size: Long)

/**
 * Updates the app from its GitHub releases. Android only accepts an update signed with the same
 * key as the installed app, so a tampered download is refused by the system.
 *
 * Google Play does not allow apps to update themselves. Remove this package before publishing there.
 */
object AppUpdater {
    const val EXTRA_START_UPDATE = "start_update"

    private const val LATEST_URL =
        "https://api.github.com/repos/boufnarchoaib-design/Since-/releases/latest"
    private const val CHANNEL_ID = "since_updates"
    private const val NOTIFICATION_ID = 99_997
    private const val INSTALL_REQUEST = 99_996
    private const val WORK_NAME = "update-check"
    private const val PREFS = "since_updates"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_AVAILABLE = "available"
    private const val KEY_NOTIFIED = "notified"

    /** The debug app has a different package name, so a release can't update it. */
    val supported: Boolean get() = !BuildConfig.DEBUG

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        schedule(context)
    }

    /** Checks once a day when online, even if the app isn't opened. */
    fun schedule(context: Context) {
        if (!supported) return
        val workManager = WorkManager.getInstance(context)
        if (!isEnabled(context)) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Newer version found by an earlier check, or null. */
    fun knownUpdate(context: Context): String? =
        prefs(context).getString(KEY_AVAILABLE, null)
            ?.takeIf { supported && Versions.isNewer(it, BuildConfig.VERSION_NAME) }

    /** Returns the newest release if it is newer than this app. Call off the main thread. */
    @Throws(IOException::class)
    fun findUpdate(context: Context): AppRelease? {
        val connection = open(LATEST_URL)
        val body = try {
            when (val code = connection.responseCode) {
                200 -> connection.inputStream.bufferedReader().use { it.readText() }
                404 -> return null
                else -> throw IOException("Update check failed: HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
        val release = parseRelease(body) ?: return null
        if (!Versions.isNewer(release.version, BuildConfig.VERSION_NAME)) return null
        prefs(context).edit().putString(KEY_AVAILABLE, release.version).apply()
        return release
    }

    private fun parseRelease(body: String): AppRelease? = try {
        val root = JSONObject(body)
        val assets = root.getJSONArray("assets")
        (0 until assets.length()).map(assets::getJSONObject)
            .firstOrNull { it.getString("name").endsWith(".apk") }
            ?.let {
                AppRelease(
                    version = root.getString("tag_name").removePrefix("v"),
                    apkUrl = it.getString("browser_download_url"),
                    size = it.getLong("size")
                )
            }
            ?.takeIf { it.apkUrl.startsWith("https://") }
    } catch (e: org.json.JSONException) {
        throw IOException("Unreadable release information", e)
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "Since-Android")
        }

    private fun updateDir(context: Context) = File(context.cacheDir, "updates")

    @Throws(IOException::class)
    fun download(context: Context, release: AppRelease): File {
        val dir = updateDir(context).apply { mkdirs() }
        val target = File(dir, "update-${release.version.filter { it.isLetterOrDigit() || it == '.' }}.apk")
        if (target.length() == release.size) return target
        dir.listFiles()?.forEach { it.delete() }
        val partial = File(dir, "download.part")
        val connection = open(release.apkUrl)
        try {
            if (connection.responseCode != 200) throw IOException("Download failed: HTTP ${connection.responseCode}")
            connection.inputStream.use { input -> partial.outputStream().use { input.copyTo(it) } }
        } finally {
            connection.disconnect()
        }
        if (partial.length() != release.size || !partial.renameTo(target)) {
            partial.delete()
            throw IOException("Download was incomplete")
        }
        return target
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Android 12+ lets an app update itself without a prompt once installs are allowed. */
    fun canInstallSilently(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && canInstall(context)

    @Throws(IOException::class)
    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("since.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                // The system adds the result to this intent, so it has to be mutable
                val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val result = PendingIntent.getBroadcast(
                    context,
                    INSTALL_REQUEST,
                    Intent(context, UpdateInstallReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or mutable
                )
                session.commit(result.intentSender)
            }
        } catch (e: Exception) {
            installer.abandonSession(sessionId)
            throw IOException("Could not start the install", e)
        }
    }

    fun isAppVisible(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }

    /** Shown once per version, so a skipped update doesn't nag every day. */
    fun notifyAvailable(context: Context, version: String) {
        if (prefs(context).getString(KEY_NOTIFIED, null) == version) return
        val shown = notify(context, "Update available", "Since $version is ready. Tap to install.", startUpdate = true)
        if (shown) prefs(context).edit().putString(KEY_NOTIFIED, version).apply()
    }

    fun onAppReplaced(context: Context) {
        if (!supported) return
        updateDir(context).deleteRecursively()
        schedule(context)
        if (prefs(context).getString(KEY_AVAILABLE, null) == BuildConfig.VERSION_NAME) {
            prefs(context).edit().remove(KEY_AVAILABLE).apply()
            notify(context, "Since was updated", "You now have version ${BuildConfig.VERSION_NAME}.", startUpdate = false)
        }
    }

    private fun notify(context: Context, title: String, text: String, startUpdate: Boolean): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_START_UPDATE, startUpdate)
        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_since)
            .setColor(Color.parseColor("#B9A7FF"))
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return true
    }
}
