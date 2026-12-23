package app.nightwindow.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

// The rules of sleep restriction. Sources, all listed in the README:
// - S3 guideline (2025), table 7: 7 diary days, time in bed = average sleep, weekly review.
//   It notes that minimums of 4 to 6 h, upper limits of 85 to 95 % and lower limits of
//   80 to 90 % are in use.
// - Spielman et al. (2011): steps of 15 minutes, limits of 85 % and 80 % for older people.
// This app uses the cautious end of those ranges, because no therapist is involved.

const val BASELINE_NIGHTS = 7
/** The baseline nights may be spread over two weeks, in case some were not recorded. */
private const val BASELINE_DAYS = 14L
const val REVIEW_DAYS = 7L
const val MIN_REVIEW_NIGHTS = 5
const val MIN_WINDOW = 6 * 60
const val MAX_WINDOW = 9 * 60
const val LENGTHEN_FROM_EFFICIENCY = 85
const val SHORTEN_BELOW_EFFICIENCY = 80
const val STEP = 15

/** Spielman et al. allow 30 minutes more to relieve severe sleepiness quickly. */
const val SLEEPINESS_STEP = 30
/** This limit is this app's own choice. Nodding off counts on its own. */
private const val MAX_VERY_SLEEPY_DAYS = 2
private const val STUCK_AFTER_DAYS = 21L
private const val FINISH_AFTER_DAYS = 14L

/** Everything the app stores. */
@Serializable
data class Diary(
    val nights: List<Night> = emptyList(),
    val program: Program = Program(),
    val reminders: ReminderSettings = ReminderSettings(),
    /** Null if no backup was saved since the app started to remember it. */
    @Serializable(LocalDateSerializer::class) val lastBackup: LocalDate? = null,
    val introSeen: Boolean = false,
) {
    /** A diary that is already in use needs no introduction. */
    val needsIntro: Boolean get() = !introSeen && nights.isEmpty() && program == Program()
}

@Serializable
data class Program(
    /** Null until answered, false if something speaks against sleep restriction. */
    val safeToStart: Boolean? = null,
    @Serializable(LocalTimeSerializer::class) val wakeTime: LocalTime? = null,
    /** Oldest first. The last one is in force. */
    val decisions: List<WindowDecision> = emptyList(),
    /** Only for the history. Oldest first. */
    val earlierWakeTimes: List<EarlierWakeTime> = emptyList(),
)

/** A wake time that applied up to and including the night that ended on [lastNight]. */
@Serializable
data class EarlierWakeTime(
    @Serializable(LocalDateSerializer::class) val lastNight: LocalDate,
    @Serializable(LocalTimeSerializer::class) val time: LocalTime,
)

/** A window that applies from the evening of [date]. No [minutes] means it was stopped. */
@Serializable
data class WindowDecision(
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val minutes: Int?,
    /** The person feels good and keeps this window without further weekly changes. */
    val finished: Boolean = false,
)

/** Where the person is in the programme on a given day. */
sealed interface Stage {
    /** The safety check spoke against sleep restriction. */
    data object DiaryOnly : Stage
    data class Baseline(val recorded: Int) : Stage
    data object SafetyCheckDue : Stage
    data class NoWindowNeeded(val average: SleepStats) : Stage
    data class FirstWindowReady(
        val average: SleepStats,
        val minutes: Int,
        val suggestedWakeTime: LocalTime,
        /** Severe sleepiness before any restriction can have another cause. */
        val alreadyTooSleepy: Boolean,
    ) : Stage
    data class InWindow(
        val minutes: Int,
        val wakeTime: LocalTime,
        val review: Review,
        /** Too sleepy during the day since the last decision. */
        val tooSleepy: Boolean,
    ) : Stage {
        val bedTime: LocalTime get() = bedTimeFor(wakeTime, minutes)
        /** The window to offer against severe sleepiness. */
        val relievedMinutes: Int get() = relievedWindow(minutes)
    }
}

sealed interface Review {
    data class NotYet(val due: LocalDate) : Review
    /** Due, but last night has not been filled in. */
    data object NeedsLastNight : Review
    data class NeedsMoreNights(val recorded: Int) : Review
    data class Ready(
        val average: SleepStats,
        val recorded: Int,
        val suggestedMinutes: Int,
        /** Several weeks in the shortest window without solid sleep. */
        val stuck: Boolean,
        /** Sleep and days are good enough to keep the window for good. */
        val canFinish: Boolean,
    ) : Review
    /** No more reviews. [sleepGotWorse] suggests starting them again. */
    data class Finished(val sleepGotWorse: Boolean) : Review
}

fun bedTimeFor(wakeTime: LocalTime, windowMinutes: Int): LocalTime =
    wakeTime.minusMinutes(windowMinutes.toLong())

fun Diary.stageOn(today: LocalDate): Stage {
    if (program.safeToStart == false) return Stage.DiaryOnly

    val current = program.decisions.lastOrNull()
    if (current?.minutes != null && program.wakeTime != null) {
        val tooSleepy = isTooSleepySince(current.date, today)
        val review = if (current.finished) {
            finishedReview(current.date, today)
        } else {
            review(current.date, current.minutes, tooSleepy, today)
        }
        return Stage.InWindow(current.minutes, program.wakeTime, review, tooSleepy)
    }

    val baseline = nightsInLast(BASELINE_DAYS, today).sortedByDescending { it.date }.take(BASELINE_NIGHTS)
    if (baseline.size < BASELINE_NIGHTS) return Stage.Baseline(baseline.size)
    if (program.safeToStart == null) return Stage.SafetyCheckDue

    val average = checkNotNull(baseline.averageStats())
    if (average.efficiency >= LENGTHEN_FROM_EFFICIENCY) return Stage.NoWindowNeeded(average)
    return Stage.FirstWindowReady(average, firstWindow(average), usualWakeTime(baseline), baseline.areTooSleepy())
}

private fun Diary.review(decided: LocalDate, minutes: Int, tooSleepy: Boolean, today: LocalDate): Review {
    val due = decided.plusDays(REVIEW_DAYS)
    if (today < due) return Review.NotYet(due)
    val nights = nightsInLast(REVIEW_DAYS, today)
    if (nights.none { it.date == today }) return Review.NeedsLastNight
    if (nights.size < MIN_REVIEW_NIGHTS) return Review.NeedsMoreNights(nights.size)
    val average = checkNotNull(nights.averageStats())
    val run = currentRun()
    val shortestSince = run.takeLastWhile { it.minutes == MIN_WINDOW }.firstOrNull()?.date
    return Review.Ready(
        average = average,
        recorded = nights.size,
        suggestedMinutes = if (tooSleepy) relievedWindow(minutes) else nextWindow(minutes, average.efficiency),
        stuck = average.efficiency < LENGTHEN_FROM_EFFICIENCY &&
            shortestSince != null && shortestSince <= today.minusDays(STUCK_AFTER_DAYS),
        canFinish = average.efficiency >= SHORTEN_BELOW_EFFICIENCY &&
            nights.none { it.sleepiness >= Sleepiness.STRONG } &&
            run.first().date <= today.minusDays(FINISH_AFTER_DAYS),
    )
}

private fun Diary.finishedReview(decided: LocalDate, today: LocalDate): Review {
    val nights = nightsInLast(REVIEW_DAYS, today).filter { it.date > decided }
    val average = nights.averageStats()
    return Review.Finished(
        sleepGotWorse = nights.size >= MIN_REVIEW_NIGHTS && average != null &&
            average.efficiency < SHORTEN_BELOW_EFFICIENCY,
    )
}

/** The decisions since the window was started, or started again after a stop. */
private fun Diary.currentRun(): List<WindowDecision> = program.decisions.takeLastWhile { it.minutes != null }

/**
 * An entry describes the day before its night, so the first entry that can show an effect of a
 * decision is the one two mornings later.
 */
private fun Diary.isTooSleepySince(decided: LocalDate, today: LocalDate): Boolean =
    nightsInLast(REVIEW_DAYS, today).filter { it.date > decided.plusDays(1) }.areTooSleepy()

private fun List<Night>.areTooSleepy(): Boolean =
    any { it.sleepiness == Sleepiness.DANGEROUS } ||
        count { it.sleepiness == Sleepiness.STRONG } > MAX_VERY_SLEEPY_DAYS

private fun Diary.nightsInLast(days: Long, today: LocalDate): List<Night> =
    nights.filter { it.date > today.minusDays(days) && it.date <= today }

/** The average sleep, rounded to 15 minutes and kept between 6 and 9 hours. */
fun firstWindow(average: SleepStats): Int =
    roundToStep(average.asleep).coerceIn(MIN_WINDOW, MAX_WINDOW)

fun nextWindow(minutes: Int, efficiency: Int): Int = when {
    efficiency >= LENGTHEN_FROM_EFFICIENCY -> minutes + STEP
    efficiency < SHORTEN_BELOW_EFFICIENCY -> minutes - STEP
    else -> minutes
}.coerceIn(MIN_WINDOW, MAX_WINDOW)

private fun relievedWindow(minutes: Int): Int = (minutes + SLEEPINESS_STEP).coerceAtMost(MAX_WINDOW)

/** When the person usually gets up on workdays, or on any day if no workday was recorded. */
private fun usualWakeTime(nights: List<Night>): LocalTime {
    val workdays = nights.filter { it.date.dayOfWeek != DayOfWeek.SATURDAY && it.date.dayOfWeek != DayOfWeek.SUNDAY }
    val average = workdays.ifEmpty { nights }.map { it.upTime.toSecondOfDay() / 60 }.average()
    return LocalTime.MIDNIGHT.plusMinutes(roundToStep(average).toLong())
}

private fun roundToStep(minutes: Double): Int = (minutes / STEP).roundToInt() * STEP
