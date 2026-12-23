package app.nightwindow.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** One diary entry. [date] is the morning on which the night ended. */
@Serializable
data class Night(
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    @Serializable(LocalTimeSerializer::class) val bedTime: LocalTime,
    /** Null if the person did not sleep at all. */
    val sleep: Sleep?,
    @Serializable(LocalTimeSerializer::class) val upTime: LocalTime,
    /** 1 (very bad) to 5 (very good). */
    val quality: Int,
    /** Sleepiness on the day before this night. */
    val sleepiness: Sleepiness,
    /** Whether a sleeping pill was taken for this night. Null in entries from before the app asked. */
    val sleepingPill: Boolean? = null,
)

@Serializable
data class Sleep(
    @Serializable(LocalTimeSerializer::class) val fellAsleep: LocalTime,
    @Serializable(LocalTimeSerializer::class) val finalWake: LocalTime,
    /** Minutes awake between falling asleep and the final wake-up. */
    val awakeMinutes: Int,
)

@Serializable
enum class Sleepiness { NONE, SLIGHT, STRONG, DANGEROUS }

enum class NightError { TIMES_OUT_OF_ORDER, TOO_LONG_IN_BED, AWAKE_LONGER_THAN_SLEEP }

/** Minutes in bed and minutes asleep, for one night or averaged over several. */
data class SleepStats(val inBed: Double, val asleep: Double) {
    /** Time asleep as a whole percentage of time in bed. */
    val efficiency: Int get() = (asleep / inBed * 100).roundToInt()
}

/** Longer than this almost certainly means a typing mistake such as 11:00 for 23:00. */
private const val MAX_MINUTES_IN_BED = 16 * 60

private const val MINUTES_PER_DAY = 24 * 60

/** Clock time as minutes after going to bed, so that midnight needs no special handling. */
private fun Night.afterBedTime(time: LocalTime): Int = minutesBetween(bedTime, time)

/** Minutes from one clock time to the next occurrence of another. */
fun minutesBetween(from: LocalTime, to: LocalTime): Int =
    Math.floorMod(ChronoUnit.MINUTES.between(from, to).toInt(), MINUTES_PER_DAY)

/** Returns what is wrong with the entry, or null if it adds up. */
fun Night.findError(): NightError? {
    val up = afterBedTime(upTime)
    if (up == 0) return NightError.TIMES_OUT_OF_ORDER
    if (sleep != null) {
        val asleep = afterBedTime(sleep.fellAsleep)
        val awake = afterBedTime(sleep.finalWake)
        if (asleep >= awake || awake > up) return NightError.TIMES_OUT_OF_ORDER
        if (sleep.awakeMinutes >= awake - asleep) return NightError.AWAKE_LONGER_THAN_SLEEP
    }
    if (up > MAX_MINUTES_IN_BED) return NightError.TOO_LONG_IN_BED
    return null
}

/** Only meaningful for entries without a [findError]. */
fun Night.stats(): SleepStats {
    val asleep = sleep?.let {
        afterBedTime(it.finalWake) - afterBedTime(it.fellAsleep) - it.awakeMinutes
    } ?: 0
    return SleepStats(inBed = afterBedTime(upTime).toDouble(), asleep = asleep.toDouble())
}

/**
 * Average time in bed and asleep. The efficiency of the result is average sleep divided by
 * average time in bed, as in Spielman et al. (2011), example 4.
 */
fun List<Night>.averageStats(): SleepStats? {
    if (isEmpty()) return null
    val stats = map { it.stats() }
    return SleepStats(
        inBed = stats.sumOf { it.inBed } / size,
        asleep = stats.sumOf { it.asleep } / size,
    )
}

/** Before 03:00 the night is not over yet, so the diary still belongs to the previous day. */
fun diaryDate(now: LocalDateTime): LocalDate =
    if (now.hour < 3) now.toLocalDate().minusDays(1) else now.toLocalDate()
