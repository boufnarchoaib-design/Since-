package com.since.timetracker.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class MomentRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMoments(): List<Moment> {
        val raw = prefs.getString(KEY_MOMENTS, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<Moment>()
            for (i in 0 until arr.length()) {
                parseMoment(arr.optJSONObject(i))?.let(result::add)
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMoments(moments: List<Moment>) {
        val arr = JSONArray()
        for (m in moments) {
            arr.put(toJson(m))
        }
        prefs.edit().putString(KEY_MOMENTS, arr.toString()).apply()
    }

    fun loadSort(): SortMode = SortMode.fromKey(prefs.getString(KEY_SORT, SortMode.NEWEST.key))

    fun saveSort(sort: SortMode) {
        prefs.edit().putString(KEY_SORT, sort.key).apply()
    }

    fun loadTheme(): ThemeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.AUTO.key))

    fun saveTheme(theme: ThemeMode) {
        prefs.edit().putString(KEY_THEME, theme.key).apply()
    }

    fun exportJson(moments: List<Moment>): String {
        val arr = JSONArray()
        for (m in moments) arr.put(toJson(m))
        return JSONObject()
            .put("app", "since")
            .put("v", 1)
            .put("items", arr)
            .toString()
    }

    /**
     * Parses a backup JSON (compatible with the original web/Capacitor Since backup format).
     * Returns pair of (mergedList, restoredCount), or null if the text isn't valid backup JSON.
     */
    fun importJson(raw: String, existing: List<Moment>): Pair<List<Moment>, Int>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val arr = try {
            if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("items") ?: return null
            }
        } catch (_: Exception) {
            return null
        }

        val merged = existing.toMutableList()
        var restored = 0
        for (i in 0 until arr.length()) {
            val item = parseMoment(arr.optJSONObject(i)) ?: continue
            val idx = merged.indexOfFirst { it.id == item.id }
            if (idx >= 0) {
                merged[idx] = item
            } else {
                merged.add(item)
            }
            restored++
        }
        return merged to restored
    }

    private fun toJson(m: Moment): JSONObject = JSONObject()
        .put("id", m.id)
        .put("title", m.title)
        .put("date", m.date)
        .put("icon", m.icon)
        .put("cat", m.category)
        .put("desc", m.description)
        .put("pin", m.pinned)
        .put("created", m.created)
        .put(
            "n",
            JSONObject()
                .put("f", m.notif.frequency.key)
                .put("t", m.notif.time)
                .put("every", m.notif.everyDays)
        )
        .put("last", m.last)

    private fun parseMoment(obj: JSONObject?): Moment? {
        if (obj == null) return null
        val id = obj.optString("id", "").trim()
        val title = obj.optString("title", "").trim()
        val date = obj.optString("date", "").trim()
        if (id.isEmpty() || title.isEmpty() || !DateMath.validDate(date)) return null

        val notifObj = obj.optJSONObject("n")
        val freq = NotifFrequency.fromKey(notifObj?.optString("f", "off"))
        val rawTime = notifObj?.optString("t", "08:00")
        val time = if (DateMath.validTime(rawTime)) rawTime!! else "08:00"
        val every = (notifObj?.optInt("every", 30) ?: 30).coerceIn(1, 3650)

        return Moment(
            id = id.take(64),
            title = title.take(60),
            date = date,
            icon = obj.optString("icon", "⭐").ifBlank { "⭐" }.take(8),
            category = obj.optString("cat", "").take(40),
            description = obj.optString("desc", "").take(2000),
            pinned = obj.optBoolean("pin", false),
            created = obj.optLong("created", System.currentTimeMillis()).takeIf { it > 0 }
                ?: System.currentTimeMillis(),
            notif = NotifConfig(frequency = freq, time = time, everyDays = every),
            last = obj.optLong("last", 0L)
        )
    }

    companion object {
        private const val PREFS_NAME = "since_prefs"
        private const val KEY_MOMENTS = "since.v1"
        private const val KEY_SORT = "since.sort"
        private const val KEY_THEME = "since.theme"
    }
}
