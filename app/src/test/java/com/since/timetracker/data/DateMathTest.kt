package com.since.timetracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class DateMathTest {
    @Test
    fun timePartsCountDownToMidnightOfTheDate() {
        val now = java.util.GregorianCalendar(2025, 5, 10, 21, 30, 0)
        val halfPastTwoHours = (2 * 60 + 30) * 60_000L
        assertEquals(TimeParts(0, halfPastTwoHours, true), DateMath.timeParts("2025-06-11", now))
        assertEquals(TimeParts(4, halfPastTwoHours, true), DateMath.timeParts("2025-06-15", now))
    }

    @Test
    fun timePartsReachZeroExactlyWhenTheDateStarts() {
        val zero = java.util.GregorianCalendar(2025, 5, 11)
        assertEquals(TimeParts(0, 0L, false), DateMath.timeParts("2025-06-11", zero))
        assertEquals(DateMath.startOfDay(Ymd(2025, 6, 11)), zero.timeInMillis)
        zero.add(java.util.Calendar.SECOND, -1)
        assertEquals(TimeParts(0, 1000L, true), DateMath.timeParts("2025-06-11", zero))
    }

    @Test
    fun timePartsCountUpFromPastDates() {
        val now = java.util.GregorianCalendar(2025, 5, 10, 1, 0, 0)
        assertEquals(TimeParts(2, 3_600_000L, false), DateMath.timeParts("2025-06-08", now))
    }

    @Test
    fun countdownProgressStaysBetweenZeroAndOne() {
        val target = DateMath.startOfDay(Ymd(2025, 6, 11))
        assertEquals(0.5f, DateMath.countdownProgress(target - 2000, "2025-06-11", target - 1000), 0.001f)
        assertEquals(0f, DateMath.countdownProgress(target - 500, "2025-06-11", target - 1000), 0f)
        assertEquals(1f, DateMath.countdownProgress(target - 2000, "2025-06-11", target + 1), 0f)
    }

    private fun ymd(iso: String) = DateMath.parse(iso)

    private fun breakdown(from: String, today: String): Triple<Int, Int, Int> {
        val diff = DateMath.calc(from, ymd(today))
        return Triple(diff.years, diff.months, diff.days)
    }

    @Test
    fun endOfMonthNeverGivesNegativeDays() {
        assertEquals(Triple(0, 1, 1), breakdown("2026-01-31", "2026-03-01"))
        assertEquals(Triple(0, 1, 1), breakdown("2026-01-30", "2026-03-01"))
        assertEquals(Triple(0, 1, 0), breakdown("2026-01-31", "2026-02-28"))
    }

    @Test
    fun breakdownIsAlwaysInRange() {
        for (start in listOf("2023-12-31", "2024-01-31", "2024-02-29", "2025-08-15")) {
            for (offset in 0..1500) {
                val day = DateMath.dateAfterDays(start, offset)
                val diff = DateMath.calc(start, day)
                assertEquals(offset, diff.totalDays)
                assertTrue("$start to $day: $diff", diff.months in 0..11 && diff.days in 0..30)
            }
        }
    }

    @Test
    fun ordinaryBreakdown() {
        assertEquals(Triple(2, 3, 5), breakdown("2024-01-10", "2026-04-15"))
        assertEquals(Triple(0, 11, 30), breakdown("2025-01-01", "2025-12-31"))
        assertEquals(Triple(0, 0, 0), breakdown("2026-05-05", "2026-05-05"))
    }

    @Test
    fun futureDates() {
        val diff = DateMath.calc("2026-03-01", ymd("2026-01-31"))
        assertTrue(diff.future)
        assertEquals(29, diff.totalDays)
        assertEquals(-29, diff.signedDays)
    }

    @Test
    fun hoursUntilTomorrowExcludeTheHoursAlreadyGone() {
        val now = GregorianCalendar(2026, Calendar.JUNE, 10, 10, 30, 0)
        assertEquals(13L, DateMath.elapsedHours("2026-06-11", now))
        assertEquals(37L, DateMath.elapsedHours("2026-06-12", now))
    }

    @Test
    fun hoursSince() {
        val now = GregorianCalendar(2026, Calendar.JUNE, 10, 10, 30, 0)
        assertEquals(10L, DateMath.elapsedHours("2026-06-10", now))
        assertEquals(34L, DateMath.elapsedHours("2026-06-09", now))
    }

    @Test
    fun firstAnniversaryIsAYearAfterTheDate() {
        val info = DateMath.nextAnniversary("2026-06-10", ymd("2026-06-10"))
        assertEquals(1, info.age)
        assertEquals(365, info.daysLeft)
        assertEquals(Ymd(2027, 6, 10), info.date)
    }

    @Test
    fun anniversaryToday() {
        val info = DateMath.nextAnniversary("2020-06-10", ymd("2026-06-10"))
        assertEquals(6, info.age)
        assertEquals(0, info.daysLeft)
    }

    @Test
    fun leapDayAnniversary() {
        val common = DateMath.nextAnniversary("2024-02-29", ymd("2026-01-01"))
        assertEquals(Ymd(2026, 2, 28), common.date)
        val leap = DateMath.nextAnniversary("2024-02-29", ymd("2027-03-01"))
        assertEquals(Ymd(2028, 2, 29), leap.date)
    }

    @Test
    fun validation() {
        assertTrue(DateMath.validDate("2024-02-29"))
        assertFalse(DateMath.validDate("2026-02-29"))
        assertFalse(DateMath.validDate("2026-13-01"))
        assertFalse(DateMath.validTime("24:00"))
    }

    @Test
    fun ordinals() {
        val expected = mapOf(1 to "1st", 2 to "2nd", 3 to "3rd", 4 to "4th", 11 to "11th", 12 to "12th", 21 to "21st", 111 to "111th")
        expected.forEach { (value, text) -> assertEquals(text, DateMath.ordinal(value)) }
    }
}
