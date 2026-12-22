package app.nightwindow.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.NightDraft
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.stats
import java.time.LocalTime
import kotlin.math.abs

private val fallingAsleepChoices = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120)
private val awakeChoices = listOf(0, 5, 10, 20, 30, 45, 60, 90, 120)
private val qualityWords = listOf("Very bad", "Bad", "OK", "Good", "Very good")

@Composable
fun StepProgress(current: Int, total: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "Question $current of $total" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(total) {
            val color = if (it < current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
fun BedStep(draft: NightDraft, onChange: (NightDraft) -> Unit) {
    Question("When did you go to bed?")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        TimeButton("When did you go to bed?", draft.bedTime, MaterialTheme.typography.displayLarge) {
            onChange(draft.copy(bedTime = it))
        }
    }
    TimeSteps("To bed", draft.bedTime) { onChange(draft.copy(bedTime = it)) }
    Hint("Change it if it was different. Tap the time to use the clock.")
}

@Composable
fun FallingAsleepStep(draft: NightDraft, onChange: (NightDraft) -> Unit) {
    Question("How long did it take to fall asleep?")
    Hint("A rough guess is best. No need to look at the clock.")
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MinuteChoices(fallingAsleepChoices, draft.minutesToFallAsleep.takeUnless { draft.sleepless }) { onChange(draft.copy(minutesToFallAsleep = it, sleepless = false)) }
        Choice("I didn't sleep at all", draft.sleepless, Modifier.fillMaxWidth()) { onChange(draft.copy(sleepless = true)) }
    }
}

@Composable
fun AwakeStep(draft: NightDraft, onChange: (NightDraft) -> Unit) {
    Question("How long were you awake during the night?")
    Hint("All the times together. Don't count falling asleep.")
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MinuteChoices(awakeChoices, draft.awakeMinutes) { onChange(draft.copy(awakeMinutes = it)) }
    }
}

@Composable
fun MorningStep(draft: NightDraft, onChange: (NightDraft) -> Unit) {
    Question("And in the morning?")
    if (!draft.sleepless) {
        MorningTime("Woke up for good", draft.finalWake) { onChange(draft.withFinalWake(it)) }
    }
    MorningTime("Got out of bed", draft.upTime) {
        onChange(if (draft.sleepless) draft.copy(upTime = it) else draft.withUpTime(it))
    }
    Hint("Change it if it was different. Tap a time to use the clock.")
}

@Composable
private fun MorningTime(label: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TimeButton(label, time, MaterialTheme.typography.displaySmall, onChange)
        }
        TimeSteps(label, time, onChange)
    }
}

@Composable
fun FeelingStep(draft: NightDraft, onChange: (NightDraft) -> Unit) {
    Question("How did you sleep?")
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        qualityWords.forEachIndexed { index, word ->
            ChoiceSurface(
                selected = draft.quality == index + 1,
                onClick = { onChange(draft.copy(quality = index + 1)) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                Column(
                    Modifier.padding(horizontal = 2.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Face(mood = index - 2)
                    Text(word, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
    Text("The day before, how sleepy were you?", style = MaterialTheme.typography.titleLarge)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Sleepiness.entries.forEach { option ->
            Choice(option.label(), draft.sleepiness == option, Modifier.fillMaxWidth()) {
                onChange(draft.copy(sleepiness = option))
            }
        }
    }
}

/** All answers. [showNight] is false if the times don't fit together. */
@Composable
fun SummaryStep(draft: NightDraft, showNight: Boolean, onChange: (DiaryStep) -> Unit) {
    Question("Is this right?")
    if (showNight) NightBar(draft)
    Column {
        Answer("Went to bed", draft.bedTime.display()) { onChange(DiaryStep.BED) }
        if (draft.sleepless) {
            Answer("Fell asleep", "Didn't sleep") { onChange(DiaryStep.FALLING_ASLEEP) }
        } else {
            Answer("Fell asleep after", draft.minutesToFallAsleep.display()) { onChange(DiaryStep.FALLING_ASLEEP) }
            Answer("Awake in the night", draft.awakeMinutes.display()) { onChange(DiaryStep.AWAKE) }
            Answer("Woke up", draft.finalWake.display()) { onChange(DiaryStep.MORNING) }
        }
        Answer("Got up", draft.upTime.display()) { onChange(DiaryStep.MORNING) }
        Answer("Sleep", draft.quality?.let { qualityWords[it - 1] }.orEmpty()) { onChange(DiaryStep.FEELING) }
        Answer("Sleepy the day before", draft.sleepiness?.label().orEmpty()) { onChange(DiaryStep.FEELING) }
    }
    Hint("Tap a line to change it.")
}

private fun Int?.display() = this?.let(::formatMinutes).orEmpty()

@Composable
private fun Answer(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Change", role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
    }
    HorizontalDivider()
}

/** The time in bed as a bar. When exactly the awake minutes were is not known, so they sit in the middle. */
@Composable
private fun NightBar(draft: NightDraft) {
    val stats = draft.toNight()?.stats() ?: return
    val asleepColor = MaterialTheme.colorScheme.primary
    val awakeColor = MaterialTheme.colorScheme.primaryContainer
    val text = "${formatMinutes(stats.asleep.toInt())} asleep, ${stats.efficiency}% of your time in bed"
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(40.dp).clip(MaterialTheme.shapes.medium)) {
            drawRect(awakeColor)
            if (stats.asleep > 0) {
                val minute = size.width / stats.inBed.toFloat()
                val half = Size(stats.asleep.toFloat() / 2 * minute, size.height)
                val start = (draft.minutesToFallAsleep ?: 0) * minute
                drawRect(asleepColor, Offset(start, 0f), half)
                drawRect(asleepColor, Offset(start + half.width + (draft.awakeMinutes ?: 0) * minute, 0f), half)
            }
        }
        Text(text, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun Question(text: String) = Text(text, style = MaterialTheme.typography.headlineMedium)

@Composable
private fun Hint(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A large time that opens the clock dial. */
@Composable
private fun TimeButton(question: String, time: LocalTime, style: TextStyle, onChange: (LocalTime) -> Unit) {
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
private fun TimeSteps(name: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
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

/** Common answers in minutes, and a field for any other number. */
@Composable
private fun MinuteChoices(choices: List<Int>, value: Int?, onChange: (Int?) -> Unit) {
    var typing by rememberSaveable { mutableStateOf(value != null && value !in choices) }

    choices.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { minutes ->
                val label = if (minutes == 0) "Not at all" else formatMinutes(minutes)
                Choice(label, !typing && value == minutes, Modifier.weight(1f), centered = true) {
                    typing = false
                    onChange(minutes)
                }
            }
        }
    }
    if (typing) {
        MinutesField(value, onChange)
    } else {
        Choice("Enter my own number", selected = false, Modifier.fillMaxWidth()) {
            typing = true
            onChange(null)
        }
    }
}

@Composable
private fun MinutesField(value: Int?, onChange: (Int?) -> Unit) {
    val focus = remember { FocusRequester() }
    // Opens the keyboard at once, except when an earlier answer is only being shown.
    LaunchedEffect(Unit) { if (value == null) focus.requestFocus() }

    OutlinedTextField(
        value = value?.toString().orEmpty(),
        onValueChange = { typed -> onChange(typed.filter { it in '0'..'9' }.take(3).toIntOrNull()) },
        label = { Text("My own number") },
        suffix = { Text("minutes") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}

@Composable
private fun Choice(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    onClick: () -> Unit,
) = ChoiceSurface(selected, onClick, modifier) {
    Text(
        label,
        Modifier.fillMaxWidth().padding(horizontal = if (centered) 4.dp else 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
    )
}

/** A large button. [selected] is null if it is not a choice. */
@Composable
fun ChoiceSurface(
    selected: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background = if (selected == true) colors.primary else colors.surfaceContainerHigh
    val foreground = if (selected == true) colors.onPrimary else colors.onSurface
    val centered = @Composable {
        Box(Modifier.heightIn(min = 52.dp), contentAlignment = Alignment.Center) { content() }
    }
    if (selected == null) {
        Surface(onClick, modifier, shape = shape, color = background, contentColor = foreground, content = centered)
    } else {
        Surface(
            selected = selected,
            onClick = onClick,
            modifier = modifier.semantics { role = Role.RadioButton },
            shape = shape,
            color = background,
            contentColor = foreground,
            content = centered,
        )
    }
}

/** A simple face from very sad (-2) to very happy (2). The word below it says the same. */
@Composable
private fun Face(mood: Int) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(32.dp)) {
        val unit = size.width / 24
        val stroke = Stroke(1.6f * unit, cap = StrokeCap.Round)
        drawCircle(color, 10 * unit, style = stroke)
        listOf(9f, 15f).forEach { drawCircle(color, 1.1f * unit, Offset(it * unit, 9.5f * unit)) }
        val mouth = Path().apply {
            val ends = (15.5f - mood * 0.8f) * unit
            moveTo(8 * unit, ends)
            quadraticTo(12 * unit, ends + mood * 2.8f * unit, 16 * unit, ends)
        }
        drawPath(mouth, color, style = stroke)
    }
}

private fun Sleepiness.label() = when (this) {
    Sleepiness.NONE -> "Not sleepy"
    Sleepiness.SLIGHT -> "A little sleepy"
    Sleepiness.STRONG -> "Very sleepy"
    Sleepiness.DANGEROUS -> "I nodded off, or nearly did, without wanting to"
}
