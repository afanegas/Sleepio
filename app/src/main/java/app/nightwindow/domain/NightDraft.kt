package app.nightwindow.domain

import java.io.Serializable
import java.time.LocalDate
import java.time.LocalTime

/** The answers for one night while the diary is being filled in. Null means not answered yet. */
data class NightDraft(
    val date: LocalDate,
    val bedTime: LocalTime,
    val minutesToFallAsleep: Int? = null,
    val sleepless: Boolean = false,
    val awakeMinutes: Int? = null,
    val finalWake: LocalTime,
    val upTime: LocalTime,
    val quality: Int? = null,
    val sleepiness: Sleepiness? = null,
    val sleepingPill: Boolean? = null,
) : Serializable {

    /** Moves the time of getting up along if it would otherwise come before waking up. */
    fun withFinalWake(time: LocalTime) = copy(
        finalWake = time,
        upTime = if (minutesBetween(bedTime, time) > minutesBetween(bedTime, upTime)) time else upTime,
    )

    /** Moves the time of waking up along if it would otherwise come after getting up. */
    fun withUpTime(time: LocalTime) = copy(
        upTime = time,
        finalWake = if (minutesBetween(bedTime, finalWake) > minutesBetween(bedTime, time)) time else finalWake,
    )

    /** The finished entry, or null while an answer is missing. */
    fun toNight(): Night? = night(quality ?: return null, sleepiness ?: return null)

    /** What is wrong with the times, or null if they add up or are not complete yet. */
    fun findError(): NightError? = night(quality ?: 1, sleepiness ?: Sleepiness.NONE)?.findError()

    private fun night(quality: Int, sleepiness: Sleepiness): Night? {
        val sleep = if (sleepless) {
            null
        } else {
            Sleep(
                fellAsleep = bedTime.plusMinutes((minutesToFallAsleep ?: return null).toLong()),
                finalWake = finalWake,
                awakeMinutes = awakeMinutes ?: return null,
            )
        }
        return Night(date, bedTime, sleep, upTime, quality, sleepiness, sleepingPill)
    }
}

fun Night.toDraft() = NightDraft(
    date = date,
    bedTime = bedTime,
    minutesToFallAsleep = sleep?.let { minutesBetween(bedTime, it.fellAsleep) },
    sleepless = sleep == null,
    awakeMinutes = sleep?.awakeMinutes,
    finalWake = sleep?.finalWake ?: upTime,
    upTime = upTime,
    quality = quality,
    sleepiness = sleepiness,
    sleepingPill = sleepingPill,
)
