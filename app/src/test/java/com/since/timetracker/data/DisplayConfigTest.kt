package com.since.timetracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class DisplayConfigTest {
    private val now: Calendar = GregorianCalendar(2026, Calendar.DECEMBER, 26, 12, 0, 0)
    private val past = Moment(title = "Rome", date = "2025-10-20", icon = "X")

    private fun row(config: DisplayConfig, date: String = past.date, hide: Boolean = false) =
        config.lockRow(past.copy(date = date), hide, now)

    @Test
    fun defaultsMatchEarlierVersions() {
        val row = row(DisplayConfig())
        assertEquals(listOf("X Rome", "", "432d", "ago"), listOf(row.title, row.date, row.count, row.label))
        assertEquals(12 * 3_600_000L, row.clock?.clockMillis)
        assertEquals(
            AlertText("X Rome", "hello"),
            DisplayConfig().alertText(past, "hello", "generic")
        )
    }

    @Test
    fun countersHandlePastTodayAndTomorrow() {
        val days = DisplayConfig(lockCounter = LockCounter.DAYS)
        val full = DisplayConfig(lockCounter = LockCounter.FULL)
        val none = DisplayConfig(lockCounter = LockCounter.NONE)
        assertEquals("1y 2m 6d", row(full).count)
        assertEquals("1y", row(full, "2025-12-26").count)
        assertEquals("1d", row(days, "2026-12-27").count)
        assertEquals("left", row(days, "2026-12-27").label)
        assertNull(row(days).clock)
        // Less than a day is left, so the clock stands alone
        assertEquals("", row(DisplayConfig(), "2026-12-27").count)
        assertNotNull(row(DisplayConfig(), "2026-12-27").clock)
        assertEquals("Today", row(full, "2026-12-26").count)
        assertEquals("", row(full, "2026-12-26").label)
        assertEquals("", row(none).count + row(none).label)
        assertNull(row(none).clock)
    }

    @Test
    fun dateTakesTheTitlesPlaceWhenNothingElseIsShown() {
        val date = DateMath.formatDate(past.date)
        assertEquals(date, row(DisplayConfig(lockDate = true)).date)
        val only = row(DisplayConfig(lockIcon = false, lockTitle = false, lockDate = true))
        assertEquals(date to "", only.title to only.date)
        assertEquals("Saved date", row(DisplayConfig(lockIcon = false, lockTitle = false)).title)
    }

    @Test
    fun hidingDetailsWinsOverEveryChoice() {
        val row = row(DisplayConfig(lockDate = true), hide = true)
        assertEquals("Saved date" to "", row.title to row.date)
    }

    @Test
    fun hiddenTitleStaysOutOfTheMessage() {
        val config = DisplayConfig(alertTitle = false)
        val message = NotifConfig().resolvedMessage(config.subject(past), 5)
        val text = config.alertText(past, message, "generic")
        assertFalse((text.title + text.body).contains("Rome"))
        assertEquals("X", text.title)
    }

    @Test
    fun reminderIsNeverEmpty() {
        val nothing = DisplayConfig(alertIcon = false, alertTitle = false, alertMessage = false)
        assertEquals(AlertText("Since", "generic"), nothing.alertText(past, "hello", "generic", celebrate = true))
        assertEquals(
            AlertText("🎉 X Rome", ""),
            DisplayConfig(alertMessage = false).alertText(past, "hello", "generic", celebrate = true)
        )
    }
}
