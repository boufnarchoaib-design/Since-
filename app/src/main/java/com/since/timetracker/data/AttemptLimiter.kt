package com.since.timetracker.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/** How long to wait after a number of wrong attempts in a row. */
object AttemptPolicy {
    private const val FREE_ATTEMPTS = 4
    private val DELAYS_SECONDS = longArrayOf(30, 60, 5 * 60, 15 * 60, 60 * 60)

    fun delayMillis(failures: Int): Long {
        if (failures <= FREE_ATTEMPTS) return 0L
        val step = (failures - FREE_ATTEMPTS - 1).coerceAtMost(DELAYS_SECONDS.lastIndex)
        return DELAYS_SECONDS[step] * 1000L
    }

    fun waitText(millis: Long): String {
        val seconds = (millis + 999) / 1000
        return if (seconds < 60) {
            DateMath.plural(seconds.toInt(), "second")
        } else {
            DateMath.plural(((seconds + 59) / 60).toInt(), "minute")
        }
    }
}

/**
 * Counts wrong attempts and enforces the waits. Kept on disk, so closing the app doesn't reset it.
 * Uses the time since the phone started, so changing the clock doesn't help either. A restart
 * begins the current wait again.
 */
class AttemptLimiter(private val context: Context, private val name: String) {
    private val prefs = context.getSharedPreferences("since_attempts", Context.MODE_PRIVATE)

    @Synchronized
    fun waitMillis(): Long {
        val delay = AttemptPolicy.delayMillis(prefs.getInt("$name.failures", 0))
        if (delay == 0L) return 0L
        val now = SystemClock.elapsedRealtime()
        if (prefs.getInt("$name.boot", -1) != bootCount()) {
            prefs.edit().putLong("$name.at", now).putInt("$name.boot", bootCount()).apply()
            return delay
        }
        return (prefs.getLong("$name.at", now) + delay - now).coerceIn(0L, delay)
    }

    /**
     * Call before checking an attempt and [clear] after a correct one. Writing it first means that
     * killing the app during the check still counts as a failure.
     */
    @Synchronized
    fun register() {
        prefs.edit()
            .putInt("$name.failures", prefs.getInt("$name.failures", 0) + 1)
            .putLong("$name.at", SystemClock.elapsedRealtime())
            .putInt("$name.boot", bootCount())
            .commit()
    }

    @Synchronized
    fun clear() {
        prefs.edit().remove("$name.failures").remove("$name.at").remove("$name.boot").commit()
    }

    private fun bootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
}
