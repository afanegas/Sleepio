package app.nightwindow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nightwindow.DiaryViewModel
import app.nightwindow.domain.Review
import app.nightwindow.domain.Stage

@Composable
fun SettingsScreen(
    viewModel: DiaryViewModel,
    window: Stage.InWindow?,
    onSafetyCheck: () -> Unit,
) {
    val safeToStart = viewModel.diary.program.safeToStart
    var confirmStop by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        if (window != null) {
            InfoCard {
                Text("Sleep window", style = MaterialTheme.typography.titleLarge)
                WindowTimes(window.bedTime, window.wakeTime, window.minutes)
                TimeQuestion("Wake time", window.wakeTime, window.wakeTime, viewModel::setWakeTime)
                Text("Your bedtime moves with it. The length stays the same.", style = MaterialTheme.typography.bodySmall)
                if (window.review is Review.Finished) {
                    OutlinedButton(onClick = { viewModel.decideWindow(window.minutes) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Start weekly reviews again")
                    }
                }
                OutlinedButton(onClick = { confirmStop = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Stop the sleep window")
                }
            }
        }

        RemindersCard(viewModel.diary.reminders, window, viewModel::setReminders)
        BackupCard(viewModel)

        if (window != null) {
            WindowRules()
            SleepinessWarning()
        }

        InfoCard {
            Text("Safety check", style = MaterialTheme.typography.titleLarge)
            Text(
                when (safeToStart) {
                    null -> "Not answered yet."
                    true -> "You answered that none of the conditions apply. If that changes, please repeat it."
                    false -> "You answered that at least one condition applies, so there is no sleep window."
                },
            )
            OutlinedButton(onClick = onSafetyCheck, modifier = Modifier.fillMaxWidth()) {
                Text(if (safeToStart == null) "Start" else "Repeat")
            }
        }

        InfoCard {
            Text("About", style = MaterialTheme.typography.titleLarge)
            Text("Nightwindow is a personal project, not a medical device. It doesn't replace medical advice.")
            Text("The method follows the German S3 guideline on insomnia in adults (2025) and Spielman et al., Sleep Restriction Therapy (2011).")
            Text("Your diary stays on this phone unless you save a backup. Uninstalling the app deletes it.")
        }
    }

    if (confirmStop) {
        ConfirmDialog(
            question = "Stop the sleep window? Your diary stays, and you can start a new window later.",
            confirm = "Stop",
            dismiss = "Keep it",
            onConfirm = { confirmStop = false; viewModel.stopWindow() },
            onDismiss = { confirmStop = false },
        )
    }
}
