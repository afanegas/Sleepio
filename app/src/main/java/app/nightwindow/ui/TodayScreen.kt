package app.nightwindow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.BASELINE_NIGHTS
import app.nightwindow.domain.Night
import app.nightwindow.domain.SleepStats
import app.nightwindow.domain.averageStats
import app.nightwindow.domain.stats
import java.time.LocalDate

@Composable
fun TodayScreen(nights: List<Night>, today: LocalDate, onOpen: (LocalDate) -> Unit) {
    val lastNight = nights.find { it.date == today }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(today.display(), style = MaterialTheme.typography.headlineMedium)

        InfoCard {
            if (lastNight == null) {
                Text("How was last night?", style = MaterialTheme.typography.titleLarge)
                Text("It takes about a minute. Estimates are fine, no need to watch the clock.")
                Button(onClick = { onOpen(today) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Fill in diary")
                }
            } else {
                Text("Last night", style = MaterialTheme.typography.titleLarge)
                StatsRow(lastNight.stats())
                OutlinedButton(onClick = { onOpen(today) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Edit")
                }
            }
        }

        BaselineCard(nights.size)

        val recent = nights.take(BASELINE_NIGHTS)
        recent.averageStats()?.let { average ->
            InfoCard {
                Text(
                    if (recent.size == 1) "Average of 1 night" else "Average of your last ${recent.size} nights",
                    style = MaterialTheme.typography.titleLarge,
                )
                StatsRow(average)
                Text(
                    "Efficiency is the share of your time in bed that you were asleep.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun BaselineCard(recorded: Int) {
    InfoCard {
        if (recorded < BASELINE_NIGHTS) {
            Text("Baseline: $recorded of $BASELINE_NIGHTS nights", style = MaterialTheme.typography.titleLarge)
            LinearProgressIndicator(
                progress = { recorded / BASELINE_NIGHTS.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("For now, sleep as you usually do. These nights show how much you really sleep.")
        } else {
            Text("Baseline complete", style = MaterialTheme.typography.titleLarge)
            Text("Keep filling in the diary. Your first sleep window comes with the next version of the app.")
        }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
        }
    }
}

@Composable
private fun StatsRow(stats: SleepStats) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Stat("Asleep", formatDuration(stats.asleep))
        Stat("In bed", formatDuration(stats.inBed))
        Stat("Efficiency", "${stats.efficiency}%")
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
