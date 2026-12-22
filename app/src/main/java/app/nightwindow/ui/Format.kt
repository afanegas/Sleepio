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

/** For example "6 h 05 min". */
fun formatDuration(minutes: Double): String {
    val total = minutes.roundToInt()
    return "%d h %02d min".format(total / 60, total % 60)
}
