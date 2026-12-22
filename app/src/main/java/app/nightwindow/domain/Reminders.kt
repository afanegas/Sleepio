package app.nightwindow.domain

import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.serialization.Serializable

/** The bedtime reminder leaves some time to wind down. */
const val BEDTIME_LEAD_MINUTES = 30L

enum class Reminder { MORNING, BEDTIME }

@Serializable
data class ReminderSettings(
    /** Null if the morning reminder is off. */
    @Serializable(LocalTimeSerializer::class) val morningTime: LocalTime? = null,
    val bedtime: Boolean = false,
)

/** The next time the reminder should appear, or null if it is off or has nothing to say. */
fun Diary.nextTime(reminder: Reminder, now: LocalDateTime): LocalDateTime? = when (reminder) {
    Reminder.MORNING -> reminders.morningTime?.let { time ->
        val next = now.nextAt(time)
        if (hasEntryFor(next)) next.plusDays(1) else next
    }
    Reminder.BEDTIME -> windowOn(now)?.takeIf { reminders.bedtime }
        ?.let { now.nextAt(it.bedTime.minusMinutes(BEDTIME_LEAD_MINUTES)) }
}

/** The text of a reminder that has just come due, or null if it is no longer needed. */
fun Diary.reminderText(reminder: Reminder, now: LocalDateTime): String? = when (reminder) {
    Reminder.MORNING ->
        "How was last night? Fill in your diary.".takeIf { reminders.morningTime != null && !hasEntryFor(now) }
    Reminder.BEDTIME -> windowOn(now)?.takeIf { reminders.bedtime }
        ?.let { "Bed from ${it.bedTime}, once you are sleepy. Time to wind down." }
}

fun Diary.hasEntryFor(time: LocalDateTime): Boolean = nights.any { it.date == diaryDate(time) }

private fun Diary.windowOn(now: LocalDateTime) = stageOn(diaryDate(now)) as? Stage.InWindow

private fun LocalDateTime.nextAt(time: LocalTime): LocalDateTime {
    val today = toLocalDate().atTime(time)
    return if (today > this) today else today.plusDays(1)
}
