package app.nightwindow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nightwindow.R
import app.nightwindow.domain.Averages
import app.nightwindow.domain.Days
import app.nightwindow.domain.Diary
import app.nightwindow.domain.Night
import app.nightwindow.domain.Period
import app.nightwindow.domain.averagesIn
import app.nightwindow.domain.daysUntil
import app.nightwindow.domain.historyPoints
import java.io.Serializable
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** What the history shows: a period, and how many of them back in time. */
data class HistoryPosition(val period: Period = Period.WEEK, val back: Int = 0) : Serializable

private fun Period.label() = when (this) {
    Period.WEEK -> "Week"
    Period.MONTH -> "Month"
    Period.FOUR_MONTHS -> "4 months"
}

@Composable
fun HistoryScreen(
    diary: Diary,
    today: LocalDate,
    position: HistoryPosition,
    onMove: (HistoryPosition) -> Unit,
    onOpenNight: (LocalDate) -> Unit,
) {
    val nights = diary.nights
    val newest = maxOf(today, nights.firstOrNull()?.date ?: today)
    val days = daysUntil(newest, position.period.days, position.back)

    // A new view starts at the top.
    key(position) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("History", style = MaterialTheme.typography.headlineMedium)
            PeriodButtons(position.period) { onMove(HistoryPosition(it)) }
            PeriodArrows(
                days = days,
                hasEarlier = nights.any { it.date < days.first },
                hasLater = position.back > 0,
                onEarlier = { onMove(position.copy(back = position.back + 1)) },
                onLater = { onMove(position.copy(back = position.back - 1)) },
            )
            if (nights.averagesIn(days) == null) {
                Text(
                    "No nights in this period. Your charts appear here once you have filled in the diary.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                PeriodOverview(diary, days, position.period)
            }
            PeriodRows(nights, days, position, onMove, onOpenNight)
        }
    }
}

@Composable
private fun PeriodButtons(selected: Period, onSelect: (Period) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Period.entries.forEach { period ->
            val start = if (period == Period.entries.first()) 26.dp else 8.dp
            val end = if (period == Period.entries.last()) 26.dp else 8.dp
            ChoiceSurface(
                selected = period == selected,
                onClick = { onSelect(period) },
                modifier = Modifier.weight(1f),
                shape = if (period == selected) {
                    RoundedCornerShape(26.dp)
                } else {
                    RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
                },
            ) {
                Text(period.label(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PeriodArrows(
    days: Days,
    hasEarlier: Boolean,
    hasLater: Boolean,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onEarlier, enabled = hasEarlier) {
            Icon(painterResource(R.drawable.ic_back), contentDescription = "Earlier")
        }
        Text(
            days.display(),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = onLater, enabled = hasLater) {
            Icon(painterResource(R.drawable.ic_back), contentDescription = "Later", modifier = Modifier.scale(-1f, 1f))
        }
    }
}

/** The headline, both charts and the averages. Needs at least one night in these days. */
@Composable
private fun PeriodOverview(diary: Diary, days: Days, period: Period) {
    val nights = diary.nights
    val long = period == Period.FOUR_MONTHS
    // Over a long time the interesting question is what changed from its beginning to its end.
    val current = if (long) nights.averagesIn(daysUntil(days.last, 28)) else nights.averagesIn(days)
    val earlier = if (long) {
        nights.averagesIn(Days(days.first, days.first.plusDays(27)))
    } else {
        nights.averagesIn(daysUntil(days.last, period.days, back = 1))
    }
    val shown = current ?: nights.averagesIn(days) ?: return
    val compared = earlier.takeIf { current != null }

    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text("${shown.stats.efficiency}%", style = MaterialTheme.typography.displayLarge)
            Text("Sleep efficiency")
        }
        Text(
            if (current == null) "Average of ${nightCount(shown.nights)}" else headline(shown, compared, period),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }

    val points = diary.historyPoints(days, period)
    var chosen by rememberSaveable { mutableIntStateOf(-1) }
    val selected = chosen.takeIf { points.getOrNull(it)?.averages != null } ?: points.indexOfLast { it.averages != null }
    val point = points[selected]
    val values = point.averages ?: return
    val name = point.days.display()

    InfoCard {
        ChartTitle("Efficiency", "$name: ${values.stats.efficiency}%" + if (long) " on average" else "")
        EfficiencyChart(points, selected) { chosen = it }
    }
    InfoCard {
        ChartTitle(if (long) "Your nights, average per week" else "Your nights", "$name: ${values.describe()}")
        NightsChart(points, selected) { chosen = it }
    }
    AveragesCard(shown, compared, period)
}

private fun headline(now: Averages, before: Averages?, period: Period): String {
    if (period == Period.FOUR_MONTHS) {
        return if (before == null) "Last 4 weeks" else "Last 4 weeks.\nFirst 4 weeks: ${before.stats.efficiency}%"
    }
    if (before == null) return "Average of ${nightCount(now.nights)}"
    val difference = now.stats.efficiency - before.stats.efficiency
    val points = if (abs(difference) == 1) "1 point" else "${abs(difference)} points"
    return when {
        difference > 0 -> "$points higher than ${period.before()}"
        difference < 0 -> "$points lower than ${period.before()}"
        else -> "Same as ${period.before()}"
    }
}

private fun Period.before() = if (this == Period.WEEK) "the week before" else "the 4 weeks before"

private fun Averages.describe() =
    "${formatDuration(stats.asleep)} asleep, ${noonTime(bed).display()} to ${noonTime(up).display()}"

@Composable
private fun ChartTitle(title: String, value: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AveragesCard(now: Averages, before: Averages?, period: Period) {
    InfoCard {
        val compared = when {
            before == null -> ""
            period == Period.FOUR_MONTHS -> "Last 4 weeks, compared with the first 4"
            else -> "Compared with ${period.before()}"
        }
        if (compared.isEmpty()) {
            Text("Averages", style = MaterialTheme.typography.titleMedium)
        } else {
            ChartTitle("Averages", compared)
        }
        Column {
            AverageRow("Time asleep", formatDuration(now.stats.asleep), minuteChange(now.stats.asleep, before?.stats?.asleep))
            AverageRow("Time in bed", formatDuration(now.stats.inBed), minuteChange(now.stats.inBed, before?.stats?.inBed))
            now.toFallAsleep?.let {
                AverageRow("To fall asleep", formatMinutes(it.roundToInt()), minuteChange(it, before?.toFallAsleep))
            }
            now.awakeAtNight?.let {
                AverageRow("Awake at night", formatMinutes(it.roundToInt()), minuteChange(it, before?.awakeAtNight))
            }
            AverageRow(
                "Sleep quality",
                "${oneDecimal(now.quality)} of 5",
                before?.let { change(tenths(now.quality) - tenths(it.quality)) { tenth -> oneDecimal(tenth / 10.0) } },
            )
            AverageRow(
                "Very sleepy days",
                "${now.verySleepyDays}",
                before?.let { change(now.verySleepyDays - it.verySleepyDays) { days -> "$days" } },
            )
            now.nightsWithPill?.let { count ->
                AverageRow(
                    "Nights with sleeping pill",
                    "$count",
                    before?.nightsWithPill?.let { change(count - it) { nights -> "$nights" } },
                )
            }
        }
    }
}

@Composable
private fun AverageRow(label: String, value: String, change: String?) {
    HorizontalDivider()
    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1.2f))
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
        if (change != null) {
            Text(
                change,
                Modifier.weight(0.8f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}

private fun minuteChange(now: Double, before: Double?): String? =
    before?.let { change(now.roundToInt() - it.roundToInt()) { minutes -> "$minutes min" } }

private fun change(difference: Int, format: (Int) -> String): String = when {
    difference > 0 -> "+${format(difference)}"
    difference < 0 -> "−${format(-difference)}"
    else -> "same"
}

private fun tenths(value: Double) = (value * 10).roundToInt()

private fun oneDecimal(value: Double) = "%.1f".format(Locale.ENGLISH, value)

/** Nights, weeks or months, newest first. Each one opens a closer look. */
@Composable
private fun PeriodRows(
    nights: List<Night>,
    days: Days,
    position: HistoryPosition,
    onMove: (HistoryPosition) -> Unit,
    onOpenNight: (LocalDate) -> Unit,
) {
    val period = position.period
    val rows = days.split(period.daysPerRow).reversed()
    val title = when (period) {
        Period.WEEK -> "Nights"
        Period.MONTH -> "Weeks"
        Period.FOUR_MONTHS -> "Months"
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        rows.forEachIndexed { index, row ->
            val averages = nights.averagesIn(row)
            HistoryRow(
                name = row.display(),
                info = averages?.describe() ?: if (period == Period.WEEK) "No entry. Tap to add." else "No entries",
                efficiency = averages?.let { "${it.stats.efficiency}%" }.orEmpty(),
            ) {
                if (period == Period.WEEK) {
                    onOpenNight(row.first)
                } else {
                    onMove(HistoryPosition(Period.entries[period.ordinal - 1], position.back * rows.size + index))
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(name: String, info: String, efficiency: String, onClick: () -> Unit) {
    Surface(onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(info, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(efficiency, style = MaterialTheme.typography.titleLarge)
        }
    }
}
