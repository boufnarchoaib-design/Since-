package com.since.timetracker.data

import java.util.UUID

val EMOJIS = listOf(
    "🎓", "❤️", "✈️", "🏠", "👶", "💍", "🎂", "🌅",
    "📸", "🐾", "💼", "🌱", "🎵", "⭐", "🏆", "🕊️"
)

val CATEGORIES = listOf(
    "Personal", "Relationships", "Education", "Travel", "Memories", "Other"
)

val DEFAULT_MILESTONE_ALERTS = listOf(100, 500, 1000)

enum class CounterDisplayMode(val key: String, val label: String) {
    YMD("ymd", "Years / Months / Days"),
    DAYS("days", "Total Days"),
    WEEKS("weeks", "Weeks"),
    HOURS("hours", "Hours");

    fun next(): CounterDisplayMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromKey(key: String?): CounterDisplayMode =
            entries.firstOrNull { it.key == key } ?: DAYS
    }
}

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

data class JournalNote(
    val id: String = newMomentId(),
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class PhotoItem(
    val id: String = newMomentId(),
    val fileName: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class NotifConfig(
    val frequency: NotifFrequency = NotifFrequency.OFF,
    val time: String = "08:00",
    val everyDays: Int = 30,
    val customMessage: String = "",
    val milestoneAlerts: Boolean = true,
    val customMilestones: List<Int> = emptyList(),
    val countdownAlert: Boolean = true
) {
    fun summary(): String {
        val recurring = if (frequency == NotifFrequency.OFF) {
            "Reminders off"
        } else {
            val prefix = when (frequency) {
                NotifFrequency.DAILY -> "Every day"
                NotifFrequency.WEEKLY -> "Every week"
                NotifFrequency.MONTHLY -> "Every month"
                NotifFrequency.CUSTOM -> "Every $everyDays ${if (everyDays == 1) "day" else "days"}"
                NotifFrequency.OFF -> ""
            }
            "$prefix at $time"
        }
        return if (milestoneAlerts) "$recurring · Milestone alerts on" else recurring
    }

    fun resolvedMessage(title: String, days: Int): String {
        val dayLabel = if (days == 1) "day" else "days"
        val formattedDays = DateMath.formatNumber(days)
        val trimmed = customMessage.trim()
        return if (trimmed.isNotEmpty()) {
            trimmed
                .replace("{days}", formattedDays)
                .replace("{title}", title)
        } else {
            "It\u2019s been $formattedDays $dayLabel since $title!"
        }
    }

    /** The part that makes sense as a starting point for other dates. */
    fun asDefaults(): NotifConfig = copy(customMessage = "", customMilestones = emptyList())

    fun allMilestoneTargets(): List<Int> =
        (DEFAULT_MILESTONE_ALERTS + customMilestones).filter { it in 1..100_000 }.distinct().sorted()
}

data class AppLockConfig(
    val enabled: Boolean = false,
    val useBiometric: Boolean = true,
    val pinHash: String = "",
    val pinSalt: String = "",
    val hideNotifDetails: Boolean = false,
    val questions: List<SecurityAnswer> = emptyList()
) {
    val hasPin: Boolean get() = pinHash.isNotEmpty() && pinSalt.isNotEmpty()
}

/** Where dates marked as private stay hidden. */
data class PrivacyConfig(
    val hideInWidget: Boolean = true,
    val hideOnLockScreen: Boolean = true,
    val hideInNotifications: Boolean = true
)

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
    val last: Long = 0L,
    val journal: List<JournalNote> = emptyList(),
    val photos: List<PhotoItem> = emptyList(),
    val lockScreen: Boolean = false,
    val isPrivate: Boolean = false
)

fun newMomentId(): String = UUID.randomUUID().toString().replace("-", "").take(12)
