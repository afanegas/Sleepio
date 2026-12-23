package app.nightwindow.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.nightwindow.DiaryViewModel
import app.nightwindow.R
import app.nightwindow.domain.BASELINE_NIGHTS
import app.nightwindow.domain.BEDTIME_LEAD_MINUTES
import app.nightwindow.domain.ReminderSettings
import app.nightwindow.domain.Review
import app.nightwindow.domain.Stage
import app.nightwindow.domain.bedTimeFor
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Pages that open from the list of settings. */
enum class SettingsPage { WINDOW, SAFETY, ABOUT }

@Composable
fun SettingsScreen(
    viewModel: DiaryViewModel,
    stage: Stage,
    page: SettingsPage?,
    onOpen: (SettingsPage?) -> Unit,
    onOpenDetail: (Detail) -> Unit,
) {
    val window = stage as? Stage.InWindow
    val safeToStart = viewModel.diary.program.safeToStart
    var changingWakeTime by rememberSaveable { mutableStateOf(false) }
    val back = { onOpen(null) }
    BackHandler(enabled = page != null, onBack = back)

    // Every page starts at the top.
    key(page) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            when {
                page == SettingsPage.WINDOW && window != null -> WindowPage(
                    window = window,
                    onChangeWakeTime = { changingWakeTime = true },
                    onRestartReviews = { viewModel.decideWindow(window.minutes) },
                    onStop = { viewModel.stopWindow(); back() },
                    onBack = back,
                )
                page == SettingsPage.SAFETY -> SafetyPage(
                    safeToStart,
                    onSafetyCheck = { onOpenDetail(Detail.SAFETY_CHECK) },
                    onBack = back,
                )
                page == SettingsPage.ABOUT -> AboutPage(back)
                else -> {
                    Text("Settings", style = MaterialTheme.typography.headlineMedium)
                    WindowGroup(stage, onChangeWakeTime = { changingWakeTime = true }, onOpen = { onOpen(SettingsPage.WINDOW) })
                    RemindersGroup(viewModel.diary.reminders, window, viewModel::setReminders)
                    BackupGroup(viewModel)
                    SettingsGroup("Health and app") {
                        SettingsRow(
                            R.drawable.ic_help,
                            "How Nightwindow works",
                            "Read the introduction again",
                            first = true,
                            onClick = { onOpenDetail(Detail.INTRO) },
                        ) { Chevron() }
                        SettingsRow(
                            R.drawable.ic_shield,
                            "Safety check",
                            when (safeToStart) {
                                null -> "Not answered yet"
                                true -> "Done, no conditions apply"
                                false -> "At least one condition applies"
                            },
                            onClick = { onOpen(SettingsPage.SAFETY) },
                        ) { Chevron() }
                        SettingsRow(
                            R.drawable.ic_info,
                            "About Nightwindow",
                            "Version, updates, sources",
                            last = true,
                            onClick = { onOpen(SettingsPage.ABOUT) },
                        ) { Chevron() }
                    }
                }
            }
        }
    }

    if (changingWakeTime && window != null) {
        TimeStepsDialog(
            title = "Wake time",
            initial = window.wakeTime,
            note = { wakeTime ->
                val length = "The length stays ${formatDuration(window.minutes.toDouble())}."
                if (wakeTime == window.wakeTime) {
                    "Your bedtime is ${window.bedTime.display()}. It moves with the wake time."
                } else {
                    "Your bedtime moves from ${window.bedTime.display()} to " +
                        "${bedTimeFor(wakeTime, window.minutes).display()}. $length"
                }
            },
            onSave = { viewModel.setWakeTime(it); changingWakeTime = false },
            onDismiss = { changingWakeTime = false },
        )
    }
}

@Composable
private fun WindowGroup(stage: Stage, onChangeWakeTime: () -> Unit, onOpen: () -> Unit) {
    SettingsGroup("Sleep window") {
        if (stage is Stage.InWindow) {
            SettingsRow(
                R.drawable.ic_sun,
                "Wake time",
                "Bedtime ${stage.bedTime.display()}",
                first = true,
                onClick = onChangeWakeTime,
            ) { Text(stage.wakeTime.display(), style = MaterialTheme.typography.titleLarge) }
            val review = when (val review = stage.review) {
                is Review.NotYet -> "next review ${review.due.displayShort()}"
                is Review.Finished -> "no more reviews"
                else -> "review due"
            }
            SettingsRow(
                R.drawable.ic_today,
                "Your window",
                "${formatDuration(stage.minutes.toDouble())}, $review",
                last = true,
                onClick = onOpen,
            ) { Chevron() }
        } else {
            SettingsRow(
                R.drawable.ic_today,
                "No sleep window",
                when (stage) {
                    is Stage.Baseline -> "${stage.recorded} of $BASELINE_NIGHTS nights recorded"
                    Stage.SafetyCheckDue -> "The safety check comes next"
                    is Stage.FirstWindowReady -> "Your first window is ready in Today"
                    is Stage.NoWindowNeeded -> "Not needed at the moment"
                    else -> "Because of the safety check"
                },
                first = true,
                last = true,
            )
        }
    }
}

@Composable
private fun RemindersGroup(settings: ReminderSettings, window: Stage.InWindow?, onChange: (ReminderSettings) -> Unit) {
    val context = LocalContext.current
    val askPermission = rememberLauncherForActivityResult(RequestPermission()) {}
    var choosingTime by rememberSaveable { mutableStateOf(false) }
    val morningTime = settings.morningTime
    val suggestedTime = morningTime ?: window?.wakeTime?.plusMinutes(30) ?: LocalTime.of(8, 0)

    fun change(new: ReminderSettings, turnedOn: Boolean) {
        onChange(new)
        if (turnedOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    SettingsGroup("Reminders") {
        // Two targets: the row changes the time, the switch turns the reminder on and off.
        SettingsRow(
            R.drawable.ic_edit,
            "Fill in the diary",
            if (morningTime == null) "Off" else "At ${morningTime.display()}, if it is still empty",
            first = true,
            onClick = { choosingTime = true },
        ) {
            VerticalDivider(Modifier.height(48.dp))
            Switch(
                checked = morningTime != null,
                onCheckedChange = { on -> change(settings.copy(morningTime = suggestedTime.takeIf { on }), turnedOn = on) },
                modifier = Modifier.semantics { contentDescription = "Fill in the diary" },
            )
        }
        if (window != null) {
            val time = window.bedTime.minusMinutes(BEDTIME_LEAD_MINUTES).display()
            SettingsRow(
                R.drawable.ic_bell,
                "Time to wind down",
                if (settings.bedtime) "At $time, $BEDTIME_LEAD_MINUTES min before bed" else "Off",
                Modifier.toggleable(settings.bedtime, role = Role.Switch) { on ->
                    change(settings.copy(bedtime = on), turnedOn = on)
                },
                last = true,
            ) { Switch(settings.bedtime, onCheckedChange = null) }
        } else {
            SettingsRow(R.drawable.ic_bell, "Time to wind down", "Available once you have a window", last = true)
        }
        if ((morningTime != null || settings.bedtime) && !notificationsAllowed()) {
            Text(
                "Notifications are blocked for Nightwindow, so no reminder can appear.",
                Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                color = MaterialTheme.colorScheme.error,
            )
            OutlinedButton(onClick = { context.openNotificationSettings() }, modifier = Modifier.fillMaxWidth()) {
                Text("Open phone settings")
            }
        }
    }

    if (choosingTime) {
        TimeStepsDialog(
            title = "Diary reminder",
            initial = suggestedTime,
            note = { "Only appears if the diary is still empty." },
            onSave = { change(settings.copy(morningTime = it), turnedOn = morningTime == null); choosingTime = false },
            onDismiss = { choosingTime = false },
        )
    }
}

/** Checked again whenever the app comes back, for example from the phone's settings. */
@Composable
private fun notificationsAllowed(): Boolean {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val manager = LocalContext.current.getSystemService(NotificationManager::class.java)
    return state.let { manager.areNotificationsEnabled() }
}

private fun Context.openNotificationSettings() = startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)

@Composable
private fun BackupGroup(viewModel: DiaryViewModel) {
    val resolver = LocalContext.current.contentResolver
    val save = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.saveBackup { resolver.openOutputStream(uri, "wt") }
    }
    // Some file apps don't recognise JSON files, so every file can be picked and is checked afterwards.
    val open = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) viewModel.readBackup { resolver.openInputStream(uri) }
    }
    val diary = viewModel.diary

    SettingsGroup("Your diary") {
        SettingsRow(
            R.drawable.ic_save,
            "Save a backup",
            when {
                diary.nights.isEmpty() -> "Nothing to save yet"
                diary.lastBackup == null -> "Keep a copy outside this phone"
                else -> "Last saved ${daysAgo(diary.lastBackup, viewModel.today)}"
            },
            first = true,
            onClick = { save.launch("nightwindow-${viewModel.today}.json") }.takeIf { diary.nights.isNotEmpty() },
        )
        SettingsRow(
            R.drawable.ic_restore,
            "Restore a backup",
            "Replaces the diary on this phone",
            last = true,
            onClick = { open.launch(arrayOf("*/*")) },
        )
        viewModel.backupMessage?.let { Text(it, Modifier.padding(horizontal = 4.dp, vertical = 5.dp)) }
    }

    viewModel.pendingRestore?.let { backup ->
        ConfirmDialog(
            question = "Replace your diary (${nightCount(diary.nights.size)}) " +
                "with this backup (${nightCount(backup.nights.size)})? The current diary will be lost.",
            confirm = "Replace",
            dismiss = "Cancel",
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::cancelRestore,
        )
    }
}

private fun daysAgo(date: LocalDate, today: LocalDate): String = when (val days = ChronoUnit.DAYS.between(date, today)) {
    0L -> "today"
    1L -> "yesterday"
    else -> "${date.displayShort()}, $days days ago"
}
