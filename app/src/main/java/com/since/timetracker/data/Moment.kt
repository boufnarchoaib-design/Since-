package com.since.timetracker.data

import java.util.UUID

val EMOJIS = listOf(
    "🎓", "❤️", "✈️", "🏠", "👶", "💍", "🎂", "🌅",
    "📸", "🐾", "💼", "🌱", "🎵", "⭐", "🏆", "🕊️"
)

val CATEGORIES = listOf(
    "Personal", "Relationships", "Education", "Travel", "Memories", "Other"
)

enum class NotifFrequency(val key: String, val label: String) {
    OFF("off", "Off"),
    DAILY("daily", "Daily"),
    WEEKLY("weekly", "Weekly"),
    MONTHLY("monthly", "Monthly"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromKey(key: String?): NotifFrequency =
            entries.firstOrNull { it.key == key } ?: OFF
    }
}

enum class SortMode(val key: String, val label: String) {
    NEWEST("new", "Newest"),
    OLDEST("old", "Oldest"),
    RECENTLY_ADDED("add", "Recently added"),
    NEXT_ANNIVERSARY("ann", "Next anniversary"),
    TITLE_AZ("az", "Title (A–Z)");

    companion object {
        fun fromKey(key: String?): SortMode =
            entries.firstOrNull { it.key == key } ?: NEWEST
    }
}

enum class ThemeMode(val key: String, val label: String) {
    AUTO("auto", "Auto"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

data class NotifConfig(
    val frequency: NotifFrequency = NotifFrequency.OFF,
    val time: String = "08:00",
    val everyDays: Int = 30
) {
    fun summary(): String {
        if (frequency == NotifFrequency.OFF) return "Reminders off"
        val prefix = when (frequency) {
            NotifFrequency.DAILY -> "Every day"
            NotifFrequency.WEEKLY -> "Every week"
            NotifFrequency.MONTHLY -> "Every month"
            NotifFrequency.CUSTOM -> "Every $everyDays ${if (everyDays == 1) "day" else "days"}"
            NotifFrequency.OFF -> ""
        }
        return "$prefix at $time"
    }
}

data class Moment(
    val id: String = newMomentId(),
    val title: String,
    val date: String, // yyyy-MM-dd
    val icon: String = "⭐",
    val category: String = "",
    val description: String = "",
    val pinned: Boolean = false,
    val created: Long = System.currentTimeMillis(),
    val notif: NotifConfig = NotifConfig(),
    val last: Long = 0L
)

fun newMomentId(): String = UUID.randomUUID().toString().replace("-", "").take(12)
