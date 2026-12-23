package app.nightwindow.domain

import java.time.LocalDate
import java.time.LocalTime

/**
 * The views of the history. Whole weeks, so that every period has the same mix of weekdays and
 * can be compared with the one before.
 */
enum class Period(
    val days: Long,
    /** Days averaged into one point of the charts. */
    val daysPerPoint: Long,
    /** Days averaged into one row of the list. */
    val daysPerRow: Long,
) {
    WEEK(days = 7, daysPerPoint = 1, daysPerRow = 1),
    MONTH(days = 28, daysPerPoint = 1, daysPerRow = 7),
    FOUR_MONTHS(days = 112, daysPerPoint = 7, daysPerRow = 28),
}

/** Whole days, both ends included. */
data class Days(val first: LocalDate, val last: LocalDate) {
    operator fun contains(date: LocalDate) = date in first..last

    fun split(length: Long): List<Days> =
        generateSequence(first) { it.plusDays(length) }.takeWhile { it <= last }
            .map { Days(it, it.plusDays(length - 1)) }.toList()
}

/** The [length] days that end [back] times that length before [end]. */
fun daysUntil(end: LocalDate, length: Long, back: Int = 0): Days {
    val last = end.minusDays(length * back)
    return Days(last.minusDays(length - 1), last)
}

/** Averages over some nights, or the values of a single one. Times are minutes after noon. */
data class Averages(
    val nights: Int,
    val bed: Double,
    val stats: SleepStats,
    /** Falling asleep and awake at night, with 0 for sleepless nights, so that the parts add up. */
    val untilAsleep: Double,
    val awake: Double,
    /** The same without sleepless nights. Null if there was no other night. */
    val toFallAsleep: Double?,
    val awakeAtNight: Double?,
    val quality: Double,
    val verySleepyDays: Int,
    /** Null if none of the nights has an answer. */
    val nightsWithPill: Int?,
) {
    val up: Double get() = bed + stats.inBed
}

fun List<Night>.averagesIn(days: Days): Averages? {
    val nights = filter { it.date in days }
    val stats = nights.averageStats() ?: return null
    val sleeps = nights.mapNotNull { night -> night.sleep?.let { minutesBetween(night.bedTime, it.fellAsleep) to it.awakeMinutes } }
    return Averages(
        nights = nights.size,
        bed = nights.map { minutesAfterNoon(it.bedTime) }.average(),
        stats = stats,
        untilAsleep = sleeps.sumOf { it.first }.toDouble() / nights.size,
        awake = sleeps.sumOf { it.second }.toDouble() / nights.size,
        toFallAsleep = sleeps.map { it.first }.ifEmpty { null }?.average(),
        awakeAtNight = sleeps.map { it.second }.ifEmpty { null }?.average(),
        quality = nights.map { it.quality }.average(),
        verySleepyDays = nights.count { it.sleepiness >= Sleepiness.STRONG },
        nightsWithPill = nights.mapNotNull { it.sleepingPill }.ifEmpty { null }?.count { it },
    )
}

/** Counting from noon keeps bedtimes before and after midnight next to each other. */
fun minutesAfterNoon(time: LocalTime): Int = minutesBetween(LocalTime.NOON, time)

/** The sleep window of one night, in minutes after noon. */
data class PastWindow(val bed: Int, val up: Int)

/** The window that applied to the night ending on [date], or null if there was none. */
fun Program.windowFor(date: LocalDate): PastWindow? {
    val minutes = decisions.lastOrNull { it.date < date }?.minutes ?: return null
    val wake = earlierWakeTimes.firstOrNull { it.lastNight >= date }?.time ?: wakeTime ?: return null
    val bed = minutesAfterNoon(bedTimeFor(wake, minutes))
    return PastWindow(bed, bed + minutes)
}

/** Changes the wake time from this evening on and remembers the old one for the history. */
fun Program.withWakeTime(time: LocalTime, today: LocalDate): Program {
    val old = wakeTime
    if (old == null || old == time || decisions.isEmpty()) return copy(wakeTime = time)
    return copy(wakeTime = time, earlierWakeTimes = earlierWakeTimes + EarlierWakeTime(today, old))
}

/** One point of the charts: a night or the average of a week. */
data class HistoryPoint(val days: Days, val averages: Averages?, val window: PastWindow?)

fun Diary.historyPoints(days: Days, period: Period): List<HistoryPoint> = days.split(period.daysPerPoint).map {
    HistoryPoint(it, nights.averagesIn(it), program.windowFor(it.last))
}
