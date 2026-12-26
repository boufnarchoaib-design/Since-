package com.since.timetracker.data

import java.text.DateFormat
import java.text.NumberFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

data class Ymd(val y: Int, val m: Int, val d: Int) {
    fun toIso(): String = "%04d-%02d-%02d".format(Locale.US, y, m, d)
}

data class DateDiff(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Int,
    val signedDays: Int,
    val weeks: Int,
    val future: Boolean
)

/**
 * Whole days plus the running clock within the current day: time used since midnight for past
 * dates, time left until midnight for future ones. A future date is reached when both hit zero.
 */
data class TimeParts(val days: Int, val clockMillis: Long, val future: Boolean)

data class AnniversaryInfo(
    val date: Ymd,
    val daysLeft: Int,
    val age: Int,
    val future: Boolean
)

data class MilestoneInfo(
    val days: Int,
    val date: Ymd,
    val daysLeft: Int,
    val isCustom: Boolean = false
)

object DateMath {
    private val MILESTONES = listOf(
        100, 200, 365, 500, 730, 1000, 1500, 2000, 2500, 3000, 4000, 5000, 7500, 10000
    )
    private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    private const val DAY_MS = 86_400_000.0

    fun parse(iso: String): Ymd {
        val parts = iso.split("-")
        return Ymd(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = GregorianCalendar(year, month - 1, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun validDate(iso: String?): Boolean {
        if (iso == null || !DATE_REGEX.matches(iso)) return false
        return try {
            val a = parse(iso)
            a.m in 1..12 && a.d in 1..daysInMonth(a.y, a.m)
        } catch (_: Exception) {
            false
        }
    }

    fun validTime(time: String?): Boolean = time != null && TIME_REGEX.matches(time)

    fun parseTime(time: String): Pair<Int, Int> {
        val safe = if (validTime(time)) time else "08:00"
        val parts = safe.split(":")
        return parts[0].toInt() to parts[1].toInt()
    }

    fun utcMillis(ymd: Ymd): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(ymd.y, ymd.m - 1, ymd.d, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun today(): Ymd {
        val cal = Calendar.getInstance()
        return Ymd(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun dayOfWeek(ymd: Ymd): Int {
        val cal = Calendar.getInstance()
        cal.set(ymd.y, ymd.m - 1, ymd.d, 12, 0, 0)
        return cal.get(Calendar.DAY_OF_WEEK)
    }

    private fun diffYmd(from: Ymd, to: Ymd): Triple<Int, Int, Int> {
        // Short months clamp to their last day (Jan 31 + 1 month = Feb 28), like anniversaries do
        fun plusMonths(count: Int): Ymd {
            val index = from.y * 12 + (from.m - 1) + count
            val year = index / 12
            val month = index % 12 + 1
            return Ymd(year, month, minOf(from.d, daysInMonth(year, month)))
        }
        var months = (to.y - from.y) * 12 + (to.m - from.m)
        if (utcMillis(plusMonths(months)) > utcMillis(to)) months -= 1
        val days = ((utcMillis(to) - utcMillis(plusMonths(months))) / DAY_MS).roundToInt()
        return Triple(months / 12, months % 12, days)
    }

    fun calc(iso: String, onDay: Ymd = today()): DateDiff {
        val a = parse(iso)
        val b = onDay
        val signed = ((utcMillis(b) - utcMillis(a)) / DAY_MS).roundToInt()
        val future = signed < 0
        val absDays = abs(signed)
        val (y, m, d) = if (future) diffYmd(b, a) else diffYmd(a, b)
        return DateDiff(
            years = y,
            months = m,
            days = d,
            totalDays = absDays,
            signedDays = signed,
            weeks = absDays / 7,
            future = future
        )
    }

    /** Whole hours since the start of the date, or left until it starts. */
    fun elapsedHours(iso: String, now: Calendar = Calendar.getInstance()): Long {
        val day = Ymd(
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH)
        )
        val diff = calc(iso, day)
        val hour = now.get(Calendar.HOUR_OF_DAY)
        return if (diff.future) {
            // Today is already partly used up, so only the days after it count in full
            (diff.totalDays - 1) * 24L + (23 - hour)
        } else {
            diff.totalDays * 24L + hour
        }
    }

    /** Local midnight at the start of [ymd]. */
    fun startOfDay(ymd: Ymd): Long = GregorianCalendar(ymd.y, ymd.m - 1, ymd.d).timeInMillis

    fun nextMidnight(now: Calendar = Calendar.getInstance()): Long =
        GregorianCalendar(
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH),
            now.get(Calendar.DAY_OF_MONTH) + 1
        ).timeInMillis

    fun timeParts(iso: String, now: Calendar = Calendar.getInstance()): TimeParts {
        val today = Ymd(
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH)
        )
        val diff = calc(iso, today)
        return if (diff.future) {
            // Today is already partly used up, so only the days after it count in full
            TimeParts(diff.totalDays - 1, nextMidnight(now) - now.timeInMillis, future = true)
        } else {
            TimeParts(diff.totalDays, now.timeInMillis - startOfDay(today), future = false)
        }
    }

    /** How much of the wait between adding a date and reaching it has passed, from 0 to 1. */
    fun countdownProgress(createdMillis: Long, iso: String, nowMillis: Long): Float {
        val target = startOfDay(parse(iso))
        if (nowMillis >= target) return 1f
        if (createdMillis >= nowMillis) return 0f
        return ((nowMillis - createdMillis).toDouble() / (target - createdMillis)).toFloat()
    }

    fun nextAnniversary(iso: String, onDay: Ymd = today()): AnniversaryInfo {
        val a = parse(iso)
        val b = onDay
        if (utcMillis(a) > utcMillis(b)) {
            val left = ((utcMillis(a) - utcMillis(b)) / DAY_MS).roundToInt()
            return AnniversaryInfo(a, left, 0, future = true)
        }
        fun make(year: Int) = Ymd(year, a.m, minOf(a.d, daysInMonth(year, a.m)))
        var next = make(b.y)
        // The date itself is not an anniversary, so the first one is always a year later
        if (next.y == a.y || utcMillis(next) < utcMillis(b)) {
            next = make(b.y + 1)
        }
        val left = ((utcMillis(next) - utcMillis(b)) / DAY_MS).roundToInt()
        return AnniversaryInfo(next, left, next.y - a.y, future = false)
    }

    fun dateAfterDays(iso: String, days: Int): Ymd {
        val a = parse(iso)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(a.y, a.m - 1, a.d, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, days)
        return Ymd(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun milestones(iso: String, customMilestones: List<Int> = emptyList()): List<MilestoneInfo> {
        val a = parse(iso)
        val b = today()
        val current = ((utcMillis(b) - utcMillis(a)) / DAY_MS).roundToInt()
        val start = maxOf(0, current)

        val defaultTargets = mutableListOf<Int>()
        for (m in MILESTONES) {
            if (m >= start && defaultTargets.size < 3) {
                defaultTargets.add(m)
            }
        }
        val step = 10_000
        while (defaultTargets.size < 3) {
            var next = ((maxOf(start, 10_001) + step - 1) / step) * step
            while (defaultTargets.contains(next)) next += step
            defaultTargets.add(next)
        }

        val customSet = customMilestones.filter { it in 1..100_000 }.toSet()
        val merged = (defaultTargets + customSet).distinct().sorted()

        return merged.map { days ->
            MilestoneInfo(
                days = days,
                date = dateAfterDays(iso, days),
                daysLeft = days - current,
                isCustom = days in customSet
            )
        }
    }

    fun formatDate(ymd: Ymd): String {
        val cal = Calendar.getInstance()
        cal.set(ymd.y, ymd.m - 1, ymd.d, 12, 0, 0)
        return DateFormat.getDateInstance(DateFormat.LONG, Locale.getDefault()).format(cal.time)
    }

    fun formatDate(iso: String): String = formatDate(parse(iso))

    fun formatTimestamp(millis: Long): String {
        val df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
        return df.format(millis)
    }

    fun formatNumber(value: Int): String = NumberFormat.getIntegerInstance().format(value)

    fun formatNumber(value: Long): String = NumberFormat.getIntegerInstance().format(value)

    fun plural(value: Int, unit: String): String = "$value $unit${if (value == 1) "" else "s"}"

    fun ordinal(value: Int): String {
        val suffixes = arrayOf("th", "st", "nd", "rd")
        val mod100 = value % 100
        val suffix = suffixes.getOrElse((mod100 - 20) % 10) {
            suffixes.getOrElse(mod100) { suffixes[0] }
        }
        return "$value$suffix"
    }

    fun headText(diff: DateDiff): String {
        if (diff.totalDays == 0) return "Today"
        val unit = when {
            diff.years >= 1 -> plural(diff.years, "year")
            diff.months >= 1 -> plural(diff.months, "month")
            else -> plural(diff.totalDays, "day")
        }
        return if (diff.future) "In $unit" else "$unit ago"
    }

    fun compactBreakdown(diff: DateDiff): String {
        if (diff.totalDays == 0) return "Today"
        val parts = buildList {
            if (diff.years > 0) add("${diff.years}y")
            if (diff.months > 0) add("${diff.months}m")
            if (diff.days > 0 || isEmpty()) add("${diff.days}d")
        }
        return if (diff.future) "in ${parts.joinToString(" ")}" else parts.joinToString(" ")
    }

    fun liveClockText(future: Boolean): String {
        val now = Calendar.getInstance()
        val h = if (future) 23 - now.get(Calendar.HOUR_OF_DAY) else now.get(Calendar.HOUR_OF_DAY)
        val m = if (future) 59 - now.get(Calendar.MINUTE) else now.get(Calendar.MINUTE)
        val s = if (future) 59 - now.get(Calendar.SECOND) else now.get(Calendar.SECOND)
        val label = if (future) "DAYS UNTIL" else "DAYS SINCE"
        return "%02d:%02d:%02d · %s".format(Locale.US, h, m, s, label)
    }

    fun timeOnlyClockText(future: Boolean): String {
        val now = Calendar.getInstance()
        val h = if (future) 23 - now.get(Calendar.HOUR_OF_DAY) else now.get(Calendar.HOUR_OF_DAY)
        val m = if (future) 59 - now.get(Calendar.MINUTE) else now.get(Calendar.MINUTE)
        val s = if (future) 59 - now.get(Calendar.SECOND) else now.get(Calendar.SECOND)
        return "%02d:%02d:%02d".format(Locale.US, h, m, s)
    }
}
