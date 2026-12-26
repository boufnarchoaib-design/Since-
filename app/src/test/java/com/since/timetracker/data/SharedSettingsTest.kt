package com.since.timetracker.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedSettingsTest {
    private val reminders = NotifConfig(
        frequency = NotifFrequency.CUSTOM,
        time = "19:00",
        everyDays = 12,
        milestoneAlerts = false,
        countdownAlert = false
    )

    @Test
    fun settingsSurviveExportAndImport() {
        val settings = SharedSettings(ThemeMode.DARK, SortMode.TITLE_AZ, reminders)
        assertEquals(settings, SharedSettings.parse(settings.toJson()))
    }

    @Test
    fun exportHoldsOnlyTheAllowedFields() {
        val personal = reminders.copy(customMessage = "secret", customMilestones = listOf(777))
        val json = JSONObject(SharedSettings(ThemeMode.DARK, SortMode.OLDEST, personal).toJson())
        assertEquals(setOf("app", "type", "v", "theme", "sort", "reminders"), json.keySet())
        assertEquals(
            setOf("frequency", "time", "everyDays", "milestoneAlerts", "countdownAlert"),
            json.getJSONObject("reminders").keySet()
        )
    }

    @Test
    fun unusableFilesAreRejected() {
        assertNull(SharedSettings.parse("not json"))
        assertNull(SharedSettings.parse("""{"app":"since","v":2,"items":[]}"""))
        assertNull(SharedSettings.parse("""{"app":"since","type":"settings","theme":"pink"}"""))
    }

    @Test
    fun badValuesAreSkippedOrCorrected() {
        val parsed = SharedSettings.parse(
            """{"app":"since","type":"settings","theme":"pink","sort":"az",
               "reminders":{"frequency":"daily","time":"99:99","everyDays":-5}}"""
        )!!
        assertNull(parsed.theme)
        assertEquals(SortMode.TITLE_AZ, parsed.sort)
        assertEquals(NotifConfig(frequency = NotifFrequency.DAILY, everyDays = 1), parsed.reminders)
    }
}
