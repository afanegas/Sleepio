package app.nightwindow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.SleepStats
import java.time.LocalTime

/** A full screen above the tabs, with a title and a way back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                actions = { TextButton(onClick = onClose) { Text("Close") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** The instructions that make a sleep window work (S3 guideline, tables 7 and 8). */
@Composable
fun WindowRules() {
    InfoCard {
        Text("How to use your window", style = MaterialTheme.typography.titleLarge)
        Text("• Get up at the same time every day, also at weekends and after a bad night.")
        Text("• Go to bed only when you are sleepy, and not before your bedtime.")
        Text("• If you are awake for what feels like 15 minutes, get up and do something calm. Go back when you are sleepy.")
        Text("• Don't nap or lie down during the day.")
    }
}

@Composable
fun SleepinessWarning() {
    Text(
        "You may be sleepier and less alert, especially in the first weeks. " +
            "Don't drive or do anything dangerous while you are sleepy.",
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
fun InfoCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
        }
    }
}

@Composable
fun WindowTimes(bedTime: LocalTime, wakeTime: LocalTime, minutes: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Stat("Bed, not before", bedTime.display())
        Stat("Get up", wakeTime.display())
        Stat("Length", formatDuration(minutes.toDouble()))
    }
}

@Composable
fun StatsRow(stats: SleepStats) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Stat("Asleep", formatDuration(stats.asleep))
        Stat("In bed", formatDuration(stats.inBed))
        Stat("Efficiency", "${stats.efficiency}%")
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun TimeQuestion(
    question: String,
    value: LocalTime,
    onChange: (LocalTime) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(question, Modifier.weight(1f))
        OutlinedButton(onClick = { open = true }) { Text(value.display()) }
    }

    if (open) {
        TimeDialog(question, value, onPick = { onChange(it); open = false }, onDismiss = { open = false })
    }
}

/** The clock dial. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(question: String, initial: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(question, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(state) }
        },
        confirmButton = {
            TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(
    question: String,
    confirm: String,
    dismiss: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(question) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}
