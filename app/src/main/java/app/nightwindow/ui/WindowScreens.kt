package app.nightwindow.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.Days
import app.nightwindow.domain.LENGTHEN_FROM_EFFICIENCY
import app.nightwindow.domain.MAX_WINDOW
import app.nightwindow.domain.MIN_WINDOW
import app.nightwindow.domain.Night
import app.nightwindow.domain.REVIEW_DAYS
import app.nightwindow.domain.Review
import app.nightwindow.domain.SHORTEN_BELOW_EFFICIENCY
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.Stage
import app.nightwindow.domain.bedTimeFor
import app.nightwindow.domain.daysUntil
import app.nightwindow.domain.minutesBetween
import app.nightwindow.domain.stats
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/** Reasons not to use sleep restriction on one's own. */
private val conditions = listOf(
    "Epilepsy or seizures",
    "Bipolar disorder, schizophrenia or another psychosis",
    "Sleep apnoea, or loud snoring with pauses in breathing",
    "Sleepwalking, night terrors or other unusual behaviour during sleep",
    "Driving for work, operating machines, or other work where sleepiness is dangerous",
    "Night or rotating shifts",
    "Pregnancy",
    "A current mental health crisis or thoughts of suicide",
)

@Composable
fun SafetyScreen(onAnswer: (safeToStart: Boolean) -> Unit, onClose: () -> Unit) {
    DetailScreen(
        title = "Safety check",
        onClose = onClose,
        buttons = {
            MainButton("None of these apply") { onAnswer(true) }
            SecondButton("At least one applies") { onAnswer(false) }
        },
    ) {
        Headline(
            "Does any of these apply to you?",
            "Less time in bed can make you sleepier at first. That isn't safe for everyone.",
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            conditions.forEachIndexed { index, condition ->
                GroupSurface(first = index == 0, last = index == conditions.lastIndex) {
                    Text(condition, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp))
                }
            }
        }
        Text(
            "In a crisis, call 112 or talk to someone at 116 123.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun FirstWindowScreen(stage: Stage.FirstWindowReady, onStart: (LocalTime) -> Unit, onClose: () -> Unit) {
    var wakeTime by rememberSaveable { mutableStateOf(stage.suggestedWakeTime) }

    DetailScreen(
        title = "Your first window",
        onClose = onClose,
        buttons = {
            MainButton("Start tonight") { onStart(wakeTime) }
            TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Not now") }
        },
    ) {
        val slept = "You slept ${formatDuration(stage.average.asleep)} of ${formatDuration(stage.average.inBed)} in bed."
        Headline(
            "${formatDuration(stage.minutes.toDouble())} in bed, from tonight",
            if (stage.average.asleep < MIN_WINDOW) {
                "$slept The window is never shorter than ${MIN_WINDOW / 60} hours."
            } else {
                "$slept A shorter time in bed can make your sleep deeper."
            },
        )
        if (stage.alreadyTooSleepy) {
            InfoCard {
                Text("Please see a doctor first", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                Text(
                    "You were already very sleepy during the day in your first nights. That can have another cause, " +
                        "such as sleep apnoea, and a sleep window would make you sleepier.",
                )
            }
        }
        InfoCard { WindowTimes(bedTimeFor(wakeTime, stage.minutes), wakeTime, stage.minutes) }
        Column(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val question = "When do you want to get up?"
            Column(Modifier.fillMaxWidth()) {
                CardTitle(question, "Every day, also at weekends. Tap the time to enter your own.")
            }
            TimeButton(question, wakeTime, MaterialTheme.typography.displayMedium) { wakeTime = it }
            TimeSteps("Get up", wakeTime) { wakeTime = it }
        }
        WindowRules()
        SleepinessWarning()
    }
}

/** The result comes first, then what it changes, then the reasons. */
@Composable
fun ReviewScreen(
    stage: Stage.InWindow,
    review: Review.Ready,
    /** All recorded nights. */
    nights: List<Night>,
    today: LocalDate,
    onDecide: (minutes: Int) -> Unit,
    onFinish: () -> Unit,
    onClose: () -> Unit,
) {
    val suggested = review.suggestedMinutes
    val bedTime = stage.bedTime.display()
    val days = daysUntil(today, REVIEW_DAYS)
    val reviewed = nights.filter { it.date in days }
    var choosing by rememberSaveable { mutableStateOf(false) }

    DetailScreen(
        title = "Weekly review",
        onClose = onClose,
        buttons = {
            if (suggested == stage.minutes) {
                MainButton("Keep $bedTime") { onDecide(suggested) }
                SecondButton("Own bedtime") { choosing = true }
            } else {
                MainButton("Go to bed at ${bedTimeFor(stage.wakeTime, suggested).display()}") { onDecide(suggested) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondButton("Keep $bedTime", Modifier.weight(1f)) { onDecide(stage.minutes) }
                    SecondButton("Own bedtime", Modifier.weight(1f)) { choosing = true }
                }
            }
        },
    ) {
        Text(days.display(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Headline(headline(stage.minutes, suggested), reason(stage, review))
        if (review.stuck) {
            InfoCard {
                Text("Time to ask for help", style = MaterialTheme.typography.titleMedium)
                Text(
                    "You have used the shortest window for at least 3 weeks, and your sleep is not solid yet. " +
                        "Please talk to a doctor or sleep specialist, and show them your diary. " +
                        "You can stop the window in Settings.",
                )
            }
        }
        InfoCard {
            // Both bars end at the wake time, so that the difference shows at the bedtime.
            val longest = maxOf(stage.minutes, suggested) + BAR_MARGIN
            WindowBar("Now", stage.wakeTime, stage.minutes, longest, MaterialTheme.colorScheme.tertiary)
            if (suggested != stage.minutes) {
                WindowBar("From tonight", stage.wakeTime, suggested, longest, MaterialTheme.colorScheme.primary)
            }
        }
        if (stage.tooSleepy) {
            SleepyDaysCard(reviewed, days)
        } else {
            EfficiencyCard(stage.minutes, review)
            NightsCard(reviewed, days)
        }
        if (review.canFinish) {
            InfoCard {
                Text("Do you feel good during the day?", style = MaterialTheme.typography.titleMedium)
                Text("Then you can keep $bedTime to ${stage.wakeTime.display()} for good and end the weekly reviews.")
                SecondButton("Finish with this window", onClick = onFinish)
            }
        }
    }

    if (choosing) {
        fun length(bed: LocalTime) = minutesBetween(bed, stage.wakeTime)
        TimeStepsDialog(
            title = "Own bedtime",
            initial = bedTimeFor(stage.wakeTime, suggested),
            note = {
                "That is ${formatDuration(length(it).toDouble())} in bed. " +
                    "You can choose ${MIN_WINDOW / 60} to ${MAX_WINDOW / 60} hours."
            },
            onSave = { choosing = false; onDecide(length(it)) },
            onDismiss = { choosing = false },
            isAllowed = { length(it) in MIN_WINDOW..MAX_WINDOW },
        )
    }
}

/** Free space before the longer of the two bars. */
private const val BAR_MARGIN = 30

/** Minutes over the window that are still normal when bedtimes vary a little. */
private const val LONGER_IN_BED_MARGIN = 30

private fun headline(current: Int, suggested: Int): String {
    val change = abs(suggested - current)
    val minutes = if (change == 1) "1 minute" else "$change minutes"
    return when {
        suggested > current -> "$minutes more in bed"
        suggested < current -> "$minutes less in bed"
        else -> "Your window stays the same"
    }
}

private fun reason(stage: Stage.InWindow, review: Review.Ready): String {
    val current = stage.minutes
    val efficiency = review.average.efficiency
    return when {
        stage.tooSleepy && review.suggestedMinutes > current ->
            "You were very sleepy during the day, so more sleep comes first."
        stage.tooSleepy ->
            "You were very sleepy during the day, although your window already has the longest length of 9 hours. Please talk to a doctor."
        efficiency >= LENGTHEN_FROM_EFFICIENCY && current == MAX_WINDOW ->
            "Your sleep was solid this week, and your window already has the longest length of 9 hours."
        efficiency >= LENGTHEN_FROM_EFFICIENCY ->
            "Your sleep was solid this week, so you can stay in bed a little longer."
        efficiency < SHORTEN_BELOW_EFFICIENCY && current == MIN_WINDOW ->
            "You were awake a lot in bed, but your window already has the shortest length of 6 hours."
        efficiency < SHORTEN_BELOW_EFFICIENCY ->
            "You were awake a lot in bed. A little less time there can make your sleep deeper."
        else ->
            "You are on the way. Another week with the same times helps your sleep settle."
    }
}

@Composable
private fun WindowBar(label: String, wakeTime: LocalTime, minutes: Int, longest: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${bedTimeFor(wakeTime, minutes).display()} to ${wakeTime.display()}",
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            LengthBar(minutes, Modifier.fillMaxWidth(minutes / longest.toFloat()), color)
        }
    }
}

/** Shows which of the three suggestions the efficiency leads to. */
@Composable
private fun EfficiencyCard(window: Int, review: Review.Ready) {
    val efficiency = review.average.efficiency
    InfoCard {
        CardTitle(
            "Your sleep efficiency",
            "${formatDuration(review.average.asleep)} asleep, ${formatDuration(review.average.inBed)} in bed",
        )
        Column(Modifier.clearAndSetSemantics { contentDescription = "$efficiency%" }) {
            val position = zonePosition(efficiency)
            Text("$efficiency%", Modifier.centeredAt(position), style = MaterialTheme.typography.titleLarge)
            val pointer = MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.centeredAt(position).padding(bottom = 4.dp).size(14.dp, 8.dp)) {
                drawPath(
                    Path().apply { lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() },
                    pointer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Zone.entries.forEach { zone ->
                    val active = efficiency in zone.from..<zone.until
                    Surface(
                        Modifier.weight(zone.width),
                        shape = MaterialTheme.shapes.extraSmall,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Box(Modifier.heightIn(min = 36.dp), contentAlignment = Alignment.Center) {
                            Text(zone.label, style = MaterialTheme.typography.labelLarge, softWrap = false)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth()) {
                listOf(SHORTEN_BELOW_EFFICIENCY, LENGTHEN_FROM_EFFICIENCY).forEach { limit ->
                    Text(
                        "$limit%",
                        Modifier.centeredAt(zonePosition(limit)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (review.average.inBed > window + LONGER_IN_BED_MARGIN) {
            Text(
                "You were in bed longer than your window of ${formatDuration(window.toDouble())}. " +
                    "It works best if you keep to its times.",
            )
        }
    }
}

/** The widths leave room for the words. They don't follow the percentages. */
private enum class Zone(val label: String, val from: Int, val until: Int, val width: Float) {
    SHORTER("shorter", 0, SHORTEN_BELOW_EFFICIENCY, 0.42f),
    SAME("same", SHORTEN_BELOW_EFFICIENCY, LENGTHEN_FROM_EFFICIENCY, 0.22f),
    LONGER("longer", LENGTHEN_FROM_EFFICIENCY, 101, 0.36f),
}

/** Everything below this is shown at the very left. */
private const val LOWEST_SHOWN_EFFICIENCY = 60

private fun zonePosition(efficiency: Int): Float {
    val zone = Zone.entries.first { efficiency < it.until }
    val before = Zone.entries.takeWhile { it != zone }.sumOf { it.width.toDouble() }.toFloat()
    val from = maxOf(zone.from, LOWEST_SHOWN_EFFICIENCY)
    return before + zone.width * ((efficiency - from) / (zone.until - from).toFloat()).coerceIn(0f, 1f)
}

/** Centres something at a [fraction] of the width, without letting it leave the edges. */
private fun Modifier.centeredAt(fraction: Float) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    val free = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
    layout(constraints.maxWidth, placeable.height) {
        placeable.place((constraints.maxWidth * fraction - placeable.width / 2f).roundToInt().coerceIn(0, free), 0)
    }
}

@Composable
private fun SleepyDaysCard(reviewed: List<Night>, days: Days) {
    // An entry describes the day before its night.
    val sleepy = reviewed.filter { it.sleepiness >= Sleepiness.STRONG }.map { it.date.minusDays(1) }.toSet()
    InfoCard {
        Text("Very sleepy on ${sleepy.size} of ${reviewed.size} days", style = MaterialTheme.typography.titleMedium)
        DayCircles(
            days.split(1).map { it.first.minusDays(1) },
            sleepy,
            "Very sleepy days",
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.onError,
        )
        Text(
            "Don't drive or do anything dangerous while you are sleepy. If this keeps happening, please talk to a doctor.",
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun NightsCard(reviewed: List<Night>, days: Days) {
    val efficiencies = reviewed.associate { it.date to it.stats().efficiency }
    InfoCard {
        CardTitle(
            "Your $REVIEW_DAYS nights",
            if (reviewed.size.toLong() == REVIEW_DAYS) {
                "Time asleep in % of time in bed"
            } else {
                "Time asleep in % of time in bed. ${reviewed.size} of $REVIEW_DAYS recorded."
            },
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            days.split(1).forEach { (day) ->
                val efficiency = efficiencies[day]
                val spoken = "${day.displayWeekday()}: ${if (efficiency == null) "not recorded" else "$efficiency%"}"
                Column(
                    Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(efficiency?.toString() ?: "–", style = MaterialTheme.typography.labelLarge)
                    Box(
                        Modifier
                            .size(26.dp, (efficiency ?: 0).dp * 0.6f)
                            .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall),
                    )
                    DayLabel(day)
                }
            }
        }
    }
}
