package com.since.timetracker

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.Moment
import com.since.timetracker.data.MomentRepository
import com.since.timetracker.data.SortMode
import com.since.timetracker.data.ThemeMode
import com.since.timetracker.notifications.ReminderScheduler
import com.since.timetracker.ui.DetailScreen
import com.since.timetracker.ui.FormScreen
import com.since.timetracker.ui.HomeScreen
import com.since.timetracker.ui.NotificationScreen
import com.since.timetracker.ui.SettingsScreen
import com.since.timetracker.ui.SinceBackground
import com.since.timetracker.ui.SinceToast
import com.since.timetracker.ui.theme.SinceTheme
import kotlinx.coroutines.delay

sealed interface Screen {
    data object Home : Screen
    data class Detail(val id: String) : Screen
    data class Form(val editId: String?) : Screen
    data class Notifications(val id: String) : Screen
    data object Settings : Screen
}

class MainActivity : ComponentActivity() {
    private lateinit var repo: MomentRepository

    private var moments by mutableStateOf<List<Moment>>(emptyList())
    private var sortMode by mutableStateOf(SortMode.NEWEST)
    private var themeMode by mutableStateOf(ThemeMode.AUTO)
    private var currentScreen by mutableStateOf<Screen>(Screen.Home)
    private var toastMessage by mutableStateOf<String?>(null)

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        showToast(if (granted) "Notifications allowed" else "Permission denied")
        if (granted) {
            maybeRequestExactAlarm()
            ReminderScheduler.rescheduleAll(this, moments)
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val json = repo.exportJson(moments)
            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            showToast("Backup downloaded")
        } catch (_: Exception) {
            showToast("Could not save backup")
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val text = contentResolver.openInputStream(uri)?.use {
                it.bufferedReader(Charsets.UTF_8).readText()
            } ?: return@registerForActivityResult
            restoreBackup(text)
        } catch (_: Exception) {
            showToast("That doesn\u2019t look like a backup")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repo = MomentRepository(this)
        moments = repo.loadMoments()
        sortMode = repo.loadSort()
        themeMode = repo.loadTheme()

        ReminderScheduler.rescheduleAll(this, moments)

        setContent {
            SinceTheme(mode = themeMode) {
                LaunchedEffect(toastMessage) {
                    if (toastMessage != null) {
                        delay(2200L)
                        toastMessage = null
                    }
                }

                SinceBackground {
                    when (val screen = currentScreen) {
                        Screen.Home -> HomeScreen(
                            moments = moments,
                            sort = sortMode,
                            onSortChange = {
                                sortMode = it
                                repo.saveSort(it)
                            },
                            onOpenMoment = { currentScreen = Screen.Detail(it.id) },
                            onAddClick = { currentScreen = Screen.Form(null) },
                            onSettingsClick = { currentScreen = Screen.Settings }
                        )

                        is Screen.Detail -> {
                            val moment = moments.firstOrNull { it.id == screen.id }
                            if (moment == null) {
                                currentScreen = Screen.Home
                            } else {
                                DetailScreen(
                                    moment = moment,
                                    onBack = { currentScreen = Screen.Home },
                                    onShare = { shareMoment(moment) },
                                    onTogglePin = {
                                        updateMoments(
                                            moments.map {
                                                if (it.id == moment.id) it.copy(pinned = !it.pinned) else it
                                            }
                                        )
                                    },
                                    onEdit = { currentScreen = Screen.Form(moment.id) },
                                    onOpenNotifications = { currentScreen = Screen.Notifications(moment.id) },
                                    onDelete = {
                                        updateMoments(moments.filterNot { it.id == moment.id })
                                        currentScreen = Screen.Home
                                    }
                                )
                            }
                        }

                        is Screen.Form -> {
                            val existing = screen.editId?.let { id -> moments.firstOrNull { it.id == id } }
                            FormScreen(
                                existing = existing,
                                onBack = {
                                    currentScreen = if (existing != null) Screen.Detail(existing.id) else Screen.Home
                                },
                                onSave = { title, date, icon, category, description ->
                                    if (existing != null) {
                                        val updated = existing.copy(
                                            title = title,
                                            date = date,
                                            icon = icon,
                                            category = category,
                                            description = description,
                                            last = 0L
                                        )
                                        updateMoments(
                                            moments.map { if (it.id == existing.id) updated else it }
                                        )
                                        currentScreen = Screen.Detail(existing.id)
                                    } else {
                                        val created = Moment(
                                            title = title,
                                            date = date,
                                            icon = icon,
                                            category = category,
                                            description = description
                                        )
                                        updateMoments(moments + created)
                                        currentScreen = Screen.Notifications(created.id)
                                    }
                                },
                                onToast = ::showToast
                            )
                        }

                        is Screen.Notifications -> {
                            val moment = moments.firstOrNull { it.id == screen.id }
                            if (moment == null) {
                                currentScreen = Screen.Home
                            } else {
                                NotificationScreen(
                                    moment = moment,
                                    onBack = { currentScreen = Screen.Detail(moment.id) },
                                    onRequestPermissions = ::requestNotificationPermissions,
                                    onSave = { config ->
                                        val updated = moment.copy(notif = config, last = 0L)
                                        updateMoments(
                                            moments.map { if (it.id == moment.id) updated else it }
                                        )
                                        currentScreen = Screen.Detail(moment.id)
                                        showToast(
                                            if (config.frequency.key == "off") "Reminders off"
                                            else "Reminder saved"
                                        )
                                    }
                                )
                            }
                        }

                        Screen.Settings -> SettingsScreen(
                            themeMode = themeMode,
                            onThemeChange = {
                                themeMode = it
                                repo.saveTheme(it)
                            },
                            onBack = { currentScreen = Screen.Home },
                            onCopyBackup = {
                                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Since backup", repo.exportJson(moments)))
                                showToast("Backup copied")
                            },
                            onExportFile = {
                                val today = DateMath.today()
                                exportBackupLauncher.launch("since-backup-${today.toIso()}.json")
                            },
                            onImportFile = {
                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onRestoreText = ::restoreBackup
                        )
                    }

                    SinceToast(message = toastMessage)
                }
            }
        }
    }

    private fun updateMoments(next: List<Moment>) {
        moments = next
        repo.saveMoments(next)
        ReminderScheduler.rescheduleAll(this, next)
    }

    private fun restoreBackup(raw: String) {
        val result = repo.importJson(raw, moments)
        if (result == null) {
            showToast("That doesn\u2019t look like a backup")
            return
        }
        val (merged, count) = result
        updateMoments(merged)
        showToast("$count restored")
    }

    private fun shareMoment(moment: Moment) {
        val diff = DateMath.calc(moment.date)
        val parts = buildList {
            if (diff.years > 0) add(DateMath.plural(diff.years, "year"))
            if (diff.months > 0) add(DateMath.plural(diff.months, "month"))
            if (diff.days > 0 || isEmpty()) add(DateMath.plural(diff.days, "day"))
        }
        val ago = when {
            diff.totalDays == 0 -> "Today"
            diff.future -> "${DateMath.formatNumber(diff.totalDays)} ${if (diff.totalDays == 1) "day" else "days"} to go"
            else -> "${DateMath.formatNumber(diff.totalDays)} ${if (diff.totalDays == 1) "day" else "days"} ago"
        }
        val text = "${moment.icon} ${moment.title} — $ago (${parts.joinToString(", ")})\n${DateMath.formatDate(moment.date)}"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, moment.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(sendIntent, "Share moment"))
    }

    private fun requestNotificationPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        showToast("Notifications allowed")
        maybeRequestExactAlarm()
        ReminderScheduler.rescheduleAll(this, moments)
    }

    private fun maybeRequestExactAlarm() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:$packageName")
                        )
                    )
                } catch (_: Exception) {
                    // Fallback to inexact alarms gracefully
                }
            }
        }
    }

    private fun showToast(message: String) {
        toastMessage = message
    }
}
