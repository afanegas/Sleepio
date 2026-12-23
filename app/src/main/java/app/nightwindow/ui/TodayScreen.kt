package app.nightwindow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nightwindow.R
import app.nightwindow.domain.BASELINE_NIGHTS
import app.nightwindow.domain.Days
import app.nightwindow.domain.Diary
import app.nightwindow.domain.LENGTHEN_FROM_EFFICIENCY
import app.nightwindow.domain.MIN_REVIEW_NIGHTS
import app.nightwindow.domain.Night
import app.nightwindow.domain.Program
import app.nightwindow.domain.REVIEW_DAYS
import app.nightwindow.domain.Review
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.Stage
import app.nightwindow.domain.averageStats
import app.nightwindow.domain.bedTimeFor
import app.nightwindow.domain.daysUntil
import app.nightwindow.domain.stats
import java.time.LocalDate

/** The next thing to do comes first, then tonight, then the numbers. */
@Composable
fun TodayScreen(
    diary: Diary,
    stage: Stage,
    today: LocalDate,
    beforeDecision: Program?,
    onUndo: () -> Unit,
    onOpenNight: (LocalDate) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDetail: (Detail) -> Unit,
    onWindow: (minutes: Int) -> Unit,
) {
    val lastNight = diary.nights.find { it.date == today }
    val window = stage as? Stage.InWindow
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(today.display(), style = MaterialTheme.typography.headlineMedium)

        if (beforeDecision != null && window != null) DecisionCard(message(beforeDecision, window), onUndo)
        SleepinessCard(lastNight?.sleepiness == Sleepiness.DANGEROUS, window, onWindow)
        if (lastNight == null) {
            TaskCard(
                R.drawable.ic_edit,
                "How was last night?",
                "Takes about a minute. Estimates are fine.",
                "Fill in diary",
                onClick = { onOpenNight(today) },
            )
        }
        StageCards(diary, stage, today, onOpenDetail, onResumeReviews = { window?.let { onWindow(it.minutes) } })
        SleepRows(lastNight, diary.nights.take(7), onOpenLastNight = { onOpenNight(today) }, onOpenHistory)
    }
}

private fun message(before: Program, window: Stage.InWindow): String {
    val previous = before.decisions.lastOrNull()
    return when {
        previous?.minutes == null -> "Your sleep window starts tonight."
        window.review is Review.Finished -> "No more weekly reviews."
        previous.finished -> "Weekly reviews start again."
        previous.minutes != window.minutes -> "New bedtime ${window.bedTime.display()}, from tonight."
        else -> "Your window stays the same."
    }
}

@Composable
private fun DecisionCard(message: String, onUndo: () -> Unit) {
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
            TextButton(onClick = onUndo) { Text("Undo") }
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
            MainButton("Make my window ${window.relievedMinutes - window.minutes} minutes longer") {
                onWindow(window.relievedMinutes)
            }
        }
        Text("If this keeps happening, please talk to a doctor.")
    }
}

@Composable
private fun StageCards(
    diary: Diary,
    stage: Stage,
    today: LocalDate,
    onOpenDetail: (Detail) -> Unit,
    onResumeReviews: () -> Unit,
) {
    val recorded = diary.nights.map { it.date }.toSet()
    when (stage) {
        Stage.DiaryOnly -> InfoCard {
            Text("Diary only", style = MaterialTheme.typography.titleMedium)
            Text(
                "Because of your safety check, the app doesn't suggest a sleep window. " +
                    "Please talk to a doctor about your sleep. Your diary can help with that.",
            )
        }

        is Stage.Baseline -> {
            InfoCard {
                CardTitle(
                    "First, $BASELINE_NIGHTS normal nights",
                    "Sleep as you usually do. ${stage.recorded} of $BASELINE_NIGHTS recorded.",
                )
                // The nights so far, which may have gaps between them, and the next ones.
                val done = recorded.sorted().takeLast(stage.recorded)
                val next = if (today in recorded) today.plusDays(1) else today
                val open = List(BASELINE_NIGHTS - stage.recorded) { next.plusDays(it.toLong()) }
                DayCircles(done + open, recorded, "Recorded nights")
            }
            ComingNext(
                nightsLeft = BASELINE_NIGHTS - stage.recorded,
                safetyCheckDone = diary.program.safeToStart != null,
                onSafetyCheck = { onOpenDetail(Detail.SAFETY_CHECK) },
            )
        }

        Stage.SafetyCheckDue -> TaskCard(
            R.drawable.ic_shield,
            "Safety check",
            "One question before you get your sleep window.",
            "Start safety check",
            onClick = { onOpenDetail(Detail.SAFETY_CHECK) },
        )

        is Stage.NoWindowNeeded -> InfoCard {
            Text("You don't need a sleep window", style = MaterialTheme.typography.titleMedium)
            Text(
                "You are asleep for ${stage.average.efficiency}% of your time in bed. From $LENGTHEN_FROM_EFFICIENCY%, " +
                    "shortening it is unlikely to help. If that changes, the app will suggest a window.",
            )
        }

        is Stage.FirstWindowReady -> TaskCard(
            R.drawable.ic_today,
            "Your sleep window is ready",
            "See it and choose when you get up.",
            "See my window",
            onClick = { onOpenDetail(Detail.FIRST_WINDOW) },
        )

        is Stage.InWindow -> {
            val review = stage.review
            if (review is Review.Ready) {
                TaskCard(
                    R.drawable.ic_today,
                    "Weekly review is ready",
                    "See the suggestion for tonight.",
                    "Open weekly review",
                    onClick = { onOpenDetail(Detail.REVIEW) },
                )
            }
            InfoCard {
                Text("Tonight", style = MaterialTheme.typography.titleMedium)
                WindowTimes(stage.bedTime, stage.wakeTime, stage.minutes)
            }
            ReviewCard(review, recorded, today, onResumeReviews)
        }
    }
}

@Composable
private fun ComingNext(nightsLeft: Int, safetyCheckDone: Boolean, onSafetyCheck: () -> Unit) {
    SettingsGroup("What comes next") {
        if (safetyCheckDone) {
            SettingsRow(R.drawable.ic_shield, "Safety check", "Done", first = true)
        } else {
            SettingsRow(
                R.drawable.ic_shield,
                "Safety check",
                "One question. You can answer it now.",
                first = true,
                onClick = onSafetyCheck,
                trailing = { Chevron() },
            )
        }
        SettingsRow(
            R.drawable.ic_today,
            "Your first sleep window",
            if (nightsLeft == 1) "After 1 more night" else "After $nightsLeft more nights",
            last = true,
        )
    }
}

/** When the next review comes and which nights it can use. */
@Composable
private fun ReviewCard(review: Review, recorded: Set<LocalDate>, today: LocalDate, onResume: () -> Unit) {
    when (review) {
        is Review.Ready -> {}

        is Review.NotYet -> {
            val days = daysUntil(review.due, REVIEW_DAYS)
            val count = recorded.count { it in days }
            ReviewDays(
                "Weekly review on ${review.due.display()}",
                when {
                    count == 0 -> "Fill in at least $MIN_REVIEW_NIGHTS of these $REVIEW_DAYS nights."
                    count < MIN_REVIEW_NIGHTS -> "${nightCount(count)} recorded, at least $MIN_REVIEW_NIGHTS are needed."
                    else -> "$count nights recorded, that is enough."
                },
                days,
                recorded,
            )
        }

        Review.NeedsLastNight -> ReviewDays(
            "Weekly review is due",
            "Fill in last night to see it.",
            daysUntil(today, REVIEW_DAYS),
            recorded,
        )

        is Review.NeedsMoreNights -> ReviewDays(
            "Weekly review is due",
            "It needs $MIN_REVIEW_NIGHTS of the last $REVIEW_DAYS nights, you have ${review.recorded}. " +
                "Until then, your window stays the same.",
            daysUntil(today, REVIEW_DAYS),
            recorded,
        )

        is Review.Finished -> InfoCard {
            if (review.sleepGotWorse) {
                CardTitle(
                    "Your sleep has been less solid",
                    "This was the case in the last $REVIEW_DAYS days. Weekly reviews can help again.",
                )
                MainButton("Start reviews again", onResume)
            } else {
                CardTitle("You have found your window", "Keep these times, also at weekends.")
            }
        }
    }
}

@Composable
private fun ReviewDays(title: String, info: String, days: Days, recorded: Set<LocalDate>) {
    InfoCard {
        CardTitle(title, info)
        DayCircles(days.split(1).map { it.first }, recorded, "Recorded nights")
    }
}

@Composable
private fun SleepRows(lastNight: Night?, recent: List<Night>, onOpenLastNight: () -> Unit, onOpenHistory: () -> Unit) {
    // One night alone needs no average.
    val average = recent.averageStats()?.takeIf { lastNight == null || recent.size > 1 }
    if (lastNight == null && average == null) return

    SettingsGroup("Your sleep") {
        if (lastNight != null) {
            val stats = lastNight.stats()
            SleepRow(
                stats.efficiency,
                "Last night",
                "${formatDuration(stats.asleep)} asleep, ${lastNight.bedTime.display()} to ${lastNight.upTime.display()}",
                first = true,
                last = average == null,
                onClick = onOpenLastNight,
            )
        }
        if (average != null) {
            SleepRow(
                average.efficiency,
                "Last ${nightCount(recent.size)}",
                "${formatDuration(average.asleep)} asleep on average",
                first = lastNight == null,
                last = true,
                onClick = onOpenHistory,
            )
        }
    }
}

@Composable
private fun SleepRow(efficiency: Int, title: String, info: String, first: Boolean, last: Boolean, onClick: () -> Unit) {
    GroupRow(
        leading = {
            Text(
                "$efficiency%",
                Modifier
                    .widthIn(min = 64.dp)
                    .semantics { contentDescription = "Asleep for $efficiency% of the time in bed" },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        title = title,
        info = info,
        first = first,
        last = last,
        onClick = onClick,
        trailing = { Chevron() },
    )
}
