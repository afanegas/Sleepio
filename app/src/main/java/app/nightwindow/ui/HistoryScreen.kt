package app.nightwindow.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.Night
import app.nightwindow.domain.stats
import java.time.LocalDate

/** Always offers at least the last week, so that forgotten nights can be added. */
private const val MIN_DAYS_SHOWN = 7L

@Composable
fun HistoryScreen(nights: List<Night>, today: LocalDate, onOpen: (LocalDate) -> Unit) {
    val byDate = nights.associateBy { it.date }
    val newest = maxOf(today, nights.firstOrNull()?.date ?: today)
    val oldest = minOf(today.minusDays(MIN_DAYS_SHOWN - 1), nights.lastOrNull()?.date ?: today)
    val days = generateSequence(newest) { it.minusDays(1) }.takeWhile { it >= oldest }.toList()

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                "History",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
        item { Box(Modifier.padding(horizontal = 16.dp)) { EfficiencyChart(nights, today) } }
        items(days, key = { it.toEpochDay() }) { day ->
            HistoryRow(day, byDate[day], onClick = { onOpen(day) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun HistoryRow(day: LocalDate, night: Night?, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ListItem(
        supportingContent = {
            if (night == null) {
                Text("No entry. Tap to add.", color = muted)
            } else {
                val stats = night.stats()
                Text(
                    "${formatDuration(stats.asleep)} asleep, ${night.bedTime.display()} to ${night.upTime.display()}",
                    color = muted,
                )
            }
        },
        trailingContent = {
            if (night != null) {
                Text("${night.stats().efficiency}%", style = MaterialTheme.typography.titleMedium)
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(day.display())
    }
}
