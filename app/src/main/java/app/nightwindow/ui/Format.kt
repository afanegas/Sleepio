package app.nightwindow.ui

import app.nightwindow.domain.Days
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val shortDateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val weekdayFormat = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val dateFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

fun LocalTime.display(): String = format(timeFormat)

fun LocalDate.display(): String = format(dateFormat)

/** For example "22 Dec". */
fun LocalDate.displayShort(): String = format(shortDateFormat)

fun LocalDate.displayWeekday(): String = format(weekdayFormat)

/** For example "Tue 22 Dec", "16–22 Dec" or "25 Nov – 1 Dec". */
fun Days.display(): String = when {
    first == last -> first.display()
    first.month == last.month -> "${first.dayOfMonth}–${last.displayShort()}"
    else -> "${first.displayShort()} – ${last.displayShort()}"
}

/** Turns minutes after noon back into a clock time. */
fun noonTime(minutes: Double): LocalTime = LocalTime.NOON.plusMinutes(minutes.roundToLong())

/** For example "20 min", "1 h" or "1 h 30 min". */
fun formatMinutes(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** For example "6 h 05 min". */
fun formatDuration(minutes: Double): String {
    val total = minutes.roundToInt()
    return "%d h %02d min".format(total / 60, total % 60)
}

fun nightCount(count: Int): String = if (count == 1) "1 night" else "$count nights"
