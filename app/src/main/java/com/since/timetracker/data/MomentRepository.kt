package com.since.timetracker.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class MomentRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** True if the last [loadMoments] call had to skip data it couldn't read. */
    var lastLoadIncomplete = false
        private set

    fun loadMoments(): List<Moment> {
        val raw = prefs.getString(KEY_MOMENTS, "[]") ?: "[]"
        val result = mutableListOf<Moment>()
        lastLoadIncomplete = try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                parseMoment(arr.optJSONObject(i))?.let(result::add)
            }
            result.size < arr.length()
        } catch (_: Exception) {
            true
        }
        // The next save replaces the stored text, so keep the original for recovery
        if (lastLoadIncomplete) {
            prefs.edit().putString(KEY_UNREADABLE, raw).apply()
        }
        return result
    }

    fun saveMoments(moments: List<Moment>) {
        val arr = JSONArray()
        for (m in moments) {
            arr.put(toJson(m, includePhotoData = false))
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

    fun loadCounterMode(): CounterDisplayMode =
        CounterDisplayMode.fromKey(prefs.getString(KEY_COUNTER_MODE, CounterDisplayMode.DAYS.key))

    fun saveCounterMode(mode: CounterDisplayMode) {
        prefs.edit().putString(KEY_COUNTER_MODE, mode.key).apply()
    }

    /** Reminder settings that new dates start with. */
    fun loadReminderDefaults(): NotifConfig = try {
        prefs.getString(KEY_REMINDER_DEFAULTS, null)
            ?.let { SharedSettings.remindersFromJson(JSONObject(it)) } ?: NotifConfig()
    } catch (_: Exception) {
        NotifConfig()
    }

    fun saveReminderDefaults(config: NotifConfig) {
        prefs.edit()
            .putString(KEY_REMINDER_DEFAULTS, SharedSettings.remindersToJson(config).toString())
            .apply()
    }

    fun loadPrivacy(): PrivacyConfig = PrivacyConfig(
        hideInWidget = prefs.getBoolean(KEY_HIDE_WIDGET, true),
        hideOnLockScreen = prefs.getBoolean(KEY_HIDE_LOCK_SCREEN, true),
        hideInNotifications = prefs.getBoolean(KEY_HIDE_NOTIFICATIONS, true)
    )

    fun savePrivacy(config: PrivacyConfig) {
        prefs.edit()
            .putBoolean(KEY_HIDE_WIDGET, config.hideInWidget)
            .putBoolean(KEY_HIDE_LOCK_SCREEN, config.hideOnLockScreen)
            .putBoolean(KEY_HIDE_NOTIFICATIONS, config.hideInNotifications)
            .apply()
    }

    fun loadDisplay(): DisplayConfig = try {
        val obj = JSONObject(prefs.getString(KEY_DISPLAY, null) ?: "{}")
        DisplayConfig(
            lockIcon = obj.optBoolean("lockIcon", true),
            lockTitle = obj.optBoolean("lockTitle", true),
            lockDate = obj.optBoolean("lockDate", false),
            lockCounter = LockCounter.entries.firstOrNull { it.key == obj.optString("lockCounter") }
                ?: LockCounter.DAYS_CLOCK,
            alertIcon = obj.optBoolean("alertIcon", true),
            alertTitle = obj.optBoolean("alertTitle", true),
            alertMessage = obj.optBoolean("alertMessage", true)
        )
    } catch (_: Exception) {
        DisplayConfig()
    }

    fun saveDisplay(config: DisplayConfig) {
        val obj = JSONObject()
            .put("lockIcon", config.lockIcon)
            .put("lockTitle", config.lockTitle)
            .put("lockDate", config.lockDate)
            .put("lockCounter", config.lockCounter.key)
            .put("alertIcon", config.alertIcon)
            .put("alertTitle", config.alertTitle)
            .put("alertMessage", config.alertMessage)
        prefs.edit().putString(KEY_DISPLAY, obj.toString()).apply()
    }

    fun loadLockNotification(): Boolean = prefs.getBoolean(KEY_LOCK_NOTIFICATION, false)

    fun saveLockNotification(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_NOTIFICATION, enabled).apply()
    }

    fun loadAppLock(): AppLockConfig {
        val raw = prefs.getString(KEY_APP_LOCK, null) ?: return AppLockConfig()
        return try {
            val obj = JSONObject(raw)
            AppLockConfig(
                enabled = obj.optBoolean("enabled", false),
                useBiometric = obj.optBoolean("useBiometric", true),
                pinHash = obj.optString("pinHash", ""),
                pinSalt = obj.optString("pinSalt", ""),
                hideNotifDetails = obj.optBoolean("hideNotifDetails", false),
                questions = parseQuestions(obj.optJSONArray("questions"))
            )
        } catch (_: Exception) {
            AppLockConfig()
        }
    }

    private fun parseQuestions(arr: JSONArray?): List<SecurityAnswer> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let {
                SecurityAnswer(it.optString("q"), it.optString("salt"), it.optString("hash"))
            }
        }
    }

    fun saveAppLock(config: AppLockConfig) {
        val questions = JSONArray()
        for (q in config.questions) {
            questions.put(JSONObject().put("q", q.questionId).put("salt", q.salt).put("hash", q.hash))
        }
        val obj = JSONObject()
            .put("enabled", config.enabled)
            .put("useBiometric", config.useBiometric)
            .put("pinHash", config.pinHash)
            .put("pinSalt", config.pinSalt)
            .put("hideNotifDetails", config.hideNotifDetails)
            .put("questions", questions)
        prefs.edit().putString(KEY_APP_LOCK, obj.toString()).apply()
    }

    fun exportJson(moments: List<Moment>, includePhotos: Boolean = true): String {
        val arr = JSONArray()
        for (m in moments) arr.put(toJson(m, includePhotoData = includePhotos))
        val lock = loadAppLock()
        return JSONObject()
            .put("app", "since")
            .put("v", 2)
            .put("settings", JSONObject().put("hideNotifDetails", lock.hideNotifDetails))
            .put("items", arr)
            .toString()
    }

    /**
     * Parses a backup JSON (compatible with both v1 HTML/Kotlin backups and v2 backups with
     * milestones, custom notification messages, journal notes, and embedded photos).
     * Returns pair of (mergedList, restoredCount), or null if the text isn't valid backup JSON.
     */
    fun importJson(raw: String, existing: List<Moment>): Pair<List<Moment>, Int>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val rootObj: JSONObject?
        val arr = try {
            if (trimmed.startsWith("[")) {
                rootObj = null
                JSONArray(trimmed)
            } else {
                rootObj = JSONObject(trimmed)
                rootObj.optJSONArray("items") ?: return null
            }
        } catch (_: Exception) {
            return null
        }

        // Restore privacy notification setting if included
        rootObj?.optJSONObject("settings")?.let { settingsObj ->
            if (settingsObj.has("hideNotifDetails")) {
                val cur = loadAppLock()
                saveAppLock(cur.copy(hideNotifDetails = settingsObj.optBoolean("hideNotifDetails", cur.hideNotifDetails)))
            }
        }

        val merged = existing.toMutableList()
        var restored = 0
        for (i in 0 until arr.length()) {
            val itemObj = arr.optJSONObject(i) ?: continue
            // Restore any embedded photo payloads first
            itemObj.optJSONArray("photos")?.let { photosArr ->
                for (p in 0 until photosArr.length()) {
                    val po = photosArr.optJSONObject(p) ?: continue
                    val fn = po.optString("fileName", "")
                    val b64 = po.optString("data", "")
                    if (fn.isNotEmpty() && b64.isNotEmpty()) {
                        MediaStorage.decodePhotoBase64(context, fn, b64)
                    }
                }
            }
            val item = parseMoment(itemObj) ?: continue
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

    private fun toJson(m: Moment, includePhotoData: Boolean): JSONObject {
        val customMsArr = JSONArray()
        for (cm in m.notif.customMilestones) customMsArr.put(cm)

        val journalArr = JSONArray()
        for (note in m.journal) {
            journalArr.put(
                JSONObject()
                    .put("id", note.id)
                    .put("text", note.text)
                    .put("ts", note.timestamp)
            )
        }

        val photosArr = JSONArray()
        for (photo in m.photos) {
            val po = JSONObject()
                .put("id", photo.id)
                .put("fileName", photo.fileName)
                .put("addedAt", photo.addedAt)
            if (includePhotoData) {
                MediaStorage.encodePhotoBase64(context, photo.fileName)?.let { b64 ->
                    po.put("data", b64)
                }
            }
            photosArr.put(po)
        }

        return JSONObject()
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
                    .put("msg", m.notif.customMessage)
                    .put("msAlerts", m.notif.milestoneAlerts)
                    .put("customMs", customMsArr)
                    .put("cdAlert", m.notif.countdownAlert)
            )
            .put("journal", journalArr)
            .put("photos", photosArr)
            .put("last", m.last)
            .put("lock", m.lockScreen)
            .put("private", m.isPrivate)
    }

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
        val customMsg = notifObj?.optString("msg", "")?.take(240) ?: ""
        val msAlerts = notifObj?.optBoolean("msAlerts", true) ?: true

        val customMs = mutableListOf<Int>()
        notifObj?.optJSONArray("customMs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val v = arr.optInt(i, -1)
                if (v in 1..100_000) customMs.add(v)
            }
        }

        val journal = mutableListOf<JournalNote>()
        obj.optJSONArray("journal")?.let { arr ->
            for (i in 0 until arr.length()) {
                val jo = arr.optJSONObject(i) ?: continue
                val text = jo.optString("text", "").trim()
                if (text.isEmpty()) continue
                journal.add(
                    JournalNote(
                        id = jo.optString("id", newMomentId()).ifBlank { newMomentId() },
                        text = text.take(2000),
                        timestamp = jo.optLong("ts", System.currentTimeMillis())
                    )
                )
            }
        }

        val photos = mutableListOf<PhotoItem>()
        obj.optJSONArray("photos")?.let { arr ->
            for (i in 0 until arr.length()) {
                val po = arr.optJSONObject(i) ?: continue
                val fn = po.optString("fileName", "").trim()
                if (fn.isEmpty()) continue
                photos.add(
                    PhotoItem(
                        id = po.optString("id", newMomentId()).ifBlank { newMomentId() },
                        fileName = fn.replace(Regex("[^a-zA-Z0-9._-]"), "_"),
                        addedAt = po.optLong("addedAt", System.currentTimeMillis())
                    )
                )
            }
        }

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
            notif = NotifConfig(
                frequency = freq,
                time = time,
                everyDays = every,
                customMessage = customMsg,
                milestoneAlerts = msAlerts,
                customMilestones = customMs.distinct().sorted(),
                countdownAlert = notifObj?.optBoolean("cdAlert", true) ?: true
            ),
            last = obj.optLong("last", 0L),
            journal = journal.sortedByDescending { it.timestamp },
            photos = photos,
            lockScreen = obj.optBoolean("lock", false),
            isPrivate = obj.optBoolean("private", false)
        )
    }

    companion object {
        private const val PREFS_NAME = "since_prefs"
        private const val KEY_MOMENTS = "since.v1"
        private const val KEY_UNREADABLE = "since.v1.unreadable"
        private const val KEY_SORT = "since.sort"
        private const val KEY_THEME = "since.theme"
        private const val KEY_COUNTER_MODE = "since.counter_mode"
        private const val KEY_REMINDER_DEFAULTS = "since.reminder_defaults"
        private const val KEY_HIDE_WIDGET = "since.private.widget"
        private const val KEY_HIDE_LOCK_SCREEN = "since.private.lock_screen"
        private const val KEY_HIDE_NOTIFICATIONS = "since.private.notifications"
        private const val KEY_DISPLAY = "since.display"
        private const val KEY_LOCK_NOTIFICATION = "since.lock_notification"
        private const val KEY_APP_LOCK = "since.lock"
    }
}
