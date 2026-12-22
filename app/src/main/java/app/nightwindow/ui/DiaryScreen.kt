package app.nightwindow.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.Night
import app.nightwindow.domain.NightError
import app.nightwindow.domain.Sleep
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.findError
import java.time.LocalDate
import java.time.LocalTime

private enum class Dialog { DISCARD, DELETE }

/** The form for one night. [previous] only provides starting points for the time pickers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(
    date: LocalDate,
    existing: Night?,
    previous: Night?,
    onSave: (Night) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    var bedTime by rememberSaveable { mutableStateOf(existing?.bedTime) }
    var sleepless by rememberSaveable { mutableStateOf(existing != null && existing.sleep == null) }
    var fellAsleep by rememberSaveable { mutableStateOf(existing?.sleep?.fellAsleep) }
    var awakeMinutes by rememberSaveable { mutableStateOf(existing?.sleep?.awakeMinutes?.toString() ?: "") }
    var finalWake by rememberSaveable { mutableStateOf(existing?.sleep?.finalWake) }
    var upTime by rememberSaveable { mutableStateOf(existing?.upTime) }
    var quality by rememberSaveable { mutableStateOf(existing?.quality) }
    var napMinutes by rememberSaveable { mutableStateOf(existing?.napMinutes?.toString() ?: "") }
    var sleepiness by rememberSaveable { mutableStateOf(existing?.sleepiness) }
    var changed by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<Dialog?>(null) }

    /** The entry as typed so far, or null while an answer is missing. */
    fun currentNight(): Night? {
        val sleep = if (sleepless) {
            null
        } else {
            Sleep(
                fellAsleep = fellAsleep ?: return null,
                finalWake = finalWake ?: return null,
                awakeMinutes = awakeMinutes.toIntOrNull() ?: return null,
            )
        }
        return Night(
            date = date,
            bedTime = bedTime ?: return null,
            sleep = sleep,
            upTime = upTime ?: return null,
            quality = quality ?: return null,
            napMinutes = napMinutes.toIntOrNull() ?: return null,
            sleepiness = sleepiness ?: return null,
        )
    }

    val night = currentNight()
    val error = night?.findError()
    val leave = { if (changed) dialog = Dialog.DISCARD else onClose() }

    BackHandler(onBack = leave)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Night to ${date.display()}") },
                actions = { TextButton(onClick = leave) { Text("Cancel") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("The night", style = MaterialTheme.typography.titleLarge)
            TimeQuestion("When did you go to bed?", bedTime, previous?.bedTime ?: LocalTime.of(23, 0)) {
                bedTime = it
                changed = true
            }
            SleeplessQuestion(sleepless) {
                sleepless = it
                changed = true
            }
            if (!sleepless) {
                TimeQuestion(
                    "When did you fall asleep, roughly?",
                    fellAsleep,
                    bedTime ?: previous?.sleep?.fellAsleep ?: LocalTime.of(23, 30),
                ) {
                    fellAsleep = it
                    changed = true
                }
                MinutesQuestion("How many minutes were you awake during the night, in total?", awakeMinutes) {
                    awakeMinutes = it
                    changed = true
                }
                TimeQuestion(
                    "When did you wake up for the last time?",
                    finalWake,
                    previous?.sleep?.finalWake ?: LocalTime.of(7, 0),
                ) {
                    finalWake = it
                    changed = true
                }
            }
            TimeQuestion(
                "When did you get up?",
                upTime,
                (if (sleepless) null else finalWake) ?: previous?.upTime ?: LocalTime.of(7, 0),
            ) {
                upTime = it
                changed = true
            }
            QualityQuestion(quality) {
                quality = it
                changed = true
            }

            Text("The day before", style = MaterialTheme.typography.titleLarge)
            MinutesQuestion("How many minutes did you nap? Enter 0 for none.", napMinutes) {
                napMinutes = it
                changed = true
            }
            SleepinessQuestion(sleepiness) {
                sleepiness = it
                changed = true
            }

            if (error != null) {
                Text(error.message(), color = MaterialTheme.colorScheme.error)
            } else if (night == null) {
                Text("Answer all questions to save.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = { night?.let(onSave) },
                enabled = night != null && error == null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save")
            }
            if (existing != null) {
                TextButton(onClick = { dialog = Dialog.DELETE }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete this night", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    when (dialog) {
        Dialog.DISCARD -> ConfirmDialog(
            question = "Leave without saving?",
            confirm = "Discard",
            dismiss = "Keep editing",
            onConfirm = onClose,
            onDismiss = { dialog = null },
        )
        Dialog.DELETE -> ConfirmDialog(
            question = "Delete this night? This cannot be undone.",
            confirm = "Delete",
            dismiss = "Keep",
            onConfirm = onDelete,
            onDismiss = { dialog = null },
        )
        null -> {}
    }
}

private fun NightError.message() = when (this) {
    NightError.TIMES_OUT_OF_ORDER ->
        "These times don't fit together. The order should be: to bed, asleep, awake, up."
    NightError.TOO_LONG_IN_BED ->
        "That would be more than 16 hours in bed. Please check when you went to bed and got up."
    NightError.AWAKE_LONGER_THAN_SLEEP ->
        "The minutes awake are longer than the time between falling asleep and waking up."
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeQuestion(
    question: String,
    value: LocalTime?,
    startAt: LocalTime,
    onChange: (LocalTime) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(question, Modifier.weight(1f))
        OutlinedButton(onClick = { open = true }) { Text(value?.display() ?: "Set time") }
    }

    if (open) {
        val initial = value ?: startAt
        val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(question, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(state) }
            },
            confirmButton = {
                TextButton(onClick = {
                    onChange(LocalTime.of(state.hour, state.minute))
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SleeplessQuestion(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
        Text("I didn't sleep at all")
    }
}

@Composable
private fun MinutesQuestion(question: String, value: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(question)
        OutlinedTextField(
            value = value,
            onValueChange = { text -> onChange(text.filter { it in '0'..'9' }.take(3)) },
            label = { Text("Minutes") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun QualityQuestion(value: Int?, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("How good was your sleep? 1 is very bad, 5 is very good.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { rating ->
                FilterChip(
                    selected = value == rating,
                    onClick = { onChange(rating) },
                    label = { Text("$rating") },
                )
            }
        }
    }
}

@Composable
private fun SleepinessQuestion(value: Sleepiness?, onChange: (Sleepiness) -> Unit) {
    Column(Modifier.selectableGroup()) {
        Text("How sleepy were you?", Modifier.padding(bottom = 4.dp))
        Sleepiness.entries.forEach { option ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(value == option, role = Role.RadioButton, onClick = { onChange(option) })
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(value == option, onClick = null, modifier = Modifier.padding(end = 12.dp))
                Text(option.label())
            }
        }
    }
}

private fun Sleepiness.label() = when (this) {
    Sleepiness.NONE -> "Not sleepy"
    Sleepiness.SLIGHT -> "A little sleepy"
    Sleepiness.STRONG -> "Very sleepy"
    Sleepiness.DANGEROUS -> "I nodded off, or nearly did, without wanting to"
}

@Composable
private fun ConfirmDialog(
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
