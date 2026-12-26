package com.since.timetracker

import android.Manifest
import android.app.AlarmManager
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import com.since.timetracker.data.AppLockConfig
import com.since.timetracker.data.AppLockManager
import com.since.timetracker.data.AttemptLimiter
import com.since.timetracker.data.CounterDisplayMode
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.DisplayConfig
import com.since.timetracker.data.JournalNote
import com.since.timetracker.data.MediaStorage
import com.since.timetracker.data.Moment
import com.since.timetracker.data.MomentRepository
import com.since.timetracker.data.NotifConfig
import com.since.timetracker.data.PhotoItem
import com.since.timetracker.data.PrivacyConfig
import com.since.timetracker.data.Secrets
import com.since.timetracker.data.SecurityQuestions
import com.since.timetracker.data.SharedSettings
import com.since.timetracker.data.SortMode
import com.since.timetracker.data.ThemeMode
import com.since.timetracker.debug.DebugTools
import com.since.timetracker.lockscreen.LockScreenUpdater
import com.since.timetracker.notifications.ReminderScheduler
import com.since.timetracker.ui.DetailScreen
import com.since.timetracker.ui.FormScreen
import com.since.timetracker.ui.HomeScreen
import com.since.timetracker.ui.LockScreen
import com.since.timetracker.ui.NotificationScreen
import com.since.timetracker.ui.PinRecoveryScreen
import com.since.timetracker.ui.QuestionSetupScreen
import com.since.timetracker.ui.SettingsScreen
import com.since.timetracker.ui.ShareCardGenerator
import com.since.timetracker.ui.SinceBackground
import com.since.timetracker.ui.SinceToast
import com.since.timetracker.ui.theme.SinceTheme
import com.since.timetracker.update.AppUpdater
import com.since.timetracker.update.UpdatePane
import com.since.timetracker.widget.SinceWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface Screen {
    data object Home : Screen
    data class Detail(val id: String) : Screen
    data class Form(val editId: String?) : Screen
    data class Notifications(val id: String) : Screen
    data object Settings : Screen
    data class SetupPin(val enableAfter: Boolean) : Screen
    data class SetupQuestions(val afterPin: Boolean) : Screen

    /** Text form for the saved instance state; [decode] reverses it. */
    fun encode(): String = when (this) {
        Home -> "home"
        is Detail -> "detail:$id"
        is Form -> "form:${editId.orEmpty()}"
        is Notifications -> "notifications:$id"
        Settings -> "settings"
        is SetupPin -> "pin:$enableAfter"
        is SetupQuestions -> "questions:$afterPin"
    }

    companion object {
        fun decode(text: String?): Screen {
            val arg = text?.substringAfter(':', "").orEmpty()
            return when (text?.substringBefore(':')) {
                "detail" -> Detail(arg)
                "form" -> Form(arg.ifEmpty { null })
                "notifications" -> Notifications(arg)
                "settings" -> Settings
                "pin" -> SetupPin(arg.toBoolean())
                "questions" -> SetupQuestions(arg.toBoolean())
                else -> Home
            }
        }
    }
}

/**
 * Carries the unlocked state across rotation only. It is kept in memory rather than in the saved
 * instance state so the app always comes back locked after its process is killed.
 */
class LockSession : ViewModel() {
    var unlocked = false
    var unlockedStopAt: Long? = null
}

class MainActivity : FragmentActivity() {
    private lateinit var repo: MomentRepository
    private val lockSession: LockSession by viewModels()

    private var moments by mutableStateOf<List<Moment>>(emptyList())
    private var sortMode by mutableStateOf(SortMode.NEWEST)
    private var themeMode by mutableStateOf(ThemeMode.AUTO)
    private var counterMode by mutableStateOf(CounterDisplayMode.DAYS)
    private var appLock by mutableStateOf(AppLockConfig())
    private var lockNotification by mutableStateOf(false)
    private var privacy by mutableStateOf(PrivacyConfig())
    private var display by mutableStateOf(DisplayConfig())
    private var reminderDefaults by mutableStateOf(NotifConfig())
    private var recoveringPin by mutableStateOf(false)
    private val pinAttempts by lazy { AttemptLimiter(applicationContext, "pin") }
    private val recoveryAttempts by lazy { AttemptLimiter(applicationContext, "recovery") }
    private var isUnlocked by mutableStateOf(true)
    private var currentScreen by mutableStateOf<Screen>(Screen.Home)
    private var toastMessage by mutableStateOf<String?>(null)
    private var pendingPhotoMomentId: String? = null
    private var suppressNextRelock = false
    private var unlockedStopAt: Long? = null
    private var updateStatus by mutableStateOf<String?>(null)
    private var updateBusy by mutableStateOf(false)

    private val installPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (AppUpdater.canInstall(this)) startUpdate() else showToast("Updates need that permission")
    }

    private val deviceCredentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) startPinReset()
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        showToast(if (granted) "Notifications allowed" else "Permission denied")
        if (granted) {
            // Results arrive before onResume, which clears suppressNextRelock, so wait until after it
            window.decorView.post { maybeRequestExactAlarm() }
            ReminderScheduler.rescheduleAsync(this, moments)
            LockScreenUpdater.refresh(this)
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

    private val saveSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            contentResolver.openOutputStream(uri, "wt")?.use { it.write(sharedSettings().toJson().toByteArray()) }
            showToast("Settings saved")
        } catch (_: Exception) {
            showToast("Could not save settings")
        }
    }

    private val importSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val text = try {
            // Settings files are tiny, so don't read all of a large file picked by mistake
            contentResolver.openInputStream(uri)?.use { input ->
                val buffer = CharArray(MAX_SETTINGS_CHARS)
                val reader = input.bufferedReader()
                var length = 0
                while (length < buffer.size) {
                    val count = reader.read(buffer, length, buffer.size - length)
                    if (count < 0) break
                    length += count
                }
                String(buffer, 0, length)
            }
        } catch (_: Exception) {
            null
        }
        applySharedSettings(text?.let(SharedSettings::parse))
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
        DebugTools.init()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repo = MomentRepository(this)
        moments = repo.loadMoments()
        sortMode = repo.loadSort()
        themeMode = repo.loadTheme()
        counterMode = repo.loadCounterMode()
        appLock = repo.loadAppLock()
        lockNotification = repo.loadLockNotification()
        privacy = repo.loadPrivacy()
        display = repo.loadDisplay()
        reminderDefaults = repo.loadReminderDefaults()
        isUnlocked = !appLock.enabled || lockSession.unlocked
        unlockedStopAt = lockSession.unlockedStopAt
        lockSession.unlocked = false
        lockSession.unlockedStopAt = null
        currentScreen = Screen.decode(savedInstanceState?.getString(STATE_SCREEN))
        pendingPhotoMomentId = savedInstanceState?.getString(STATE_PHOTO_TARGET)
        if (repo.lastLoadIncomplete) {
            showToast("Some dates couldn\u2019t be read. A copy was kept")
        }

        ReminderScheduler.rescheduleAsync(this, moments)
        refreshWidgets()
        AppUpdater.schedule(this)
        AppUpdater.knownUpdate(this)?.let {
            updateStatus = "Version $it is available"
            if (savedInstanceState == null) showToast("Version $it is available in Settings")
        }
        if (savedInstanceState == null) handleUpdateIntent(intent)

        setContent {
            SinceTheme(mode = themeMode) {
                val systemDark = isSystemInDarkTheme()
                val isDarkEffective = when (themeMode) {
                    ThemeMode.AUTO -> systemDark
                    ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                }

                // The app theme can differ from the phone's, so set the system bar icons to match
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !isDarkEffective
                        isAppearanceLightNavigationBars = !isDarkEffective
                    }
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

                // Keeps unsaved text while the lock screen is showing
                val screenStates = rememberSaveableStateHolder()
                if (!isUnlocked && appLock.enabled && recoveringPin) {
                    SinceBackground {
                        PinRecoveryScreen(
                            questionIds = appLock.questions.map { it.questionId },
                            waitMillis = recoveryAttempts::waitMillis,
                            onSubmit = ::checkSecurityAnswers,
                            onUseDeviceLock = if (isDeviceSecure()) ::resetPinWithDeviceLock else null,
                            onBack = { recoveringPin = false }
                        )
                    }
                    SinceToast(message = toastMessage)
                } else if (!isUnlocked && appLock.enabled) {
                    LockScreen(
                        canUseBiometric = appLock.useBiometric && canBio,
                        hasPin = appLock.hasPin,
                        onSubmitPin = ::unlockWithPin,
                        waitMillis = pinAttempts::waitMillis,
                        onRequestBiometric = {
                            AppLockManager.showBiometricPrompt(
                                activity = this@MainActivity,
                                onSuccess = { isUnlocked = true },
                                onError = { showToast(it) }
                            )
                        },
                        onForgotPin = when {
                            !appLock.hasPin -> null
                            appLock.questions.isNotEmpty() -> ({ recoveringPin = true })
                            isDeviceSecure() -> ::resetPinWithDeviceLock
                            else -> null
                        }
                    )
                    SinceToast(message = toastMessage)
                } else {
                    SinceBackground {
                        screenStates.SaveableStateProvider("screens") {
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
                                            privacy = privacy,
                                            onTogglePrivate = {
                                                updateMoments(
                                                    moments.map {
                                                        if (it.id == moment.id) it.copy(isPrivate = !it.isPrivate) else it
                                                    }
                                                )
                                            },
                                            lockNotification = lockNotification,
                                            onToggleLockScreen = { toggleLockScreen(moment) },
                                            onLockNotificationChange = ::updateLockNotification,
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
                                                    description = description,
                                                    notif = reminderDefaults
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
                                            hiddenAsPrivate = moment.isPrivate && privacy.hideInNotifications,
                                            display = display,
                                            onSaveDefaults = {
                                                updateReminderDefaults(it)
                                                showToast("New dates will start with these settings")
                                            },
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
                                    lockScreenDates = moments.filter { it.lockScreen },
                                    lockNotification = lockNotification,
                                    onLockNotificationChange = ::updateLockNotification,
                                    onChangePin = {
                                        currentScreen = Screen.SetupPin(enableAfter = appLock.enabled)
                                    },
                                    onSecurityQuestions = { currentScreen = Screen.SetupQuestions(afterPin = false) },
                                    privacy = privacy,
                                    onPrivacyChange = ::updatePrivacy,
                                    display = display,
                                    onDisplayChange = ::updateDisplay,
                                    reminderDefaults = reminderDefaults,
                                    onSaveSettingsFile = {
                                        suppressNextRelock = true
                                        saveSettingsLauncher.launch(SETTINGS_FILE)
                                    },
                                    onShareSettings = ::shareSettings,
                                    onImportSettings = {
                                        suppressNextRelock = true
                                        importSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onBack = { currentScreen = Screen.Home },
                                    onCopyBackup = {
                                        // The clipboard holds about 1 MB, so photos only go in the file export
                                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        try {
                                            clipboard.setPrimaryClip(
                                                ClipData.newPlainText(
                                                    "Since backup",
                                                    repo.exportJson(moments, includePhotos = false)
                                                )
                                            )
                                            showToast(
                                                if (moments.any { it.photos.isNotEmpty() }) "Backup copied without photos"
                                                else "Backup copied"
                                            )
                                        } catch (_: RuntimeException) {
                                            showToast("Too large to copy. Download the file instead")
                                        }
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
                                    onRestoreText = ::restoreBackup,
                                    updates = { UpdatePane(updateStatus, updateBusy, ::startUpdate) },
                                    debugTools = { DebugTools.Pane(moments, ::updateMoments, ::showToast) }
                                )

                                is Screen.SetupPin -> {
                                    var firstPin by remember { mutableStateOf<String?>(null) }
                                    // key() clears the entered digits when moving between the two steps
                                    key(firstPin) {
                                        LockScreen(
                                            canUseBiometric = false,
                                            hasPin = true,
                                            title = if (firstPin == null) "Set 4-digit PIN" else "Confirm PIN",
                                            subtitle = if (firstPin == null) "Choose a PIN to lock Since"
                                            else "Enter the same PIN again",
                                            onSubmitPin = { pin ->
                                                when (firstPin) {
                                                    null -> firstPin = pin
                                                    pin -> {
                                                        val withPin = withContext(Dispatchers.Default) {
                                                            pinAttempts.clear()
                                                            recoveryAttempts.clear()
                                                            AppLockManager.withPin(appLock, pin)
                                                        }
                                                        updateAppLock(
                                                            withPin.copy(
                                                                enabled = screen.enableAfter,
                                                                // Changing a PIN keeps the existing biometric choice
                                                                useBiometric = if (appLock.hasPin) appLock.useBiometric else canBio
                                                            )
                                                        )
                                                        currentScreen = if (appLock.questions.isEmpty()) {
                                                            Screen.SetupQuestions(afterPin = true)
                                                        } else {
                                                            Screen.Settings
                                                        }
                                                        showToast("PIN saved")
                                                    }
                                                    else -> {
                                                        firstPin = null
                                                        showToast("PINs didn\u2019t match. Try again")
                                                    }
                                                }
                                                null
                                            },
                                            onRequestBiometric = {},
                                            onCancel = { currentScreen = Screen.Settings }
                                        )
                                    }
                                }

                                is Screen.SetupQuestions -> QuestionSetupScreen(
                                    skipLabel = if (screen.afterPin) "Skip for now" else null,
                                    onSave = { chosen ->
                                        val hashed = withContext(Dispatchers.Default) {
                                            chosen.map { (id, answer) -> SecurityQuestions.create(id, answer) }
                                        }
                                        updateAppLock(appLock.copy(questions = hashed))
                                        currentScreen = Screen.Settings
                                        showToast("Security questions saved")
                                    },
                                    onBack = { currentScreen = Screen.Settings }
                                )
                            }
                        }

                        SinceToast(message = toastMessage)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleUpdateIntent(intent)
    }

    private fun handleUpdateIntent(intent: Intent) {
        if (AppUpdater.supported && intent.getBooleanExtra(AppUpdater.EXTRA_START_UPDATE, false)) {
            startUpdate()
        }
    }

    /** Checks for an update and, if there is one, downloads it and hands it to Android to install. */
    private fun startUpdate() {
        if (updateBusy) return
        updateBusy = true
        updateStatus = "Checking for updates\u2026"
        lifecycleScope.launch {
            try {
                val release = withContext(Dispatchers.IO) { AppUpdater.findUpdate(applicationContext) }
                if (release == null) {
                    updateStatus = "You have the latest version"
                } else if (!AppUpdater.canInstall(this@MainActivity)) {
                    updateStatus = "Version ${release.version} is available"
                    requestInstallPermission()
                } else {
                    updateStatus = "Downloading ${release.version}\u2026"
                    showToast("Downloading ${release.version}")
                    withContext(Dispatchers.IO) {
                        AppUpdater.install(applicationContext, AppUpdater.download(applicationContext, release))
                    }
                    updateStatus = "Version ${release.version} is ready to install"
                }
            } catch (_: IOException) {
                updateStatus = "Update failed. Check your connection and try again"
                showToast("Update failed")
            } finally {
                updateBusy = false
            }
        }
    }

    private fun requestInstallPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            suppressNextRelock = true
            installPermissionLauncher.launch(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
            )
        } catch (_: ActivityNotFoundException) {
            suppressNextRelock = false
            showToast("Allow installs for Since in Android settings")
        }
    }

    override fun onStart() {
        super.onStart()
        val stoppedAt = unlockedStopAt
        unlockedStopAt = null
        if (stoppedAt != null && appLock.enabled &&
            SystemClock.elapsedRealtime() - stoppedAt > RELOCK_GRACE_MS
        ) {
            isUnlocked = false
        }
    }

    override fun onResume() {
        super.onResume()
        // Dialogs such as permission prompts only pause the app, so onStop never used this up
        suppressNextRelock = false
    }

    override fun onStop() {
        super.onStop()
        if (suppressNextRelock) {
            suppressNextRelock = false
            unlockedStopAt = SystemClock.elapsedRealtime()
            return
        }
        if (appLock.enabled && !isChangingConfigurations) {
            isUnlocked = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SCREEN, currentScreen.encode())
        outState.putString(STATE_PHOTO_TARGET, pendingPhotoMomentId)
    }

    override fun onDestroy() {
        if (isChangingConfigurations) {
            lockSession.unlocked = isUnlocked
            lockSession.unlockedStopAt = unlockedStopAt
        }
        super.onDestroy()
    }

    private fun isDeviceSecure(): Boolean =
        (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure

    /** Opens the app at the step where a new PIN is chosen, after the owner proved who they are. */
    private fun startPinReset() {
        recoveringPin = false
        isUnlocked = true
        currentScreen = Screen.SetupPin(enableAfter = true)
    }

    private suspend fun unlockWithPin(pin: String): String? {
        if (pinAttempts.waitMillis() > 0L) return "Too many attempts"
        val config = appLock
        val upgraded = withContext(Dispatchers.Default) {
            pinAttempts.register()
            if (!AppLockManager.verifyPin(pin, config)) return@withContext null
            pinAttempts.clear()
            if (Secrets.isCurrent(config.pinHash)) config else AppLockManager.withPin(config, pin)
        } ?: return "Wrong PIN"
        if (upgraded != config) {
            appLock = upgraded
            repo.saveAppLock(upgraded)
        }
        isUnlocked = true
        return null
    }

    private suspend fun checkSecurityAnswers(answers: List<String>): String? {
        if (recoveryAttempts.waitMillis() > 0L) return "Too many attempts"
        val stored = appLock.questions
        val correct = withContext(Dispatchers.Default) {
            recoveryAttempts.register()
            SecurityQuestions.verify(stored, answers).also { if (it) recoveryAttempts.clear() }
        }
        if (!correct) return "Those answers don\u2019t match"
        startPinReset()
        return null
    }

    private fun sharedSettings() = SharedSettings(themeMode, sortMode, reminderDefaults)

    private fun applySharedSettings(settings: SharedSettings?) {
        if (settings == null) {
            showToast("That doesn\u2019t look like a settings file")
            return
        }
        settings.theme?.let {
            themeMode = it
            repo.saveTheme(it)
        }
        settings.sort?.let {
            sortMode = it
            repo.saveSort(it)
        }
        settings.reminders?.let(::updateReminderDefaults)
        showToast("Settings imported")
    }

    private fun shareSettings() {
        try {
            val file = File(cacheDir, "share").apply { mkdirs() }.resolve(SETTINGS_FILE)
            file.writeText(sharedSettings().toJson())
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(null, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            suppressNextRelock = true
            startActivity(Intent.createChooser(sendIntent, "Share settings"))
        } catch (_: IOException) {
            showToast("Could not share settings")
        }
    }

    private fun updateReminderDefaults(config: NotifConfig) {
        reminderDefaults = config.asDefaults()
        repo.saveReminderDefaults(reminderDefaults)
    }

    private fun updatePrivacy(next: PrivacyConfig) {
        privacy = next
        repo.savePrivacy(next)
        ReminderScheduler.rescheduleAsync(this, moments)
        refreshWidgets()
    }

    private fun updateDisplay(next: DisplayConfig) {
        display = next
        repo.saveDisplay(next)
        ReminderScheduler.rescheduleAsync(this, moments)
        LockScreenUpdater.refresh(this)
    }

    private fun resetPinWithDeviceLock() {
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        @Suppress("DEPRECATION")
        val intent = keyguard.createConfirmDeviceCredentialIntent(
            "Reset Since PIN",
            "Confirm your phone\u2019s screen lock to choose a new PIN"
        ) ?: return
        deviceCredentialLauncher.launch(intent)
    }

    private fun updateAppLock(next: AppLockConfig) {
        appLock = next
        repo.saveAppLock(next)
        ReminderScheduler.rescheduleAsync(this, moments)
        refreshWidgets()
    }

    private fun updateMoments(next: List<Moment>) {
        // Pins, notes and photos don't affect reminders, so leave the alarms alone for those
        val remindersChanged = next.map(::reminderInputs) != moments.map(::reminderInputs)
        moments = next
        repo.saveMoments(next)
        if (remindersChanged) ReminderScheduler.rescheduleAsync(this, next)
        refreshWidgets()
    }

    private fun refreshWidgets() {
        SinceWidgetProvider.updateAll(this)
        LockScreenUpdater.refresh(this)
    }

    private fun toggleLockScreen(moment: Moment) {
        val max = LockScreenUpdater.MAX_DATES
        if (!moment.lockScreen && moments.count { it.lockScreen } >= max) {
            showToast("Only $max dates fit. Turn another one off first")
            return
        }
        updateMoments(
            moments.map { if (it.id == moment.id) it.copy(lockScreen = !it.lockScreen) else it }
        )
    }

    private fun updateLockNotification(enabled: Boolean) {
        lockNotification = enabled
        repo.saveLockNotification(enabled)
        LockScreenUpdater.refresh(this)
        if (enabled) requestNotificationPermissions()
    }

    private fun reminderInputs(m: Moment) = listOf(m.id, m.title, m.icon, m.date, m.notif, m.isPrivate)

    private fun restoreBackup(raw: String) {
        val result = repo.importJson(raw, moments)
        if (result == null) {
            showToast("That doesn\u2019t look like a backup")
            return
        }
        val (merged, count) = result
        updateAppLock(repo.loadAppLock())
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
        val uri = ShareCardGenerator.createCardUri(this, moment, darkTheme)
        if (uri == null) {
            showToast("Could not generate share card")
            return
        }
        suppressNextRelock = true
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
        ReminderScheduler.rescheduleAsync(this, moments)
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
                    suppressNextRelock = false
                }
            }
        }
    }

    private fun showToast(message: String) {
        toastMessage = message
    }

    private companion object {
        /** How long the app may stay unlocked while a picker or share sheet it opened is in front. */
        const val RELOCK_GRACE_MS = 2 * 60 * 1000L
        const val SETTINGS_FILE = "since-settings.json"
        const val MAX_SETTINGS_CHARS = 64 * 1024
        const val STATE_SCREEN = "screen"
        const val STATE_PHOTO_TARGET = "photo_target"
    }
}
