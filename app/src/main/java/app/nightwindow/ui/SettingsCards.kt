package app.nightwindow.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.nightwindow.DiaryViewModel
import app.nightwindow.domain.BEDTIME_LEAD_MINUTES
import app.nightwindow.domain.ReminderSettings
import app.nightwindow.domain.Stage
import java.time.LocalTime

@Composable
fun RemindersCard(settings: ReminderSettings, window: Stage.InWindow?, onChange: (ReminderSettings) -> Unit) {
    val context = LocalContext.current
    val askPermission = rememberLauncherForActivityResult(RequestPermission()) {}
    fun change(new: ReminderSettings, turnedOn: Boolean) {
        onChange(new)
        if (turnedOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    InfoCard {
        Text("Reminders", style = MaterialTheme.typography.titleLarge)
        SwitchRow("Morning: fill in the diary", settings.morningTime != null) { on ->
            val time = if (on) window?.wakeTime?.plusMinutes(30) ?: LocalTime.of(8, 0) else null
            change(settings.copy(morningTime = time), turnedOn = on)
        }
        settings.morningTime?.let { time ->
            TimeQuestion("Time, if the diary is still empty", time, time) { onChange(settings.copy(morningTime = it)) }
        }
        if (window != null) {
            SwitchRow("Evening: $BEDTIME_LEAD_MINUTES minutes before your bedtime", settings.bedtime) { on ->
                change(settings.copy(bedtime = on), turnedOn = on)
            }
        } else {
            Text("A bedtime reminder is available once you have a sleep window.", style = MaterialTheme.typography.bodySmall)
        }
        if ((settings.morningTime != null || settings.bedtime) && !notificationsAllowed()) {
            Text("Notifications are blocked for Nightwindow, so no reminder can appear.", color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { context.openNotificationSettings() }, modifier = Modifier.fillMaxWidth()) {
                Text("Open phone settings")
            }
        }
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
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 16.dp))
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
fun BackupCard(viewModel: DiaryViewModel) {
    val resolver = LocalContext.current.contentResolver
    val save = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.saveBackup { resolver.openOutputStream(uri, "wt") }
    }
    // Some file apps don't recognise JSON files, so every file can be picked and is checked afterwards.
    val open = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) viewModel.readBackup { resolver.openInputStream(uri) }
    }

    InfoCard {
        Text("Backup", style = MaterialTheme.typography.titleLarge)
        Text("Your diary exists only on this phone. Save a copy from time to time, for example to your cloud storage.")
        if (viewModel.diary.nights.isNotEmpty()) {
            OutlinedButton(
                onClick = { save.launch("nightwindow-${viewModel.today}.json") },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save backup") }
        }
        OutlinedButton(onClick = { open.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text("Restore backup")
        }
        viewModel.backupMessage?.let { Text(it) }
    }

    viewModel.pendingRestore?.let { backup ->
        ConfirmDialog(
            question = "Replace your diary (${countNights(viewModel.diary.nights.size)}) " +
                "with this backup (${countNights(backup.nights.size)})? The current diary will be lost.",
            confirm = "Replace",
            dismiss = "Cancel",
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::cancelRestore,
        )
    }
}

private fun countNights(count: Int) = if (count == 1) "1 night" else "$count nights"
