package app.nightwindow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.BASELINE_NIGHTS
import app.nightwindow.domain.Diary
import app.nightwindow.domain.LENGTHEN_FROM_EFFICIENCY
import app.nightwindow.domain.MIN_REVIEW_NIGHTS
import app.nightwindow.domain.Night
import app.nightwindow.domain.Review
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.Stage
import app.nightwindow.domain.averageStats
import app.nightwindow.domain.bedTimeFor
import app.nightwindow.domain.stats
import java.time.LocalDate

@Composable
fun TodayScreen(
    diary: Diary,
    stage: Stage,
    today: LocalDate,
    onOpenNight: (LocalDate) -> Unit,
    onOpenDetail: (Detail) -> Unit,
    onWindow: (minutes: Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(today.display(), style = MaterialTheme.typography.headlineMedium)

        val lastNight = diary.nights.find { it.date == today }
        SleepinessCard(
            noddedOff = lastNight?.sleepiness == Sleepiness.DANGEROUS,
            window = stage as? Stage.InWindow,
            onWindow = onWindow,
        )
        if (lastNight == null) {
            LastNightCard(null, onOpen = { onOpenNight(today) })
            StageCard(stage, onOpenDetail, onWindow)
        } else {
            StageCard(stage, onOpenDetail, onWindow)
            LastNightCard(lastNight, onOpen = { onOpenNight(today) })
        }
        if (stage is Stage.Baseline && diary.program.safeToStart == null) {
            SafetyCard(onOpen = { onOpenDetail(Detail.SAFETY_CHECK) })
        }
        AverageCard(diary.nights.take(7))
    }
}

@Composable
private fun LastNightCard(night: Night?, onOpen: () -> Unit) {
    InfoCard {
        if (night == null) {
            Text("How was last night?", style = MaterialTheme.typography.titleLarge)
            Text("It takes about a minute. Estimates are fine, no need to watch the clock.")
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("Fill in diary") }
        } else {
            Text("Last night", style = MaterialTheme.typography.titleLarge)
            StatsRow(night.stats())
            OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("Edit") }
        }
    }
}

/** Shown after nodding off, and while the window makes the person too sleepy. */
@Composable
private fun SleepinessCard(noddedOff: Boolean, window: Stage.InWindow?, onWindow: (Int) -> Unit) {
    val tooSleepy = window != null && window.tooSleepy
    if (!noddedOff && !tooSleepy) return

    InfoCard {
        Text(
            if (noddedOff) "Take care today" else "You have been very sleepy",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            if (noddedOff) {
                "You nodded off yesterday, or nearly did. Don't drive or do anything dangerous until you feel alert again."
            } else {
                "Don't drive or do anything dangerous while you are sleepy."
            },
        )
        // When a review is ready, it makes the same offer.
        if (window != null && tooSleepy && window.review !is Review.Ready && window.relievedMinutes > window.minutes) {
            Text("More time in bed can help. Your bedtime would be ${bedTimeFor(window.wakeTime, window.relievedMinutes).display()}.")
            Button(onClick = { onWindow(window.relievedMinutes) }, modifier = Modifier.fillMaxWidth()) {
                Text("Make my window ${window.relievedMinutes - window.minutes} minutes longer")
            }
        }
        Text("If this keeps happening, please talk to a doctor.")
    }
}

@Composable
private fun StageCard(stage: Stage, onOpenDetail: (Detail) -> Unit, onWindow: (Int) -> Unit) = when (stage) {
    Stage.DiaryOnly -> InfoCard {
        Text("Diary only", style = MaterialTheme.typography.titleLarge)
        Text(
            "Because of your safety check, the app doesn't suggest a sleep window. " +
                "Please talk to a doctor about your sleep. Your diary can help with that.",
        )
    }

    is Stage.Baseline -> InfoCard {
        Text("Baseline: ${stage.recorded} of $BASELINE_NIGHTS nights", style = MaterialTheme.typography.titleLarge)
        LinearProgressIndicator(
            progress = { stage.recorded / BASELINE_NIGHTS.toFloat() },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("For now, sleep as you usually do. These nights show how much you really sleep.")
    }

    Stage.SafetyCheckDue -> SafetyCard(onOpen = { onOpenDetail(Detail.SAFETY_CHECK) })

    is Stage.NoWindowNeeded -> InfoCard {
        Text("You don't need a sleep window", style = MaterialTheme.typography.titleLarge)
        Text(
            "You are asleep for ${stage.average.efficiency}% of your time in bed. From $LENGTHEN_FROM_EFFICIENCY%, " +
                "shortening it is unlikely to help. If that changes, the app will suggest a window.",
        )
    }

    is Stage.FirstWindowReady -> InfoCard {
        Text("Your first sleep window is ready", style = MaterialTheme.typography.titleLarge)
        Text("Your baseline is complete. See what the app suggests and choose your wake time.")
        Button(onClick = { onOpenDetail(Detail.FIRST_WINDOW) }, modifier = Modifier.fillMaxWidth()) {
            Text("See my window")
        }
    }

    is Stage.InWindow -> WindowCard(
        stage,
        onReview = { onOpenDetail(Detail.REVIEW) },
        onResume = { onWindow(stage.minutes) },
    )
}

@Composable
private fun WindowCard(stage: Stage.InWindow, onReview: () -> Unit, onResume: () -> Unit) {
    InfoCard {
        Text("Tonight", style = MaterialTheme.typography.titleLarge)
        WindowTimes(stage.bedTime, stage.wakeTime, stage.minutes)
        when (val review = stage.review) {
            is Review.NotYet -> Text("Next review: ${review.due.display()}")
            Review.NeedsLastNight -> Text("Your weekly review is due. Fill in last night to see it.")
            is Review.NeedsMoreNights -> Text(
                "Your weekly review needs $MIN_REVIEW_NIGHTS of the last 7 nights. " +
                    "You have ${review.recorded}. Until then, your window stays the same.",
            )
            is Review.Ready -> Button(onClick = onReview, modifier = Modifier.fillMaxWidth()) {
                Text("Open weekly review")
            }
            is Review.Finished -> if (review.sleepGotWorse) {
                Text("Your sleep has been less solid in the last 7 days. Weekly reviews can help again.")
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth()) { Text("Start reviews again") }
            } else {
                Text("You have found your window. Keep these times, also at weekends.")
            }
        }
    }
}

@Composable
private fun SafetyCard(onOpen: () -> Unit) {
    InfoCard {
        Text("Safety check", style = MaterialTheme.typography.titleLarge)
        Text("A sleep window isn't safe for everyone. Please answer one question before you get yours.")
        Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("Start safety check") }
    }
}

@Composable
private fun AverageCard(recent: List<Night>) {
    val average = recent.averageStats() ?: return
    InfoCard {
        Text(
            if (recent.size == 1) "Average of 1 night" else "Average of your last ${recent.size} nights",
            style = MaterialTheme.typography.titleLarge,
        )
        StatsRow(average)
        Text(
            "Efficiency is the share of your time in bed that you were asleep.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
