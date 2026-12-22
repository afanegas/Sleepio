package app.nightwindow.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.nightwindow.domain.LENGTHEN_FROM_EFFICIENCY
import app.nightwindow.domain.MAX_WINDOW
import app.nightwindow.domain.MIN_WINDOW
import app.nightwindow.domain.Review
import app.nightwindow.domain.SHORTEN_BELOW_EFFICIENCY
import app.nightwindow.domain.Stage
import app.nightwindow.domain.bedTimeFor
import java.time.LocalTime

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
    DetailScreen("Safety check", onClose) {
        Text("A sleep window shortens your time in bed for a while. That can make you sleepier at first, which isn't safe for everyone.")
        Text("Does any of these apply to you?", style = MaterialTheme.typography.titleLarge)
        InfoCard { conditions.forEach { Text("• $it") } }
        Button(onClick = { onAnswer(true) }, modifier = Modifier.fillMaxWidth()) {
            Text("None of these apply")
        }
        OutlinedButton(onClick = { onAnswer(false) }, modifier = Modifier.fillMaxWidth()) {
            Text("At least one applies")
        }
        Text("If one applies, you can still use the diary, but the app won't suggest a window. You can repeat this check in Settings.")
        Text("If you are thinking about suicide, please get help now: call 112 in an emergency, or 116 123 to talk to someone.")
    }
}

@Composable
fun FirstWindowScreen(stage: Stage.FirstWindowReady, onStart: (LocalTime) -> Unit, onClose: () -> Unit) {
    var wakeTime by rememberSaveable { mutableStateOf(stage.suggestedWakeTime) }

    DetailScreen("Your first window", onClose) {
        InfoCard {
            Text("Your baseline", style = MaterialTheme.typography.titleLarge)
            StatsRow(stage.average)
        }
        InfoCard {
            Text("Suggested window", style = MaterialTheme.typography.titleLarge)
            WindowTimes(bedTimeFor(wakeTime, stage.minutes), wakeTime, stage.minutes)
            Text(
                if (stage.minutes == MIN_WINDOW && stage.average.asleep < MIN_WINDOW) {
                    "You slept ${formatDuration(stage.average.asleep)} on average. " +
                        "The window is never shorter than 6 hours."
                } else {
                    "This matches your average sleep, rounded to 15 minutes."
                },
            )
            TimeQuestion("When do you want to get up every day?", wakeTime, wakeTime) { wakeTime = it }
            Text("Choose a time that works every day of the week.", style = MaterialTheme.typography.bodySmall)
        }
        if (stage.alreadyTooSleepy) {
            InfoCard {
                Text("Please see a doctor first", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                Text(
                    "You were already very sleepy during the day in your baseline. That can have another cause, " +
                        "such as sleep apnoea, and a sleep window would make you sleepier.",
                )
            }
        }
        WindowRules()
        SleepinessWarning()
        Button(onClick = { onStart(wakeTime) }, modifier = Modifier.fillMaxWidth()) {
            Text("Start tonight")
        }
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
    }
}

@Composable
fun ReviewScreen(
    stage: Stage.InWindow,
    review: Review.Ready,
    onDecide: (minutes: Int) -> Unit,
    onFinish: () -> Unit,
    onClose: () -> Unit,
) {
    val suggested = review.suggestedMinutes
    DetailScreen("Weekly review", onClose) {
        InfoCard {
            Text("Your last 7 days", style = MaterialTheme.typography.titleLarge)
            StatsRow(review.average)
            Text("Based on ${review.recorded} recorded nights.", style = MaterialTheme.typography.bodySmall)
            if (review.average.inBed > stage.minutes + LONGER_IN_BED_MARGIN) {
                Text(
                    "You were in bed longer than your window of ${formatDuration(stage.minutes.toDouble())}. " +
                        "It works best if you keep to its times.",
                )
            }
        }
        InfoCard {
            Text(
                when {
                    suggested > stage.minutes -> "Suggestion: ${suggested - stage.minutes} minutes longer"
                    suggested < stage.minutes -> "Suggestion: ${stage.minutes - suggested} minutes shorter"
                    else -> "Suggestion: keep your window"
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(reason(stage, review))
            WindowTimes(bedTimeFor(stage.wakeTime, suggested), stage.wakeTime, suggested)
        }
        if (review.stuck) {
            InfoCard {
                Text("Time to ask for help", style = MaterialTheme.typography.titleLarge)
                Text(
                    "You have used the shortest window for at least 3 weeks, and your sleep is not solid yet. " +
                        "Please talk to a doctor or sleep specialist, and show them your diary. " +
                        "You can stop the window in Settings.",
                )
            }
        }
        Button(onClick = { onDecide(suggested) }, modifier = Modifier.fillMaxWidth()) {
            Text(if (suggested == stage.minutes) "Continue" else "Accept")
        }
        if (suggested != stage.minutes) {
            OutlinedButton(onClick = { onDecide(stage.minutes) }, modifier = Modifier.fillMaxWidth()) {
                Text("Keep current window")
            }
        }
        if (review.canFinish) {
            InfoCard {
                Text("Do you feel good during the day?", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Then you can finish here and keep your current window of " +
                        "${formatDuration(stage.minutes.toDouble())}. More time in bed often brings lighter sleep, not more of it.",
                )
                OutlinedButton(onClick = onFinish, modifier = Modifier.fillMaxWidth()) { Text("Finish with this window") }
            }
        }
    }
}

/** Minutes over the window that are still normal when bedtimes vary a little. */
private const val LONGER_IN_BED_MARGIN = 30

private fun reason(stage: Stage.InWindow, review: Review.Ready): String {
    val current = stage.minutes
    val efficiency = review.average.efficiency
    return when {
        stage.tooSleepy && review.suggestedMinutes > current ->
            "You were very sleepy during the day, so more time in bed comes first. Your efficiency is $efficiency%."
        stage.tooSleepy ->
            "You were very sleepy during the day, although your window already has the longest length of 9 hours. Please talk to a doctor."
        efficiency >= LENGTHEN_FROM_EFFICIENCY && current == MAX_WINDOW ->
            "Your efficiency is $efficiency%. Your window already has the longest length of 9 hours."
        efficiency >= LENGTHEN_FROM_EFFICIENCY ->
            "Your efficiency is $efficiency%. From $LENGTHEN_FROM_EFFICIENCY%, your sleep is solid enough for more time in bed."
        efficiency < SHORTEN_BELOW_EFFICIENCY && current == MIN_WINDOW ->
            "Your efficiency is $efficiency%. Your window already has the shortest length of 6 hours."
        efficiency < SHORTEN_BELOW_EFFICIENCY ->
            "Your efficiency is $efficiency%. Below $SHORTEN_BELOW_EFFICIENCY%, less time in bed helps you sleep more deeply."
        else ->
            "Your efficiency is $efficiency%. Between $SHORTEN_BELOW_EFFICIENCY% and ${LENGTHEN_FROM_EFFICIENCY - 1}%, the window stays the same."
    }
}
