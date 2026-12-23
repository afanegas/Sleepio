package app.nightwindow.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.nightwindow.R
import app.nightwindow.domain.Night
import app.nightwindow.domain.NightDraft
import app.nightwindow.domain.NightError
import app.nightwindow.domain.toDraft

/** The questions in order, then a summary where every answer can be changed. */
enum class DiaryStep { BED, FALLING_ASLEEP, AWAKE, MORNING, FEELING, SUMMARY }

private enum class Dialog { DISCARD, DELETE }

/** Asks about one night, step by step. A night that is already in the diary opens with the summary. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(
    empty: NightDraft,
    existing: Night?,
    onSave: (Night) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val initial = existing?.toDraft() ?: empty
    var draft by rememberSaveable { mutableStateOf(initial) }
    var step by rememberSaveable { mutableStateOf(if (existing == null) DiaryStep.BED else DiaryStep.SUMMARY) }
    /** The answers before a correction from the summary, or null if nothing is being corrected. */
    var beforeCorrection by rememberSaveable { mutableStateOf<NightDraft?>(null) }
    val correcting = beforeCorrection != null
    var dialog by rememberSaveable { mutableStateOf<Dialog?>(null) }

    val error = draft.findError()
    val night = draft.toNight()
    val firstStep = if (existing == null) DiaryStep.BED else DiaryStep.SUMMARY

    fun showSummary() {
        step = DiaryStep.SUMMARY
        beforeCorrection = null
    }

    fun next() {
        when {
            step == DiaryStep.SUMMARY -> night?.let(onSave)
            // After "I didn't sleep at all" was taken back, this answer is still missing.
            correcting && step == DiaryStep.FALLING_ASLEEP && !draft.sleepless && draft.awakeMinutes == null ->
                step = DiaryStep.AWAKE
            correcting -> showSummary()
            step == DiaryStep.FALLING_ASLEEP && draft.sleepless -> step = DiaryStep.MORNING
            else -> step = DiaryStep.entries[step.ordinal + 1]
        }
    }

    fun leave() {
        if (draft != initial || step != firstStep) dialog = Dialog.DISCARD else onClose()
    }

    fun back() {
        when {
            correcting -> {
                beforeCorrection?.let { draft = it }
                showSummary()
            }
            step == firstStep -> leave()
            step == DiaryStep.MORNING && draft.sleepless -> step = DiaryStep.FALLING_ASLEEP
            else -> step = DiaryStep.entries[step.ordinal - 1]
        }
    }

    val canContinue = when (step) {
        DiaryStep.BED -> true
        DiaryStep.FALLING_ASLEEP -> draft.sleepless || draft.minutesToFallAsleep != null
        DiaryStep.AWAKE -> draft.awakeMinutes != null
        DiaryStep.MORNING -> correcting || error == null
        // Older nights were saved before the app asked about sleeping pills.
        DiaryStep.FEELING -> draft.quality != null && draft.sleepiness != null &&
            (draft.sleepingPill != null || existing != null)
        DiaryStep.SUMMARY -> night != null && error == null
    }

    BackHandler { back() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Night to ${draft.date.display()}", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    if (step != firstStep) {
                        IconButton(onClick = { back() }) {
                            Icon(painterResource(R.drawable.ic_back), contentDescription = "Back")
                        }
                    }
                },
                actions = { TextButton(onClick = { leave() }) { Text("Cancel") } },
            )
        },
        bottomBar = {
            Button(
                onClick = { next() },
                enabled = canContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(16.dp)
                    .heightIn(min = 56.dp),
            ) {
                Text(
                    when {
                        step == DiaryStep.SUMMARY -> "Save"
                        correcting -> "Done"
                        step == DiaryStep.BED -> "It was ${draft.bedTime.display()}"
                        else -> "Next"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
    ) { padding ->
        // Each step starts at the top.
        key(step) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (step != DiaryStep.SUMMARY && !correcting) StepProgress(step.ordinal + 1, DiaryStep.SUMMARY.ordinal)
                when (step) {
                    DiaryStep.BED -> BedStep(draft) { draft = it }
                    DiaryStep.FALLING_ASLEEP -> FallingAsleepStep(draft) { draft = it }
                    DiaryStep.AWAKE -> AwakeStep(draft) { draft = it }
                    DiaryStep.MORNING -> MorningStep(draft) { draft = it }
                    DiaryStep.FEELING -> FeelingStep(draft) { draft = it }
                    DiaryStep.SUMMARY -> SummaryStep(draft, showNight = error == null) {
                        step = it
                        beforeCorrection = draft
                    }
                }
                if (error != null && (step == DiaryStep.MORNING || step == DiaryStep.SUMMARY)) {
                    Text(error.message(), color = MaterialTheme.colorScheme.error)
                }
                if (step == DiaryStep.SUMMARY && existing != null) {
                    TextButton(onClick = { dialog = Dialog.DELETE }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete this night", color = MaterialTheme.colorScheme.error)
                    }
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
