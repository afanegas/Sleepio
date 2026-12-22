package app.nightwindow.ui

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

fun LocalTime.display(): String = format(timeFormat)

fun LocalDate.display(): String = format(dateFormat)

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
