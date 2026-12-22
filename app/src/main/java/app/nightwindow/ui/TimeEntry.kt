package app.nightwindow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlin.math.abs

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

/** A large time that opens the clock dial. */
@Composable
fun TimeButton(question: String, time: LocalTime, style: TextStyle, onChange: (LocalTime) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(
        onClick = { open = true },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.semantics { role = Role.Button },
    ) {
        Text(time.display(), Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = style)
    }
    if (open) {
        TimeDialog(question, time, onPick = { onChange(it); open = false }, onDismiss = { open = false })
    }
}

/** Buttons for small corrections. */
@Composable
fun TimeSteps(name: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(-15, -5, 5, 15).forEach { minutes ->
            val direction = if (minutes < 0) "earlier" else "later"
            ChoiceSurface(
                selected = null,
                onClick = { onChange(time.plusMinutes(minutes.toLong())) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "$name: ${abs(minutes)} minutes $direction" },
            ) {
                Text(if (minutes < 0) "−${-minutes}" else "+$minutes", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** A time that can be adjusted in steps or entered freely. The [note] explains what it changes. */
@Composable
fun TimeStepsDialog(
    title: String,
    initial: LocalTime,
    note: (LocalTime) -> String,
    onSave: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    var time by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        // Not the default colour, so that the buttons and the clock face stand out.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(title) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TimeButton(title, time, MaterialTheme.typography.displayLarge) { time = it }
                Text("Tap the time to enter your own.", style = MaterialTheme.typography.bodySmall)
                TimeSteps(title, time) { time = it }
                Text(note(time), Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(time) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The clock dial, or two fields for typing the time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(question: String, initial: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    var typing by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(question, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (typing) TimeInput(state) else TimePicker(state)
                TextButton(onClick = { typing = !typing }) {
                    Text(if (typing) "Use the clock" else "Type the time")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
