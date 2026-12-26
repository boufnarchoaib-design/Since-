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
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.since.timetracker.data.AppLockConfig
import com.since.timetracker.data.AppLockManager
import com.since.timetracker.data.CounterDisplayMode
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.JournalNote
import com.since.timetracker.data.MediaStorage
import com.since.timetracker.data.Moment
import com.since.timetracker.data.MomentRepository
import com.since.timetracker.data.PhotoItem
import com.since.timetracker.data.SortMode
import com.since.timetracker.data.ThemeMode
import com.since.timetracker.notifications.ReminderScheduler
import com.since.timetracker.ui.DetailScreen
import com.since.timetracker.ui.FormScreen
import com.since.timetracker.ui.HomeScreen
import com.since.timetracker.ui.LockScreen
import com.since.timetracker.ui.NotificationScreen
import com.since.timetracker.ui.SettingsScreen
import com.since.timetracker.ui.ShareCardGenerator
import com.since.timetracker.ui.SinceBackground
import com.since.timetracker.ui.SinceToast
import com.since.timetracker.ui.theme.SinceTheme
import com.since.timetracker.widget.SinceWidgetProvider
import kotlinx.coroutines.delay

sealed interface Screen {
    data object Home : Screen
    data class Detail(val id: String) : Screen
    data class Form(val editId: String?) : Screen
    data class Notifications(val id: String) : Screen
    data object Settings : Screen
    data class SetupPin(val enableAfter: Boolean) : Screen
}

class MainActivity : FragmentActivity() {
    private lateinit var repo: MomentRepository

    private var moments by mutableStateOf<List<Moment>>(emptyList())
    private var sortMode by mutableStateOf(SortMode.NEWEST)
    private var themeMode by mutableStateOf(ThemeMode.AUTO)
    private var counterMode by mutableStateOf(CounterDisplayMode.DAYS)
    private var appLock by mutableStateOf(AppLockConfig())
    private var isUnlocked by mutableStateOf(true)
    private var currentScreen by mutableStateOf<Screen>(Screen.Home)
    private var toastMessage by mutableStateOf<String?>(null)
    private var pendingPhotoMomentId: String? = null
    private var suppressNextRelock = false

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
            val json = repo.exportJson(moments, includePhotos = true)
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

    private val pickPhotoLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetId = pendingPhotoMomentId
        pendingPhotoMomentId = null
        if (uri == null || targetId == null) return@registerForActivityResult
        val photo = MediaStorage.savePickedPhoto(this, uri)
        if (photo == null) {
            showToast("Could not attach photo")
            return@registerForActivityResult
        }
        updateMoments(
            moments.map { m ->
                if (m.id == targetId) m.copy(photos = m.photos + photo) else m
            }
        )
        showToast("Photo added")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repo = MomentRepository(this)
        moments = repo.loadMoments()
        sortMode = repo.loadSort()
        themeMode = repo.loadTheme()
        counterMode = repo.loadCounterMode()
        appLock = repo.loadAppLock()
        isUnlocked = !appLock.enabled

        ReminderScheduler.rescheduleAll(this, moments)
        SinceWidgetProvider.updateAll(this)

        setContent {
            SinceTheme(mode = themeMode) {
                val systemDark = isSystemInDarkTheme()
                val isDarkEffective = when (themeMode) {
                    ThemeMode.AUTO -> systemDark
                    ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                }

                LaunchedEffect(toastMessage) {
                    if (toastMessage != null) {
                        delay(2200L)
                        toastMessage = null
                    }
                }

                // Auto-trigger biometric prompt once when locked
                val canBio = AppLockManager.canUseBiometric(this)
                LaunchedEffect(isUnlocked, appLock.enabled, appLock.useBiometric) {
                    if (!isUnlocked && appLock.enabled && appLock.useBiometric && canBio) {
                        AppLockManager.showBiometricPrompt(
                            activity = this@MainActivity,
                            onSuccess = { isUnlocked = true },
                            onError = { showToast(it) }
                        )
                    }
                }

                if (!isUnlocked && appLock.enabled) {
                    LockScreen(
                        canUseBiometric = appLock.useBiometric && canBio,
                        hasPin = appLock.hasPin,
                        onVerifyPin = { pin ->
                            val ok = AppLockManager.verifyPin(pin, appLock)
                            if (ok) isUnlocked = true
                            ok
                        },
                        onRequestBiometric = {
                            AppLockManager.showBiometricPrompt(
                                activity = this@MainActivity,
                                onSuccess = { isUnlocked = true },
                                onError = { showToast(it) }
                            )
                        }
                    )
                } else {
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
                                        counterMode = counterMode,
                                        onCycleCounterMode = {
                                            val next = counterMode.next()
                                            counterMode = next
                                            repo.saveCounterMode(next)
                                        },
                                        onBack = { currentScreen = Screen.Home },
                                        onShareText = { shareMomentText(moment) },
                                        onShareCard = { shareMomentCard(moment, isDarkEffective) },
                                        onTogglePin = {
                                            updateMoments(
                                                moments.map {
                                                    if (it.id == moment.id) it.copy(pinned = !it.pinned) else it
                                                }
                                            )
                                        },
                                        onEdit = { currentScreen = Screen.Form(moment.id) },
                                        onOpenNotifications = { currentScreen = Screen.Notifications(moment.id) },
                                        onAddCustomMilestone = { days ->
                                            updateMoments(
                                                moments.map { m ->
                                                    if (m.id == moment.id) {
                                                        val nextMs = (m.notif.customMilestones + days)
                                                            .distinct()
                                                            .sorted()
                                                        m.copy(notif = m.notif.copy(customMilestones = nextMs))
                                                    } else m
                                                }
                                            )
                                            showToast("Milestone added")
                                        },
                                        onRemoveCustomMilestone = { days ->
                                            updateMoments(
                                                moments.map { m ->
                                                    if (m.id == moment.id) {
                                                        val nextMs = m.notif.customMilestones.filterNot { it == days }
                                                        m.copy(notif = m.notif.copy(customMilestones = nextMs))
                                                    } else m
                                                }
                                            )
                                        },
                                        onAddPhoto = {
                                            suppressNextRelock = true
                                            pendingPhotoMomentId = moment.id
                                            pickPhotoLauncher.launch(arrayOf("image/*"))
                                        },
                                        onDeletePhoto = { photo: PhotoItem ->
                                            MediaStorage.deletePhoto(this, photo.fileName)
                                            updateMoments(
                                                moments.map { m ->
                                                    if (m.id == moment.id) {
                                                        m.copy(photos = m.photos.filterNot { it.id == photo.id })
                                                    } else m
                                                }
                                            )
                                        },
                                        onAddNote = { text ->
                                            val note = JournalNote(text = text)
                                            updateMoments(
                                                moments.map { m ->
                                                    if (m.id == moment.id) {
                                                        m.copy(journal = listOf(note) + m.journal)
                                                    } else m
                                                }
                                            )
                                            showToast("Note saved")
                                        },
                                        onDeleteNote = { noteId ->
                                            updateMoments(
                                                moments.map { m ->
                                                    if (m.id == moment.id) {
                                                        m.copy(journal = m.journal.filterNot { it.id == noteId })
                                                    } else m
                                                }
                                            )
                                        },
                                        onDelete = {
                                            moment.photos.forEach { MediaStorage.deletePhoto(this, it.fileName) }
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
                                        appLock = appLock,
                                        onBack = { currentScreen = Screen.Detail(moment.id) },
                                        onRequestPermissions = ::requestNotificationPermissions,
                                        onSendTest = { title, body, hideDetails ->
                                            val sent = ReminderScheduler.sendTestNotification(
                                                this,
                                                title,
                                                body,
                                                hideDetails
                                            )
                                            if (sent) {
                                                showToast("Test notification sent")
                                            } else {
                                                showToast("Allow notifications first")
                                                requestNotificationPermissions()
                                            }
                                        },
                                        onHideDetailsChange = { hide ->
                                            updateAppLock(appLock.copy(hideNotifDetails = hide))
                                        },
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
                                appLock = appLock,
                                canUseBiometric = canBio,
                                onThemeChange = {
                                    themeMode = it
                                    repo.saveTheme(it)
                                },
                                onToggleAppLock = { enable ->
                                    if (enable && !appLock.hasPin) {
                                        currentScreen = Screen.SetupPin(enableAfter = true)
                                    } else {
                                        updateAppLock(appLock.copy(enabled = enable))
                                    }
                                },
                                onToggleBiometric = { useBio ->
                                    updateAppLock(appLock.copy(useBiometric = useBio))
                                },
                                onToggleHideNotifDetails = { hide ->
                                    updateAppLock(appLock.copy(hideNotifDetails = hide))
                                },
                                onChangePin = {
                                    currentScreen = Screen.SetupPin(enableAfter = appLock.enabled)
                                },
                                onBack = { currentScreen = Screen.Home },
                                onCopyBackup = {
                                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "Since backup",
                                            repo.exportJson(moments, includePhotos = true)
                                        )
                                    )
                                    showToast("Backup copied")
                                },
                                onExportFile = {
                                    suppressNextRelock = true
                                    val today = DateMath.today()
                                    exportBackupLauncher.launch("since-backup-${today.toIso()}.json")
                                },
                                onImportFile = {
                                    suppressNextRelock = true
                                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onRestoreText = ::restoreBackup
                            )

                            is Screen.SetupPin -> LockScreen(
                                canUseBiometric = false,
                                hasPin = true,
                                title = "Set 4-digit PIN",
                                subtitle = "Choose a PIN to lock Since",
                                onVerifyPin = { pin ->
                                    val salt = AppLockManager.generateSalt()
                                    val hash = AppLockManager.hashPin(pin, salt)
                                    updateAppLock(
                                        appLock.copy(
                                            enabled = screen.enableAfter,
                                            pinSalt = salt,
                                            pinHash = hash,
                                            useBiometric = AppLockManager.canUseBiometric(this)
                                        )
                                    )
                                    currentScreen = Screen.Settings
                                    showToast("PIN saved")
                                    true
                                },
                                onRequestBiometric = {},
                                onCancel = { currentScreen = Screen.Settings }
                            )
                        }

                        SinceToast(message = toastMessage)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (suppressNextRelock) {
            suppressNextRelock = false
            return
        }
        if (appLock.enabled && !isChangingConfigurations) {
            isUnlocked = false
        }
    }

    private fun updateAppLock(next: AppLockConfig) {
        appLock = next
        repo.saveAppLock(next)
        ReminderScheduler.rescheduleAll(this, moments)
        SinceWidgetProvider.updateAll(this)
    }

    private fun updateMoments(next: List<Moment>) {
        moments = next
        repo.saveMoments(next)
        ReminderScheduler.rescheduleAll(this, next)
        SinceWidgetProvider.updateAll(this)
    }

    private fun restoreBackup(raw: String) {
        val result = repo.importJson(raw, moments)
        if (result == null) {
            showToast("That doesn\u2019t look like a backup")
            return
        }
        val (merged, count) = result
        appLock = repo.loadAppLock()
        updateMoments(merged)
        showToast("$count restored")
    }

    private fun shareMomentText(moment: Moment) {
        suppressNextRelock = true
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

    private fun shareMomentCard(moment: Moment, darkTheme: Boolean) {
        suppressNextRelock = true
        val uri = ShareCardGenerator.createCardUri(this, moment, darkTheme)
        if (uri == null) {
            showToast("Could not generate share card")
            return
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${moment.icon} ${moment.title}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(sendIntent, "Share card"))
    }

    private fun requestNotificationPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                suppressNextRelock = true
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
                    suppressNextRelock = true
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
